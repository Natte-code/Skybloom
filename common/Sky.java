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
    private static final int MEMORY = 1024;
    /** Blocks within which a rocket-sized burst has every spark; bigger ones keep them longer. */
    private static final double FULL_DETAIL = 64;
    /** No star makes a burst wider than this many times a rocket's, or than its shell alone is. */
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

    /** A burst, or only another flash of it, that comes later. */
    private record Late(long tick, int shape, Star star, Caliber caliber, double x, double y, double z, double part) {}

    private final Random random;
    private final LaunchSchedule waiting = new LaunchSchedule(MAX_WAITING);
    private final List<ShellEvent> flying = new ArrayList<>();
    private final List<Opening> opening = new ArrayList<>();
    private final List<Late> later = new ArrayList<>();
    private final BurstSound.Queue sounds = new BurstSound.Queue(1024);
    /** What stops burning at each coming tick of {@link #burnt}. */
    private final int[] ending = new int[MEMORY];
    private int live;
    /** Ticks that sparks have burnt. They know no clock: when the world's jumps ahead they still burn as long as before. */
    private long burnt;
    /**
     * Ticks this sky has lived. The world's clock jumps back whenever a slow server sets it right,
     * so everything still to come is timed by this one instead.
     * Far enough from 0 for a shell that is heard of late.
     */
    private long clock = 1000;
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
        later.clear();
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
        sounds.lift(shell.caliber(), shell.fromX(), shell.fromY(), shell.fromZ(), shell.launchTick(), eye.x, eye.y, eye.z);
        sounds.addBurst(shell.caliber(), shell.star().shape(), shell.star(), event.launchTick(), shell.x(), shell.y(), shell.z(),
            shell.burstTick(), eye.x, eye.y, eye.z);
        return true;
    }

    /** Call once per client tick, but not while the game is paused or frozen. */
    public void tick(long now, Eye eye, Stage stage) {
        look(now);
        int out = (int) (++burnt % MEMORY);
        live -= ending[out];
        ending[out] = 0;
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
        for (int i = 0; i < later.size(); i++) {
            Late late = later.get(i);
            if (late.tick > clock) continue;
            later.remove(i--);
            ClientSettings settings = ClientSettings.current();
            if (late.part > 0) open(late.shape, late.star, late.caliber, late.x, late.y, late.z, late.part, eye, stage);
            else if (!settings.reducedFlashes() && eye.distance(late.x, late.y, late.z) <= reach(settings, late.caliber)) stage.flash(late.x, late.y, late.z, 0xffffff);
        }
        List<BurstSound.Pending> due = sounds.poll(clock);
        // What there are no voices for is what is missed the least.
        if (due.size() > MAX_SOUNDS_A_TICK) due.sort(java.util.Comparator.comparing((BurstSound.Pending s) -> !s.sound().sound().contains("blast"))
            .thenComparing(s -> -s.sound().loudness(eye.distance(s.x(), s.y(), s.z()))));
        for (BurstSound.Pending sound : due.subList(0, Math.min(due.size(), MAX_SOUNDS_A_TICK))) {
            stage.sound(sound.sound(), sound.x(), sound.y(), sound.z());
        }
    }

    /** A burst that starts now, from a shot or from a rocket. Its star may make it wait or repeat it. */
    public void burst(int shape, Star star, Caliber caliber, double x, double y, double z, long now, Eye eye, Stage stage) {
        look(now);
        long start = clock + Effects.wait(star);
        if (start == clock) open(shape, star, caliber, x, y, z, 1, eye, stage);
        else later(new Late(start, shape, star, caliber, x, y, z, 1));
        if (Effects.has(star, Modifier.DOUBLE_BURST)) later(new Late(start + Effects.SECOND, shape, star, caliber, x, y, z, Effects.SECOND_SIZE));
        if (Effects.has(star, Modifier.THUNDER)) later(new Late(start + Effects.THUNDER_FLASH, shape, star, caliber, x, y, z, 0));
    }

    private void later(Late late) {
        if (later.size() < MAX_WAITING) later.add(late);
    }

    /** @param part how large it is against the first one of a double burst */
    private void open(int shape, Star star, Caliber caliber, double x, double y, double z, double part, Eye eye, Stage stage) {
        ClientSettings settings = ClientSettings.current();
        double far = eye.distance(x, y, z);
        if (far > reach(settings, caliber)) return;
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
            double size = Math.min(caliber.spread, Math.max(WIDEST, caliber.spread) / Effects.size(star)) * (1 - Math.min(0.25, 0.9 / caliber.layers) * layer) * part;
            for (Sparks.Spark s : Sparks.of(shape, star, basis, random.nextLong(), most)) all.add(scale(s, size, caliber));
        }
        int color = all.getFirst().color();
        double near = Math.min(1, FULL_DETAIL * Math.max(1, caliber.spread * Effects.size(star)) / Math.max(1, far)) * (part < 1 ? Effects.SECOND_SHARE : 1);
        // Half a word says nothing, so without room for all of it there is only the flash.
        List<Sparks.Spark> kept = word && all.size() > MAX_WITH_WORDS - live ? List.of() : thin(all, share * near, room / 2, word);
        float size = caliber.sparkSize * (float) Math.min(1.6, Math.sqrt(word ? 1 / near : ends(all) / Math.max(1, ends(kept))));
        // Larger sparks turn the dots of a letter into strokes, and those of a drawing into areas.
        if (word) size *= (shape == Shapes.DRAWING ? DRAWING_SPARKS : WORD_SPARKS) * (float) Math.sqrt(Math.max(1, full(star) / (double) all.size()));
        // Those that break up are few, and do it all at once and equally wide.
        int parts = all.getFirst().split() > 0 ? 1 : caliber.openTicks;
        for (int late = 0; late < parts; late++) {
            List<Sparks.Spark> sparks = new ArrayList<>();
            for (int i = late; i < kept.size(); i += parts) sparks.add(settings.reducedFlashes() ? kept.get(i).calm(settings) : kept.get(i));
            Opening piece = new Opening(clock + late, x, y, z, sparks, size, late);
            // Later parts start where they would have been by then, so the burst still opens as one.
            if (late == 0) show(piece, stage);
            else opening.add(piece);
        }
        if (!settings.reducedFlashes()) stage.flash(x, y, z, color);
    }

    /** How far away a burst is drawn: the player's setting, and further for the shells made to be seen from further away. */
    private static double reach(ClientSettings settings, Caliber caliber) {
        return settings.distance() * Math.max(1, caliber.range / Caliber.EIGHT_INCH.range);
    }

    /** Sparks at the end, when some have broken up. */
    private static double ends(List<Sparks.Spark> sparks) {
        return sparks.stream().mapToInt(s -> Math.max(1, s.split())).sum();
    }

    /** Sparks of a word or drawing with room for all of them. */
    private static int full(Star star) {
        return star.shape() == Shapes.DRAWING ? Drawing.sparks(star.text()) : Sparks.letters(star, Integer.MAX_VALUE);
    }

    /** What a burst flashes in when it has no sparks to take the color from. */
    private static int color(int shape, Star star) {
        return star == null ? ClientRenderer.color(Shapes.engine(shape), 0, 0) : Dyes.glow(star.colors().getFirst());
    }

    private static Sparks.Spark scale(Sparks.Spark s, double size, Caliber caliber) {
        if (caliber == Caliber.ROCKET && size == 1) return s;
        return new Sparks.Spark(s.vx() * size, s.vy() * size, s.vz() * size, (float) (s.gravity() * Math.sqrt(caliber.spread)),
            (int) Math.round(s.lifetime() * caliber.life), s.color(), s.fade(), s.trail(), s.twinkle(), s.split(), s.delay(), s.spinning(), s.swim(),
            s.style().scaled(size, caliber.life));
    }

    /**
     * As many of these as distance and the shared limit allow, spread over the whole burst, and
     * books them. A word would lose parts of its letters, so it only ever loses trails; where sparks
     * break up each of them is a part of the shape, so they break into fewer pieces instead.
     *
     * @param order all sparks of the burst, in an order of their own; gets shuffled
     * @param room  half of what is left, so the next burst also gets something
     */
    private List<Sparks.Spark> thin(List<Sparks.Spark> order, double detail, int room, boolean word) {
        Collections.shuffle(order, random);
        int most = word || order.getFirst().split() > 0 ? order.size() : (int) Math.ceil(order.size() * detail);
        List<Sparks.Spark> kept = new ArrayList<>();
        int whole = 0;
        for (int i = 0; i < most; i++) whole += cost(order.get(i));
        // Trails cost the most and are missed the least, so they go first.
        double trails = Math.min(detail, whole <= room ? 1 : (double) room / whole);
        for (int i = 0; i < most; i++) {
            Sparks.Spark s = order.get(i);
            if (s.trail() && (random.nextDouble() > trails || word && cost(s) > room)) {
                s = s.withoutTrail();
            }
            if (s.split() > 0) s = s.intoFewer(trails);
            int cost = cost(s);
            if (cost > room && !word) continue;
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
        ending[(int) ((burnt + Math.min(MEMORY - 1, ticks)) % MEMORY)] += cost;
    }

    /** Moves on as far as the world has, or one tick if its clock was set back. */
    private void look(long now) {
        long passed = last < 0 || now == last ? 0 : now < last ? 1 : now - last;
        last = now;
        clock += passed;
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
                if (s.swim() != 0) {
                    double[] v = Sparks.Spark.steer(s.swim() + i, vx, vy, vz);
                    vx = v[0];
                    vy = v[1];
                    vz = v[2];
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
                s.swim() == 0 ? 0 : s.swim() + elapsed,
                flight != null ? flight.rest(s.style(), elapsed) : s.style().after(elapsed, 0, 0)), part.size * (float) s.style().size());
        }
    }

    private void tail(ShellEvent shell, Eye eye, Stage stage) {
        ClientSettings settings = ClientSettings.current();
        boolean big = shell.caliber().isShell();
        double middle = ShellEvent.progress(clock - shell.launchTick(), shell.rise());
        double far = eye.distance(shell.x(), shell.y(), shell.z()), share = settings.particles().share(stage.particles());
        if (far > reach(settings, shell.caliber())) return;
        int count = far > 2 * FULL_DETAIL ? 1 : (int) Math.ceil(share * (big ? 2 + shell.caliber().layers : 2));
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
