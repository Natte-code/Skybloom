package dev.skybloom;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Everything in one client's sky: shots on their way up, bursts opening and the sparks still
 * burning. All bursts share one limit on how much may burn at once, so a finale gets thinner
 * instead of slower. Not thread safe; use the client thread.
 */
public final class Sky {
    /**
     * Particles the bursts may have alive together. The game keeps 16384 of a kind and then drops
     * the oldest, which would cut bursts off in the middle; this leaves room for everything else.
     */
    public static final int MAX_LIVE = 12_000;
    static final int MAX_FLYING = 256;
    /** A shot heard of later than this is not worth starting. */
    static final int MAX_LATE_TICKS = 40;
    private static final int MEMORY = 512;
    /** Blocks within which a rocket-sized burst has every spark; bigger ones keep them longer. */
    private static final double FULL_DETAIL = 64;
    private static final float WORD_SPARKS = 1.6f, DRAWING_SPARKS = 2.6f;
    /** A drawing takes at most this part of the sparks that are left; the next one needs some too. */
    private static final int DRAWING_SHARE = 6;
    private static final int TAIL = 0xFFD9A0, TAIL_FADE = 0xB3541E;
    private static final BurstSound LIFT = new BurstSound("minecraft:entity.firework_rocket.launch", 2, 1.25f);
    /** Under the blast of a big shell: deep, and at full strength for whoever stands by the mortar. */
    private static final BurstSound BOOM = new BurstSound("minecraft:entity.generic.explode", 16, 0.6f);
    private static final BurstSound THUMP = new BurstSound("minecraft:entity.generic.explode", 3, 0.55f);

    /** What the game has to do. Sparks are drawn {@code size} times as large as a rocket's. */
    public interface Stage {
        void spark(double x, double y, double z, Sparks.Spark spark, float size);
        void flash(double x, double y, double z, int color);
        void sound(BurstSound sound, double x, double y, double z);
    }

    /** Where the player looks from, and the way they look in Minecraft degrees. */
    public record Eye(double x, double y, double z, double yaw) {
        double distance(double toX, double toY, double toZ) {
            double dx = toX - x, dy = toY - y, dz = toZ - z;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
    }

    private record Opening(long tick, double x, double y, double z, List<Sparks.Spark> sparks, float size, int behind) {}

    private final Random random;
    private final List<ShellEvent> flying = new ArrayList<>();
    private final List<Opening> opening = new ArrayList<>();
    private final BurstSound.Queue sounds = new BurstSound.Queue(512);
    /** What stops burning at each coming tick. */
    private final int[] ending = new int[MEMORY];
    private int live;
    private long last = -1;

    public Sky(long seed) {
        random = new Random(seed);
    }

    /** Forgets everything, for a new world. */
    public void clear() {
        flying.clear();
        opening.clear();
        sounds.clear();
        java.util.Arrays.fill(ending, 0);
        live = 0;
        last = -1;
    }

    /** False, and nothing happens, if it is badly timed or too many are flying already. */
    public boolean add(ShellEvent shell, long now, Eye eye) {
        if (flying.size() >= MAX_FLYING || shell.launchTick() - now > LaunchEvent.MAX_DELAY_TICKS
            || now - shell.burstTick() > MAX_LATE_TICKS) return false;
        flying.add(shell);
        boolean mortar = shell.caliber() == Caliber.EIGHT_INCH;
        sounds.add(mortar ? THUMP : LIFT, shell.fromX(), shell.fromY(), shell.fromZ(), shell.launchTick(), eye.x, eye.y, eye.z);
        boolean queued = sounds.addBurst(shell.star().shape(), shell.star(), shell.caliber().volume, shell.caliber().pitch,
            shell.x(), shell.y(), shell.z(), shell.burstTick(), eye.x, eye.y, eye.z);
        if (queued) sounds.chime(shell.star(), shell.launchTick(), shell.x(), shell.y(), shell.z(),
            shell.burstTick(), eye.x, eye.y, eye.z);
        if (mortar) sounds.add(BOOM, shell.x(), shell.y(), shell.z(), shell.burstTick(), eye.x, eye.y, eye.z);
        return true;
    }

    /** Call once per client tick. */
    public void tick(long now, Eye eye, Stage stage) {
        forget(now);
        for (int i = flying.size() - 1; i >= 0; i--) {
            ShellEvent shell = flying.get(i);
            if (now >= shell.burstTick()) {
                flying.remove(i);
                burst(shell.star().shape(), shell.star(), shell.caliber(), shell.x(), shell.y(), shell.z(), now, eye, stage);
            } else if (now >= shell.launchTick()) {
                tail(shell, now, eye, stage);
            }
        }
        opening.removeIf(part -> {
            if (part.tick > now) return false;
            show(part, stage);
            return true;
        });
        for (BurstSound.Pending due : sounds.poll(now)) stage.sound(due.sound(), due.x(), due.y(), due.z());
    }

    /** A burst that starts now, from a shot or from a rocket. */
    public void burst(int shape, Star star, Caliber caliber, double x, double y, double z, long now, Eye eye, Stage stage) {
        forget(now);
        double[] basis = Facing.basis(x, y, z, eye.x, eye.y, eye.z, eye.yaw);
        List<Sparks.Spark> all = new ArrayList<>();
        // Words inside each other could not be read.
        boolean word = Shapes.isWord(shape);
        for (int layer = 0; layer < (word ? 1 : caliber.layers); layer++) {
            double size = caliber.spread * (1 - 0.25 * layer);
            for (Sparks.Spark s : Sparks.of(shape, star, basis, random.nextLong(), (MAX_LIVE - live) / DRAWING_SHARE)) all.add(scale(s, size, caliber));
        }
        int color = all.getFirst().color();
        double detail = Math.min(1, FULL_DETAIL * Math.max(1, caliber.spread) / Math.max(1, eye.distance(x, y, z)));
        List<Sparks.Spark> kept = thin(all, detail, word);
        float size = caliber.sparkSize * (float) Math.min(1.6, Math.sqrt(word ? 1 / detail : (double) all.size() / Math.max(1, kept.size())));
        // Larger sparks turn the dots of a letter into strokes, and those of a drawing into areas.
        if (word) size *= shape == Shapes.DRAWING
            ? DRAWING_SPARKS * (float) Math.sqrt((double) Drawing.sparks(star.text()) / all.size()) : WORD_SPARKS;
        for (int part = 0; part < caliber.openTicks; part++) {
            List<Sparks.Spark> sparks = new ArrayList<>();
            for (int i = part; i < kept.size(); i += caliber.openTicks) sparks.add(kept.get(i));
            Opening piece = new Opening(now + part, x, y, z, sparks, size, part);
            // Later parts start where they would have been by then, so the burst still opens as one.
            if (part == 0) show(piece, stage);
            else opening.add(piece);
        }
        stage.flash(x, y, z, color);
    }

    private static Sparks.Spark scale(Sparks.Spark s, double size, Caliber caliber) {
        if (caliber == Caliber.ROCKET) return s;
        return new Sparks.Spark(s.vx() * size, s.vy() * size, s.vz() * size, (float) (s.gravity() * Math.sqrt(caliber.spread)),
            (int) Math.round(s.lifetime() * caliber.life), s.color(), s.fade(), s.trail(), s.twinkle(), s.split(), s.delay(), s.spinning(), s.swim());
    }

    /**
     * As many of these as distance and the shared limit allow, spread over the whole burst, and
     * books them. A word would lose parts of its letters, so distance only takes its trails. A burst gets at most half of what is left, so the next one also gets something.
     */
    private List<Sparks.Spark> thin(List<Sparks.Spark> all, double detail, boolean word) {
        List<Sparks.Spark> order = new ArrayList<>(all);
        Collections.shuffle(order, random);
        int most = word ? all.size() : (int) Math.ceil(all.size() * detail);
        int room = (MAX_LIVE - live) / 2;
        List<Sparks.Spark> kept = new ArrayList<>();
        int whole = 0;
        for (Sparks.Spark s : order.subList(0, most)) whole += cost(s);
        // Trails cost the most and are missed the least, so they go first.
        double trails = Math.min(detail, whole <= room ? 1 : (double) room / whole);
        for (int i = 0; i < most; i++) {
            Sparks.Spark s = order.get(i);
            if (s.trail() && s.split() == 0 && random.nextDouble() > trails) {
                s = new Sparks.Spark(s.vx(), s.vy(), s.vz(), s.gravity(), s.lifetime(), s.color(), s.fade(), false, s.twinkle(), 0, s.delay(), s.spinning(), s.swim());
            }
            int cost = cost(s);
            if (cost > room) continue;
            room -= cost;
            book(cost, s.delay() + s.lifetime() + (s.trail() ? 30 : 0) + (s.split() > 0 ? 24 : 0));
            kept.add(s);
        }
        return kept;
    }

    /** Most particles one spark is at any moment, with the trail or the pieces it leaves. */
    static int cost(Sparks.Spark spark) {
        int trail = spark.trail() ? Math.min(15, spark.lifetime() / 4) : 0;
        return 1 + trail + spark.split();
    }

    private void book(int cost, int ticks) {
        live += cost;
        ending[(int) ((last + Math.min(MEMORY - 1, ticks)) % MEMORY)] += cost;
    }

    private void forget(long now) {
        if (last < 0 || now < last || now - last >= MEMORY) {
            java.util.Arrays.fill(ending, 0);
            live = 0;
            last = now;
        }
        while (last < now) {
            int slot = (int) (++last % MEMORY);
            live -= ending[slot];
            ending[slot] = 0;
        }
    }

    private static void show(Opening part, Stage stage) {
        for (Sparks.Spark s : part.sparks) {
            double x = part.x, y = part.y, z = part.z, vx = s.vx(), vy = s.vy(), vz = s.vz();
            // The same steps the game takes each tick.
            int elapsed = Math.max(0, part.behind - s.delay());
            for (int i = 0; i < elapsed; i++) {
                if (s.spinning()) {
                    double oldX = vx;
                    vx = Sparks.Spark.turnX(vx, vz);
                    vz = Sparks.Spark.turnZ(oldX, vz);
                }
                if (s.swim() != 0) {
                    double[] v = Sparks.Spark.steer(s.swim() + i, vx, vy, vz);
                    vx = v[0];
                    vy = v[1];
                    vz = v[2];
                }
                vy -= 0.04 * s.gravity();
                x += vx;
                y += vy;
                z += vz;
                vx *= Sparks.DRAG;
                vy *= Sparks.DRAG;
                vz *= Sparks.DRAG;
            }
            stage.spark(x, y, z, part.behind == 0 ? s : new Sparks.Spark(vx, vy, vz, s.gravity(), s.lifetime() - elapsed,
                s.color(), s.fade(), s.trail(), s.twinkle(), s.split(), Math.max(0, s.delay() - part.behind), s.spinning(),
                s.swim() == 0 ? 0 : s.swim() + elapsed), part.size);
        }
    }

    private void tail(ShellEvent shell, long now, Eye eye, Stage stage) {
        boolean big = shell.caliber() == Caliber.EIGHT_INCH;
        double middle = ShellEvent.progress(now - shell.launchTick(), shell.rise());
        int count = eye.distance(shell.x(), shell.y(), shell.z()) > 2 * FULL_DETAIL ? 1 : big ? 5 : 2;
        for (int i = 0; i < count && live < MAX_LIVE; i++) {
            double at = Math.max(0, middle - random.nextDouble() * 0.05);
            Sparks.Spark ember = new Sparks.Spark(random.nextGaussian() * 0.015, -0.03, random.nextGaussian() * 0.015,
                Sparks.GRAVITY, 10 + random.nextInt(big ? 16 : 8), TAIL, TAIL_FADE, false, false, 0, 0, false);
            book(1, ember.lifetime());
            stage.spark(shell.fromX() + at * (shell.x() - shell.fromX()), shell.fromY() + at * (shell.y() - shell.fromY()),
                shell.fromZ() + at * (shell.z() - shell.fromZ()), ember, big ? 1.3f : 0.7f);
        }
    }

    public int live() {
        return live;
    }
}
