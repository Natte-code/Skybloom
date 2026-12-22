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
    /** No burst is this many times as wide as a rocket's or wider, whatever its star and its shell add up to. */
    private static final double WIDEST = 4;
    private static final float WORD_SPARKS = 1.6f, DRAWING_SPARKS = 2.6f;
    /** A drawing takes at most this part of the sparks that are left; the next one needs some too. */
    private static final int DRAWING_SHARE = 6;
    private static final int TAIL = 0xFFD9A0, TAIL_FADE = 0xB3541E;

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

    /** A burst, or only another flash of it, that comes later. */
    private record Late(long tick, int shape, Star star, Caliber caliber, double x, double y, double z, double part) {}

    private final Random random;
    private final List<ShellEvent> flying = new ArrayList<>();
    private final List<Opening> opening = new ArrayList<>();
    private final List<Late> waiting = new ArrayList<>();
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
        waiting.clear();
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
        sounds.lift(mortar, shell.fromX(), shell.fromY(), shell.fromZ(), shell.launchTick(), eye.x, eye.y, eye.z);
        sounds.addBurst(shell.caliber(), shell.star().shape(), shell.star(), shell.launchTick(), shell.x(), shell.y(), shell.z(),
            shell.burstTick(), eye.x, eye.y, eye.z);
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
        for (int i = 0; i < waiting.size(); i++) {
            Late late = waiting.get(i);
            if (late.tick > now) continue;
            waiting.remove(i--);
            if (late.part == 0) stage.flash(late.x, late.y, late.z, 0xffffff);
            else open(late.shape, late.star, late.caliber, late.x, late.y, late.z, late.part, now, eye, stage);
        }
        for (BurstSound.Pending due : sounds.poll(now)) stage.sound(due.sound(), due.x(), due.y(), due.z());
    }

    /** A burst that starts now, from a shot or from a rocket. Its star may make it wait or repeat it. */
    public void burst(int shape, Star star, Caliber caliber, double x, double y, double z, long now, Eye eye, Stage stage) {
        long start = now + Effects.wait(star);
        if (start == now) open(shape, star, caliber, x, y, z, 1, now, eye, stage);
        else later(new Late(start, shape, star, caliber, x, y, z, 1));
        if (Effects.has(star, Modifier.DOUBLE_BURST)) later(new Late(start + Effects.SECOND, shape, star, caliber, x, y, z, Effects.SECOND_SIZE));
        if (Effects.has(star, Modifier.THUNDER)) later(new Late(start + Effects.THUNDER_FLASH, shape, star, caliber, x, y, z, 0));
    }

    private void later(Late late) {
        if (waiting.size() < 2 * MAX_FLYING) waiting.add(late);
    }

    /** @param part how large it is against the first one of a double burst */
    private void open(int shape, Star star, Caliber caliber, double x, double y, double z, double part, long now, Eye eye, Stage stage) {
        forget(now);
        double[] basis = Facing.basis(x, y, z, eye.x, eye.y, eye.z, eye.yaw);
        List<Sparks.Spark> all = new ArrayList<>();
        // Words inside each other could not be read.
        boolean word = Shapes.isWord(shape);
        for (int layer = 0; layer < (word ? 1 : caliber.layers); layer++) {
            double size = Math.min(caliber.spread, WIDEST / Effects.size(star)) * (1 - 0.25 * layer) * part;
            for (Sparks.Spark s : Sparks.of(shape, star, basis, random.nextLong(), (MAX_LIVE - live) / DRAWING_SHARE)) all.add(scale(s, size, caliber));
        }
        int color = all.getFirst().color();
        double detail = Math.min(1, FULL_DETAIL * Math.max(1, caliber.spread * Effects.size(star)) / Math.max(1, eye.distance(x, y, z)))
            * (part < 1 ? Effects.SECOND_SHARE : 1);
        List<Sparks.Spark> kept = thin(all, detail, word);
        float size = caliber.sparkSize * (float) Math.min(1.6, Math.sqrt(word ? 1 / detail : (double) all.size() / Math.max(1, kept.size())));
        // Larger sparks turn the dots of a letter into strokes, and those of a drawing into areas.
        if (word) size *= shape == Shapes.DRAWING
            ? DRAWING_SPARKS * (float) Math.sqrt((double) Drawing.sparks(star.text()) / all.size()) : WORD_SPARKS;
        for (int late = 0; late < caliber.openTicks; late++) {
            List<Sparks.Spark> sparks = new ArrayList<>();
            for (int i = late; i < kept.size(); i += caliber.openTicks) sparks.add(kept.get(i));
            Opening piece = new Opening(now + late, x, y, z, sparks, size, late);
            // Later parts start where they would have been by then, so the burst still opens as one.
            if (late == 0) show(piece, stage);
            else opening.add(piece);
        }
        stage.flash(x, y, z, color);
    }

    private static Sparks.Spark scale(Sparks.Spark s, double size, Caliber caliber) {
        if (caliber == Caliber.ROCKET && size == 1) return s;
        return new Sparks.Spark(s.vx() * size, s.vy() * size, s.vz() * size, (float) (s.gravity() * Math.sqrt(caliber.spread)),
            (int) Math.round(s.lifetime() * caliber.life), s.color(), s.fade(), s.trail(), s.twinkle(), s.split(), s.delay(), s.spinning(),
            s.style().scaled(size, caliber.life));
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
                s = s.withoutTrail();
            }
            int cost = cost(s);
            if (cost > room) continue;
            room -= cost;
            book(cost, s.delay() + s.lifetime() + (s.trail() ? 30 : 0) + (s.split() > 0 ? 24 : 0) + (s.style().pop() > 0 ? 8 : 0));
            kept.add(s);
        }
        return kept;
    }

    /** Most particles one spark is at any moment, with the trail or the pieces it leaves. */
    static int cost(Sparks.Spark spark) {
        int trail = spark.trail() ? Math.min(15, spark.lifetime() / 4) : 0;
        boolean pops = spark.style().pop() > 0;
        return 1 + trail + (spark.split() > 0 ? spark.split() * (pops ? Sparks.POPS : 1) : pops ? Sparks.POPS - 1 : 0);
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
            Flight flight = Flight.of(s);
            for (int i = 0; i < elapsed; i++) {
                if (s.spinning()) {
                    double oldX = vx;
                    vx = Sparks.Spark.turnX(vx, vz);
                    vz = Sparks.Spark.turnZ(oldX, vz);
                }
                if (flight != null) {
                    flight.step(vx, vy, vz);
                    vx = flight.vx;
                    vy = flight.vy;
                    vz = flight.vz;
                    x += flight.dx;
                    y += flight.dy;
                    z += flight.dz;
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
                flight != null ? flight.rest(s.style(), elapsed) : s.style().after(elapsed, 0, 0)), part.size * (float) s.style().size());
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
