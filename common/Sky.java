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
    static final int MAX_LATE_TICKS = LaunchEvent.MAX_LATE_TICKS;
    /** Rockets waiting to burst; many players firing rockets with three stages need hundreds. */
    static final int MAX_WAITING = 512;
    /** Sounds started in one tick. The game has a few hundred voices for everything it plays. */
    static final int MAX_SOUNDS_A_TICK = 24;
    /**
     * Particles alive with words and drawings on top, which may go over {@link #MAX_LIVE} to stay whole.
     */
    static final int MAX_WITH_WORDS = 14_000;
    /** With room for fewer sparks than this a burst only flashes. */
    private static final int FEWEST = 8;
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
        /** The game's particle setting: 0 all, 1 decreased, 2 minimal. */
        default int particles() { return 0; }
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
    private final LaunchSchedule waiting = new LaunchSchedule(MAX_WAITING);
    private final List<ShellEvent> flying = new ArrayList<>();
    private final List<Opening> opening = new ArrayList<>();
    private final BurstSound.Queue sounds = new BurstSound.Queue(1024);
    /** What stops burning at each coming tick. */
    private final int[] ending = new int[MEMORY];
    private int live;
    /**
     * Ticks this sky has lived. The world's clock jumps back whenever a slow server sets it right,
     * but sparks keep burning, so everything here is timed by this one instead.
     */
    private long clock = MEMORY;
    /** The world's clock when last seen. */
    private long last = -1;

    public Sky(long seed) {
        random = new Random(seed);
    }

    /** Forgets everything, for a new world. */
    public void clear() {
        waiting.clear();
        flying.clear();
        opening.clear();
        sounds.clear();
        java.util.Arrays.fill(ending, 0);
        live = 0;
        last = -1;
    }

    /** The burst of a rocket. False, and nothing happens, if it is badly timed or too many are waiting already. */
    public boolean add(LaunchEvent event, long now, Eye eye) {
        if (!event.isSchedulable(now)) return false;
        look(now);
        // What is late starts now, and is heard from now on too.
        LaunchEvent own = new LaunchEvent(event.effect(), event.x(), event.y(), event.z(),
            clock + Math.max(0, event.startTick() - now), event.seed(), event.star());
        if (!waiting.add(own, clock)) return false;
        sounds.delayed = ClientSettings.current().soundDelay();
        sounds.add(own, eye.x, eye.y, eye.z);
        return true;
    }

    /** False, and nothing happens, if it is badly timed or too many are flying already. */
    public boolean add(ShellEvent event, long now, Eye eye) {
        if (flying.size() >= MAX_FLYING || event.launchTick() - now > LaunchEvent.MAX_DELAY_TICKS
            || now - event.burstTick() > MAX_LATE_TICKS) return false;
        look(now);
        ShellEvent shell = new ShellEvent(event.caliber(), event.star(), event.fromX(), event.fromY(), event.fromZ(),
            event.x(), event.y(), event.z(), clock + event.launchTick() - now, event.rise());
        flying.add(shell);
        sounds.delayed = ClientSettings.current().soundDelay();
        boolean mortar = shell.caliber() == Caliber.EIGHT_INCH;
        sounds.add(mortar ? THUMP : LIFT, shell.fromX(), shell.fromY(), shell.fromZ(), shell.launchTick(), eye.x, eye.y, eye.z);
        boolean queued = sounds.addBurst(shell.star().shape(), shell.star(), shell.caliber().volume, shell.caliber().pitch,
            shell.x(), shell.y(), shell.z(), shell.burstTick(), eye.x, eye.y, eye.z);
        if (queued) sounds.chime(shell.star(), event.launchTick(), shell.x(), shell.y(), shell.z(),
            shell.burstTick(), eye.x, eye.y, eye.z);
        if (mortar) sounds.add(BOOM, shell.x(), shell.y(), shell.z(), shell.burstTick(), eye.x, eye.y, eye.z);
        return true;
    }

    /** Call once per client tick, but not while the game is paused or frozen. */
    public void tick(long now, Eye eye, Stage stage) {
        look(now);
        for (LaunchEvent event : waiting.poll(clock)) {
            burst(event.effect(), event.star(), Caliber.ROCKET, event.x(), event.y(), event.z(), now, eye, stage);
        }
        for (int i = flying.size() - 1; i >= 0; i--) {
            ShellEvent shell = flying.get(i);
            if (clock >= shell.burstTick()) {
                flying.remove(i);
                burst(shell.star().shape(), shell.star(), shell.caliber(), shell.x(), shell.y(), shell.z(), now, eye, stage);
            } else if (clock >= shell.launchTick()) {
                tail(shell, eye, stage);
            }
        }
        opening.removeIf(part -> {
            if (part.tick > clock) return false;
            show(part, stage);
            return true;
        });
        List<BurstSound.Pending> due = sounds.poll(clock);
        for (BurstSound.Pending sound : due.subList(0, Math.min(due.size(), MAX_SOUNDS_A_TICK))) {
            stage.sound(sound.sound(), sound.x(), sound.y(), sound.z());
        }
    }

    /** A burst that starts now, from a shot or from a rocket. */
    public void burst(int shape, Star star, Caliber caliber, double x, double y, double z, long now, Eye eye, Stage stage) {
        look(now);
        ClientSettings settings = ClientSettings.current();
        double far = eye.distance(x, y, z);
        if (far > settings.distance()) return;
        double share = settings.particles().share(stage.particles());
        int limit = (int) (MAX_LIVE * share);
        int room = Math.max(0, limit - live);
        double[] basis = Facing.basis(x, y, z, eye.x, eye.y, eye.z, eye.yaw);
        List<Sparks.Spark> all = new ArrayList<>();
        // Words inside each other could not be read.
        boolean word = Shapes.isWord(shape);
        int most = !word ? room / 2 : Math.min(room / DRAWING_SHARE, share == 1 ? Integer.MAX_VALUE : (int) (share * full(star)));
        if (!word && most < FEWEST) {
            if (!settings.reducedFlashes()) stage.flash(x, y, z, color(shape, star));
            return;
        }
        for (int layer = 0; layer < (word ? 1 : caliber.layers); layer++) {
            double size = caliber.spread * (1 - 0.25 * layer);
            for (Sparks.Spark s : Sparks.of(shape, star, basis, random.nextLong(), most)) all.add(scale(s, size, caliber));
        }
        int color = all.getFirst().color();
        double near = Math.min(1, FULL_DETAIL * Math.max(1, caliber.spread) / Math.max(1, far));
        // Half a word says nothing, so without room for all of it there is only the flash.
        List<Sparks.Spark> kept = word && all.size() > MAX_WITH_WORDS - live ? List.of() : thin(all, share * near, room / 2, word);
        float size = caliber.sparkSize * (float) Math.min(1.6, Math.sqrt(word ? 1 / near : (double) all.size() / Math.max(1, kept.size())));
        // Larger sparks turn the dots of a letter into strokes, and those of a drawing into areas.
        if (word) size *= (shape == Shapes.DRAWING ? DRAWING_SPARKS : WORD_SPARKS) * (float) Math.sqrt(Math.max(1, full(star) / (double) all.size()));
        for (int part = 0; part < caliber.openTicks; part++) {
            List<Sparks.Spark> sparks = new ArrayList<>();
            for (int i = part; i < kept.size(); i += caliber.openTicks) sparks.add(settings.reducedFlashes() ? calm(kept.get(i), settings) : kept.get(i));
            Opening piece = new Opening(clock + part, x, y, z, sparks, size, part);
            // Later parts start where they would have been by then, so the burst still opens as one.
            if (part == 0) show(piece, stage);
            else opening.add(piece);
        }
        if (!settings.reducedFlashes()) stage.flash(x, y, z, color);
    }

    /** Sparks of a word or drawing with room for all of them. */
    private static int full(Star star) {
        return star.shape() == Shapes.DRAWING ? Drawing.sparks(star.text()) : Sparks.letters(star, Integer.MAX_VALUE);
    }

    /** What a burst flashes in when it has no sparks to take the color from. */
    private static int color(int shape, Star star) {
        return star == null ? ClientRenderer.color(Shapes.engine(shape), 0, 0) : Dyes.glow(star.colors().getFirst());
    }

    /** For players who are sensitive to light. */
    private static Sparks.Spark calm(Sparks.Spark s, ClientSettings settings) {
        return new Sparks.Spark(s.vx(), s.vy(), s.vz(), s.gravity(), s.lifetime(), settings.color(s.color()), settings.color(s.fade()),
            s.trail(), false, s.split(), s.delay(), s.spinning(), s.swim());
    }

    private static Sparks.Spark scale(Sparks.Spark s, double size, Caliber caliber) {
        if (caliber == Caliber.ROCKET) return s;
        return new Sparks.Spark(s.vx() * size, s.vy() * size, s.vz() * size, (float) (s.gravity() * Math.sqrt(caliber.spread)),
            (int) Math.round(s.lifetime() * caliber.life), s.color(), s.fade(), s.trail(), s.twinkle(), s.split(), s.delay(), s.spinning(), s.swim());
    }

    /**
     * As many of these as distance and the shared limit allow, spread over the whole burst, and
     * books them. A word would lose parts of its letters, so it only ever loses trails.
     *
     * @param order all sparks of the burst, in an order of their own; gets shuffled
     * @param room  half of what is left, so the next burst also gets something
     */
    private List<Sparks.Spark> thin(List<Sparks.Spark> order, double detail, int room, boolean word) {
        Collections.shuffle(order, random);
        int most = word ? order.size() : (int) Math.ceil(order.size() * detail);
        List<Sparks.Spark> kept = new ArrayList<>();
        int whole = 0;
        for (int i = 0; i < most; i++) whole += cost(order.get(i));
        // Trails cost the most and are missed the least, so they go first.
        double trails = Math.min(detail, whole <= room ? 1 : (double) room / whole);
        for (int i = 0; i < most; i++) {
            Sparks.Spark s = order.get(i);
            if (s.trail() && s.split() == 0 && (random.nextDouble() > trails || word && cost(s) > room)) {
                s = new Sparks.Spark(s.vx(), s.vy(), s.vz(), s.gravity(), s.lifetime(), s.color(), s.fade(), false, s.twinkle(), 0, s.delay(), s.spinning(), s.swim());
            }
            int cost = cost(s);
            if (cost > room && !word) continue;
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
        ending[(int) ((clock + Math.min(MEMORY - 1, ticks)) % MEMORY)] += cost;
    }

    /** Moves on as far as the world has, or one tick if its clock was set back. */
    private void look(long now) {
        long passed = last < 0 || now == last ? 0 : now < last ? 1 : now - last;
        last = now;
        if (passed >= MEMORY) {
            java.util.Arrays.fill(ending, 0);
            live = 0;
            clock += passed;
            return;
        }
        for (; passed > 0; passed--) {
            int slot = (int) (++clock % MEMORY);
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

    private void tail(ShellEvent shell, Eye eye, Stage stage) {
        ClientSettings settings = ClientSettings.current();
        boolean big = shell.caliber() == Caliber.EIGHT_INCH;
        double middle = ShellEvent.progress(clock - shell.launchTick(), shell.rise());
        double far = eye.distance(shell.x(), shell.y(), shell.z()), share = settings.particles().share(stage.particles());
        if (far > settings.distance()) return;
        int count = far > 2 * FULL_DETAIL ? 1 : (int) Math.ceil(share * (big ? 5 : 2));
        for (int i = 0; i < count && live < MAX_LIVE * share; i++) {
            double at = Math.max(0, middle - random.nextDouble() * 0.05);
            Sparks.Spark ember = new Sparks.Spark(random.nextGaussian() * 0.015, -0.03, random.nextGaussian() * 0.015,
                Sparks.GRAVITY, 10 + random.nextInt(big ? 16 : 8), settings.color(TAIL), settings.color(TAIL_FADE), false, false, 0, 0, false);
            book(1, ember.lifetime());
            stage.spark(shell.fromX() + at * (shell.x() - shell.fromX()), shell.fromY() + at * (shell.y() - shell.fromY()),
                shell.fromZ() + at * (shell.z() - shell.fromZ()), ember, big ? 1.3f : 0.7f);
        }
    }

    public int live() {
        return live;
    }
}
