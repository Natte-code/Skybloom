package dev.skybloom;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Turns a star into the sparks the game itself then flies. A shape only decides how each spark is
 * thrown; drag, gravity, fading, blinking and trails follow the rules of vanilla's firework
 * sparks, so our bursts move like Minecraft's own.
 *
 * <p>Each tick a spark falls {@code 0.04 * gravity}, moves by its velocity and keeps 91% of it.
 * It therefore ends up about eleven times its first step away.
 */
public final class Sparks {
    /** Share of its speed a spark keeps each tick, as in vanilla. */
    public static final double DRAG = 0.91;
    /** Vanilla's gravity for firework sparks. */
    public static final float GRAVITY = 0.1f;
    /** Blocks a spark travels per block per tick of launch speed, before gravity. */
    static final double REACH = 1 / (1 - DRAG);
    /** Ticks after which a splitting spark breaks up. */
    public static final int SPLIT_AGE = 13;
    /** The color of {@link Modifier#GOLD_GLITTER}. */
    static final int GOLD = 0xffd24a;
    /** Small sparks a crackling one ends in. */
    public static final int POPS = 3;
    /** A strobing spark flashes this many ticks out of every so many. */
    private static final int STROBE_TICKS = 11, STROBE_LIT = 3;
    /** Size of the inner burst of {@link Distribution#CORE}. */
    private static final double CORE_SIZE = 0.45;
    /** Pieces of a cluster's shell; as many as this make a ball instead of a few loose stars. */
    private static final int CLUSTER_SPLIT = 42;
    /** With at least this many pieces they fly apart as a ball. */
    private static final int BALL = 12;
    /** Most sparks one star throws; only a drawing throws more, up to 1024. */
    public static final int MAX_SPARKS = 400;

    /**
     * One spark leaving the middle of the burst.
     *
     * @param vx       blocks per tick; also {@code vy}, {@code vz}
     * @param gravity  vanilla's scale, see {@link #GRAVITY}
     * @param lifetime ticks; the spark fades during the second half
     * @param color    {@code 0xRRGGBB}
     * @param fade     color it turns to in the second half, equal to {@code color} for none
     * @param trail    leaves sparks behind during the first half
     * @param split    breaks into this many sparks at {@link #SPLIT_AGE}, 0 for never
     * @param swim     where it is on a crooked way of its own, see {@link #steer}; 0 flies straight
     * @param style    what the star's modifiers do to it on its way
     */
    public record Spark(double vx, double vy, double vz, float gravity, int lifetime, int color, int fade,
                        boolean trail, boolean twinkle, int split, int delay, boolean spinning, int swim, Style style) {
        /** Ticks a swimming spark keeps turning the same way, and how far each tick. */
        private static final int BEND = 7;
        private static final double TURN = 0.24, KEEP = 0.975 / DRAG;

        public Spark(double vx, double vy, double vz, float gravity, int lifetime, int color, int fade,
                     boolean trail, boolean twinkle, int split, int delay, boolean spinning) {
            this(vx, vy, vz, gravity, lifetime, color, fade, trail, twinkle, split, delay, spinning, 0, Style.PLAIN);
        }

        Spark(double vx, double vy, double vz, float gravity, int lifetime, int color, int fade,
              boolean trail, boolean twinkle, int split, int delay, boolean spinning, int swim) {
            this(vx, vy, vz, gravity, lifetime, color, fade, trail, twinkle, split, delay, spinning, swim, Style.PLAIN);
        }

        /** For players who are sensitive to light: the same without blinking and in gentler colors. */
        Spark calm(ClientSettings settings) {
            return new Spark(vx, vy, vz, gravity, lifetime, settings.color(color), settings.color(fade),
                trail, false, split, delay, spinning, swim, style.calm(settings));
        }

        /** Whether it is drawn at this age. */
        public boolean visible(int age) {
            return visible(age, true);
        }

        /** @param blinks false for players who are sensitive to light */
        boolean visible(int age, boolean blinks) {
            // Blinks as vanilla's.
            if (blinks && twinkle && age >= lifetime / 3 && (age + lifetime) / 3 % 2 != 0) return false;
            int since = age + style.began();
            return since >= style.lit() && (!blinks || !style.strobe() || since < 5 || (since + style.salt()) % STROBE_TICKS < STROBE_LIT);
        }

        /** Whether it leaves a spark of its trail behind now. */
        public boolean sheds(int age) {
            return trail && age < lifetime / 2 && (age + lifetime) % 2 == 0 && age + style.began() >= style.lit();
        }

        /** What it leaves behind, which stays where it is; it is already half burnt. */
        public Spark shed(int life) {
            return new Spark(0, 0, 0, GRAVITY, life, color, fade, false, twinkle, 0, 0, false, 0, style.left());
        }

        /** How many {@linkplain Sparks#piece pieces} it ends in at this age, usually 0. */
        public int pieces(int age) {
            return split > 0 && age == SPLIT_AGE ? split : style.pop() > 0 && age + style.began() == style.pop() ? POPS : 0;
        }

        /** The color it has now if it runs through several, or -1 for the game's own rule. */
        public int colorAt(int age) {
            List<Integer> colors = style.colors();
            int whole = lifetime + style.began(), end = fade == color ? whole : whole / 2, since = age + style.began();
            if (colors.isEmpty() || since > end) return -1;
            double at = (double) since / end * (colors.size() - 1);
            int from = Math.min(colors.size() - 2, (int) at);
            // Stays with each color for a while, then turns to the next.
            return Colors.blend(colors.get(from), colors.get(from + 1), Math.max(0, Math.min(1, 2 * (at - from) - 0.5)));
        }

        /** The same breaking into only this part of its pieces, but never so few that the shape is lost. */
        Spark intoFewer(double part) {
            int pieces = Math.min(split, Math.max(split >= BALL ? BALL : 2, (int) Math.round(split * part)));
            return pieces == split ? this : new Spark(vx, vy, vz, gravity, lifetime, color, fade, trail, twinkle, pieces, delay, spinning, swim, style);
        }

        Spark withoutTrail() {
            return new Spark(vx, vy, vz, gravity, lifetime, color, fade, false, twinkle, split, delay, spinning, swim, style);
        }

        /**
         * The next velocity of a spark that swims: it hardly slows down and bends another way every
         * few ticks. Call it each tick with {@code swim} one higher; sparks with the same number
         * and speed take the same way.
         */
        public static double[] steer(int swim, double x, double y, double z) {
            Random bend = new Random(swim / BEND * 0x5DEECE66DL);
            double up = 2 * bend.nextDouble() - 1, around = 2 * Math.PI * bend.nextDouble(), flat = Math.sqrt(1 - up * up);
            double ax = flat * Math.cos(around), az = flat * Math.sin(around);
            double cos = Math.cos(TURN), sin = Math.sin(TURN), along = (ax * x + up * y + az * z) * (1 - cos);
            return new double[] {KEEP * (x * cos + (up * z - az * y) * sin + ax * along),
                KEEP * (y * cos + (az * x - ax * z) * sin + up * along), KEEP * (z * cos + (ax * y - up * x) * sin + az * along)};
        }

        // Rotate horizontal velocity without adding energy. Trails stay where they were shed.
        private static final double COS = StrictMath.cos(0.14);
        private static final double SIN = StrictMath.sin(0.14);
        public static double turnX(double x, double z) { return x * COS - z * SIN; }
        public static double turnZ(double x, double z) { return x * SIN + z * COS; }
    }

    private final int shape;
    /** Null for bursts of the data pack, which keep its colors. */
    private final Star star;
    private final StarPalette palette;
    private final double[] basis;
    /** Which way right, up and towards the viewer are, for flat shapes and others. */
    private final double[] view;
    private final Random random;
    private final List<Spark> sparks = new ArrayList<>();
    /** How far around or down each spark goes, for distributions that follow that. */
    private final List<Double> places = new ArrayList<>();
    /** When each spark lights up in {@link Modifier#PIECE_BY_PIECE}. */
    private final List<Double> order = new ArrayList<>();
    /** The letter or row that is being thrown. */
    private double turn;
    /** The color of the drawing's pixel that is being thrown. */
    private int pixel;
    /** Sparks there is room for; only words and drawings ask. */
    private int most = Integer.MAX_VALUE;

    private Sparks(int shape, Star star, double[] basis, double[] view, long seed) {
        this.shape = shape;
        this.star = star;
        this.basis = basis;
        this.view = view;
        palette = star == null ? null : StarPalette.of(star);
        random = new Random(seed);
    }

    /**
     * @param star  the design, or null for the data pack's version of the shape
     * @param basis {@link Facing#basis} for flat shapes; others only take from it where left and right are
     * @param seed  the same seed gives the same burst
     */
    public static List<Spark> of(int shape, Star star, double[] basis, long seed) {
        return of(shape, star, basis, seed, Integer.MAX_VALUE);
    }

    /** @param most sparks there is room for; words and drawings become coarser to fit, other shapes ignore it */
    static List<Spark> of(int shape, Star star, double[] basis, long seed, int most) {
        Sparks s = new Sparks(shape, star, Shapes.isFlat(shape) ? basis : null, basis == null ? new double[] {1, 0, 0, 0, 1, 0, 0, 0, 1} : basis, seed);
        s.most = most;
        s.burst();
        if (s.placed()) s.colorByPlace();
        s.applyModifiers(seed);
        if (star != null) Effects.apply(star, s.sparks, s.view, s.order, seed);
        return List.copyOf(s.sparks);
    }

    /** So many ticks at which sparks of a crackling star go off, spread like the pops themselves; no two are the same. */
    static int[] popTicks(Star star, Caliber caliber, int count) {
        Random random = new Random(0);
        int[] all = of(star.shape(), star, null, 0, 64).stream().mapToInt(s -> s.delay()
            + (s.split() > 0 ? SPLIT_AGE + piece(s, random).style().pop() : s.style().scaled(1, caliber.life).pop())).sorted().toArray();
        int[] ticks = new int[count];
        for (int i = 0; i < count; i++) ticks[i] = Math.max(all[(2 * i + 1) * all.length / (2 * count)], i == 0 ? 0 : ticks[i - 1] + 1);
        return ticks;
    }

    private void applyModifiers(long seed) {
        if (star == null) return;
        for (Modifier mod : star.modifiers()) {
            if (mod != Modifier.GOLD_GLITTER && mod != Modifier.HONEYCOMB_PERSISTENCE && mod != Modifier.PHANTOM_SLOW_FALL) continue;
            var params = ModifierCatalog.parameters(mod.key(), seed);
            int size = sparks.size();
            int glitter = Math.min(size, params.glitterSpecks());
            for (int i = 0; i < size; i++) {
                var s = sparks.get(i);
                boolean gold = (i * glitter) % size < glitter;
                // In a word every spark keeps its place.
                double speed = gold && !Shapes.isWord(shape) ? params.glitterScale() : 1;
                sparks.set(i, new Spark(s.vx * speed, s.vy * speed, s.vz * speed,
                    (float) (s.gravity * params.gravityScale()), s.lifetime + params.persistenceTicks(),
                    gold ? GOLD : s.color, gold ? 0xffea95 : s.fade, s.trail, gold || s.twinkle, s.split, s.delay, s.spinning, s.swim));
            }
        }
    }

    private boolean placed() {
        return star != null && shape != Shapes.DRAWING && switch (star.distribution()) {
            case RADIAL, LAYERED, SPLIT, SPIRAL -> true;
            default -> false;
        };
    }

    /** By order, not by angle or height, so every color shows even in a flat or lopsided shape. */
    private void colorByPlace() {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < sparks.size(); i++) order.add(i);
        order.sort(java.util.Comparator.comparing(places::get));
        int count = order.size();
        for (int i = 0; i < count; i++) {
            Spark s = sparks.get(order.get(i));
            sparks.set(order.get(i), new Spark(s.vx, s.vy, s.vz, s.gravity, s.lifetime, color(i, count, 0), color(i, count, 1),
                s.trail, s.twinkle, s.split, s.delay, s.spinning, s.swim));
        }
    }

    /** One of the pieces a spark breaks into. */
    public static Spark piece(Spark whole, Random random) {
        return piece(whole, random, ClientSettings.current());
    }

    /** @param settings how a pop looks; the other pieces look as the whole did */
    static Spark piece(Spark whole, Random random, ClientSettings settings) {
        Style style = whole.style();
        if (whole.split() == 0) {
            Spark pop = new Spark(random.nextGaussian() * 0.1, random.nextGaussian() * 0.1 + 0.03, random.nextGaussian() * 0.1, GRAVITY,
                9 + random.nextInt(8), 0xfff0b8, 0xffb43c, false, true, 0, 0, false, 0, style.left());
            return settings.reducedFlashes() ? pop.calm(settings) : pop;
        }
        double x, y, z;
        int life;
        if (whole.split() >= BALL) {
            // Enough of them for a ball, as large as the whole spark was fast.
            double speed = 0.34 * Math.sqrt(whole.vx * whole.vx + whole.vy * whole.vy + whole.vz * whole.vz) * (1 + 0.05 * random.nextGaussian());
            double up = 2 * random.nextDouble() - 1, flat = Math.sqrt(1 - up * up), angle = 2 * Math.PI * random.nextDouble();
            x = speed * flat * Math.cos(angle);
            y = speed * up;
            z = speed * flat * Math.sin(angle);
            life = 34 + random.nextInt(12);
        } else {
            x = random.nextGaussian() * 0.16 * style.size();
            y = random.nextGaussian() * 0.16 * style.size() + 0.04;
            z = random.nextGaussian() * 0.16 * style.size();
            life = 24 + random.nextInt(12);
        }
        if (style != Style.PLAIN) {
            // Goes on as the whole would have, except that it turns around where it is. Still dark, it burns longer.
            int lit = Math.max(0, style.lit() - SPLIT_AGE);
            life += lit;
            style = new Style(style.size(), random.nextInt() & 0x3fffffff, lit, 0, 0, 0, style.wind(), style.swim(), 0, 0, 0, 0, 0,
                style.pop() > 0 ? life * 2 / 3 + random.nextInt(5) : 0, style.strobe(), style.colors(), 0);
        }
        return new Spark(x, y, z, whole.style() == Style.PLAIN ? GRAVITY : whole.gravity(), life, whole.color(), whole.fade(),
            false, whole.twinkle(), 0, 0, false, 0, style);
    }

    private void burst() {
        switch (shape) {
            case Shapes.PEONY -> sphere(380, 0.62, 0.06, GRAVITY, 48);
            case Shapes.DANDELION -> sphere(260, 0.7, 0.01, 0.04f, 54);
            case Shapes.WILLOW -> willow();
            case Shapes.PALM -> palm();
            case Shapes.RAIN -> rain();
            case Shapes.COMET -> comet();
            case Shapes.CROSSETTE -> crossette();
            case Shapes.RING -> ring();
            case Shapes.LETTERS, Shapes.OUTLINE_LETTERS -> letters();
            case Shapes.DRAWING -> drawing();
            case Shapes.HEART -> figure(9, 5);
            case Shapes.STAR, Shapes.FLOWER, Shapes.SNOWFLAKE -> figure(8.5, 5);
            case Shapes.SPIRAL -> figure(9, 5);
            case Shapes.BROCADE, Shapes.CHRYSANTHEMUM, Shapes.ECHO -> figure(9, 5);
            case Shapes.WATERFALL, Shapes.JELLYFISH -> figure(8, 5);
            case Shapes.CROWN, Shapes.BUTTERFLY -> figure(8.5, 5);
            case Shapes.VORTEX -> figure(10, 5);
            case Shapes.CUBE -> figure(9.5, 5);
            case Shapes.SPRUCE, Shapes.LIGHTNING, Shapes.MOON -> figure(8.5, 5);
            case Shapes.DRAGON -> figure(10, 4);
            case Shapes.CLUSTER -> cluster();
            case Shapes.VOLCANO -> volcano();
            case Shapes.BEES -> bees();
            default -> figure(8, 5);
        }
    }

    /** A ball as dense as vanilla's large one, with evener directions. */
    private void sphere(int count, double speed, double spread, float gravity, int life) {
        double golden = Math.PI * (3 - Math.sqrt(5));
        double turn = random.nextDouble() * 2 * Math.PI;
        for (int i = 0; i < count; i++) {
            double y = 1 - 2 * (i + 0.5) / count;
            double flat = Math.sqrt(1 - y * y);
            double angle = i * golden + turn;
            double v = speed * (1 + spread * random.nextGaussian());
            add(i, count, v * flat * Math.cos(angle) + jitter(0.03), v * y + jitter(0.03),
                v * flat * Math.sin(angle) + jitter(0.03), gravity, life + random.nextInt(12), false, 0);
        }
    }

    /** Long-lived glowing branches that keep falling after the ball has opened. */
    private void willow() {
        int count = 70;
        for (int i = 0; i < count; i++) {
            double up = random.nextDouble() * 1.25 - 0.25;
            double flat = Math.sqrt(1 - up * up);
            double angle = 2 * Math.PI * (i + random.nextDouble()) / count;
            double v = 0.5 + 0.16 * random.nextDouble();
            add(i, count, v * flat * Math.cos(angle), v * up + 0.12, v * flat * Math.sin(angle),
                0.22f, 84 + random.nextInt(24), true, 0);
        }
    }

    /** A few thick fronds that arch outwards. */
    private void palm() {
        int fronds = 8, each = 20;
        double turn = random.nextDouble() * 2 * Math.PI;
        for (int f = 0; f < fronds; f++) {
            double angle = turn + 2 * Math.PI * f / fronds + jitter(0.12);
            double up = 0.38 + 0.2 * random.nextDouble();
            for (int k = 0; k < each; k++) {
                double v = 0.3 + 0.55 * k / (each - 1);
                add(f * each + k, fronds * each, v * Math.cos(angle) + jitter(0.025), v * up + 0.2 + jitter(0.025),
                    v * Math.sin(angle) + jitter(0.025), 0.2f, 52 + random.nextInt(14), k > each / 2, 0);
            }
        }
    }

    /** A wide, flat puff that comes down as streaks. */
    private void rain() {
        int count = 110;
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * 2 * Math.PI;
            double v = 0.72 * Math.sqrt(random.nextDouble());
            add(i, count, v * Math.cos(angle), 0.1 + 0.22 * random.nextDouble(), v * Math.sin(angle),
                0.3f, 60 + random.nextInt(24), i % 3 == 0, 0);
        }
    }

    /** One bright head with a widening tail behind it. */
    private void comet() {
        int count = 120;
        double angle = random.nextDouble() * 2 * Math.PI;
        for (int i = 0; i < count; i++) {
            double along = 1 - Math.pow((double) i / count, 1.3);
            double loose = 0.015 + 0.09 * (1 - along);
            add(i, count, 0.95 * along * Math.cos(angle) + random.nextGaussian() * loose,
                0.6 * along + random.nextGaussian() * loose,
                0.95 * along * Math.sin(angle) + random.nextGaussian() * loose,
                0.14f, 44 + random.nextInt(16), i < 14, 0);
        }
    }

    /** Few heavy stars that each break up again on the way out. */
    private void crossette() {
        int count = 20;
        double golden = Math.PI * (3 - Math.sqrt(5));
        double turn = random.nextDouble() * 2 * Math.PI;
        for (int i = 0; i < count; i++) {
            double y = 1 - 2 * (i + 0.5) / count;
            double flat = Math.sqrt(1 - y * y);
            double angle = i * golden + turn;
            add(i, count, 0.7 * flat * Math.cos(angle) + jitter(0.03), 0.7 * y + jitter(0.03),
                0.7 * flat * Math.sin(angle) + jitter(0.03), GRAVITY, 48, true, 9);
        }
    }

    /** Few fast shells that each open into a ball. */
    private void cluster() {
        double turn = random.nextDouble() * 2 * Math.PI, cos = Math.cos(turn), sin = Math.sin(turn);
        for (int i = 0; i < Cluster.BALLS; i++) {
            Cluster way = Cluster.direction(i, Cluster.BALLS);
            double v = 0.88 * (1 + 0.04 * random.nextGaussian());
            add(i, Cluster.BALLS, v * (way.x() * cos - way.z() * sin), v * way.y() + 0.04, v * (way.x() * sin + way.z() * cos),
                GRAVITY, 48, true, CLUSTER_SPLIT);
        }
    }

    /** One spark after the other, straight up and heavy. */
    private void volcano() {
        int count = 300;
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * 2 * Math.PI;
            double wide = 0.6 * Math.pow(random.nextDouble(), 0.7);
            add(i, count, wide * Math.cos(angle), 1.9 - 1.1 * wide + jitter(0.2), wide * Math.sin(angle),
                1.1f, 46 + random.nextInt(14), i % 6 == 0, 0, i * Volcano.ERUPTS / count, 0);
        }
    }

    /** Each bee is a short row of sparks that follow the first one. */
    private void bees() {
        double turn = random.nextDouble() * 2 * Math.PI, cos = Math.cos(turn), sin = Math.sin(turn);
        for (int i = 0; i < Bees.TIPS; i++) {
            Cluster way = Cluster.direction(i, Bees.TIPS);
            double v = 0.42 + 0.2 * random.nextDouble();
            int swim = 1 + random.nextInt(1 << 24), life = 58 + random.nextInt(24);
            for (int k = 0; k < Bees.LENGTH; k++) {
                add(i, Bees.TIPS, v * (way.x() * cos - way.z() * sin), v * way.y(), v * (way.x() * sin + way.z() * cos),
                    0.02f, life, false, 0, k, swim);
            }
        }
    }

    /** One circle, a little tilted, as no real shell lies perfectly flat. */
    private void ring() {
        int count = 150;
        double tilt = 0.12 + 0.3 * random.nextDouble();
        double turn = random.nextDouble() * 2 * Math.PI;
        for (int i = 0; i < count; i++) {
            double angle = 2 * Math.PI * i / count;
            double v = 0.72 * (1 + 0.025 * random.nextGaussian());
            double x = v * Math.cos(angle), z = v * Math.sin(angle);
            double y = z * Math.sin(tilt);
            z *= Math.cos(tilt);
            add(i, count, x * Math.cos(turn) - z * Math.sin(turn), y + jitter(0.015),
                x * Math.sin(turn) + z * Math.cos(turn), GRAVITY, 48 + random.nextInt(12), false, 0);
        }
    }

    /**
     * The star's text. Every spark falls and slows down alike, so the words keep their shape while
     * they open, hang still and sink; they last longer than other bursts, to be read.
     */
    private void letters() {
        List<Letters.Dot> dots = Letters.of(star, most);
        int copies = copies(dots.size(), most);
        for (int i = 0; i < dots.size(); i++) {
            for (int k = 0; k < copies; k++) {
                turn = dots.get(i).letter();
                add(i, dots.size(), dots.get(i).x() / REACH + jitter(0.006), dots.get(i).y() / REACH + jitter(0.006), jitter(0.006),
                    0.03f, 84 + random.nextInt(12), false, 0);
            }
        }
    }

    /** Sparks lie on top of each other in short words, which would be thin otherwise. */
    private static int copies(int dots, int most) {
        return Math.max(1, Math.min(3, Math.min(300, most) / dots));
    }

    /** How many sparks {@link #of} makes of a text. */
    static int letters(Star star, int most) {
        int dots = Letters.of(star, most).size();
        return dots * copies(dots, most);
    }

    /** The star's drawing, which moves like a word. Every spark has the color of its pixel. */
    private void drawing() {
        List<Drawing.Dot> dots = Drawing.dots(star.text(), most);
        for (int i = 0; i < dots.size(); i++) {
            Drawing.Dot dot = dots.get(i);
            pixel = Dyes.glow(dot.dye());
            turn = -dot.y();
            add(i, dots.size(), dot.x() / REACH + jitter(0.003), dot.y() / REACH + jitter(0.003), jitter(0.006),
                0.03f, 84 + random.nextInt(12), false, 0);
        }
    }

    /** Throws sparks so that they open into the finished figure of {@link ParticleEngine}. */
    private void figure(double radius, int copies) {
        ParticleEngine engine = Shapes.engine(shape);
        int tips = engine.tips();
        double[] at = new double[tips * 3];
        int sample = switch (shape) {
            case Shapes.BROCADE, Shapes.WATERFALL -> 30;
            case Shapes.VORTEX -> 24;
            default -> engine.ticks();
        };
        engine.emit(sample, tips, (i, x, y, z) -> {
            at[3 * i] = x;
            at[3 * i + 1] = y;
            at[3 * i + 2] = z;
        });
        double middle = 0, farthest = 0;
        // The heart and the star are drawn around their origin; the rest have sunk by now.
        if (!Shapes.isFlat(shape)) {
            for (int i = 0; i < tips; i++) middle += at[3 * i + 1] / tips;
        }
        for (int i = 0; i < tips; i++) {
            at[3 * i + 1] -= middle;
            farthest = Math.max(farthest, Math.sqrt(at[3 * i] * at[3 * i] + at[3 * i + 1] * at[3 * i + 1] + at[3 * i + 2] * at[3 * i + 2]));
        }
        float gravity = switch (shape) {
            case Shapes.WATERFALL -> 0.46f;
            case Shapes.BROCADE -> 0.28f;
            default -> GRAVITY;
        };
        double scale = radius / REACH / farthest;
        for (int i = 0; i < tips; i++) {
            int[] beside = beside(at, i);
            for (int k = 0; k < copies; k++) {
                // Spread the copies towards the points beside this one, so the figure is drawn in lines.
                int j = beside[k % 2];
                double part = (k + random.nextDouble()) / (2 * copies);
                double v = scale * (1 + 0.02 * random.nextGaussian());
                add(i, tips, v * (at[3 * i] + part * (at[3 * j] - at[3 * i])) + jitter(0.012),
                    v * (at[3 * i + 1] + part * (at[3 * j + 1] - at[3 * i + 1])) + jitter(0.012),
                    v * (at[3 * i + 2] + part * (at[3 * j + 2] - at[3 * i + 2])) + jitter(0.012),
                    gravity, 48 + random.nextInt(12), false, 0);
            }
        }
    }

    /** The two points nearest to one of them; the nearest twice at the end of a line. */
    private int[] beside(double[] at, int i) {
        int first = i, second = i;
        double near = Double.MAX_VALUE, next = Double.MAX_VALUE;
        for (int j = 0; j < at.length / 3; j++) {
            double x = at[3 * j] - at[3 * i], y = at[3 * j + 1] - at[3 * i + 1], z = at[3 * j + 2] - at[3 * i + 2];
            double d = x * x + y * y + z * z;
            if (shape == Shapes.ECHO && (i < Echo.TIPS / 2) != (j < Echo.TIPS / 2)) continue;
            if (shape == Shapes.WATERFALL && i % 8 != j % 8) continue;
            if (shape == Shapes.BROCADE && i / 4 != j / 4) continue;
            if (j == i || d < 1e-9) continue;
            if (d < near) {
                second = first;
                next = near;
                first = j;
                near = d;
            } else if (d < next) {
                second = j;
                next = d;
            }
        }
        return new int[] {first, next > 4 * near ? first : second};
    }

    private int color(int index, int count, double progress) {
        if (shape == Shapes.DRAWING && (progress == 0 || star.fades().isEmpty())) return pixel;
        return palette == null ? ClientRenderer.color(Shapes.engine(shape), index, progress)
            : palette.color(index, count, progress);
    }

    private boolean has(Modifier modifier) {
        return star != null && star.modifiers().contains(modifier);
    }

    /** Triangular noise in blocks per tick, as vanilla uses for its balls. */
    private double jitter(double size) {
        return (random.nextDouble() - random.nextDouble()) * size;
    }

    private void add(int index, int count, double x, double y, double z, float gravity, int lifetime,
                     boolean trail, int split) {
        add(index, count, x, y, z, gravity, lifetime, trail, split, shape == Shapes.ECHO && index >= Echo.TIPS / 2 ? Echo.ECHO_DELAY : 0, 0);
    }

    private void add(int index, int count, double x, double y, double z, float gravity, int lifetime,
                     boolean trail, int split, int delay, int swim) {
        boolean word = Shapes.isWord(shape);
        // A smaller word inside the word could not be read, so there only the color differs.
        if (star != null && !word && star.distribution() == Distribution.CORE && StarPalette.isCore(index)) {
            x *= CORE_SIZE;
            y *= CORE_SIZE;
            z *= CORE_SIZE;
        }
        boolean flat = Shapes.isFlat(shape);
        if (placed()) {
            double around = Math.atan2(flat ? y : z, x);
            places.add(switch (star.distribution()) {
                case LAYERED -> -y;
                case SPLIT -> flat ? x : x * view[0] + y * view[1] + z * view[2];
                case SPIRAL -> {
                    double turns = around / Math.PI + (flat ? 2.4 * Math.sqrt(x * x + y * y) : y);
                    yield turns - Math.floor(turns);
                }
                default -> around;
            });
        }
        // Shapes light up clockwise from the top, or around.
        order.add(word ? turn : flat ? Math.atan2(-x, -y) : Math.atan2(z, x));
        if (basis != null) {
            double wx = x * basis[0] + y * basis[3] + z * basis[6];
            double wy = x * basis[1] + y * basis[4] + z * basis[7];
            z = x * basis[2] + y * basis[5] + z * basis[8];
            x = wx;
            y = wy;
        }
        sparks.add(new Spark(x, y, z, gravity, lifetime, color(index, count, 0), color(index, count, 1),
            // A trail behind every spark of a word would fill in the letters.
            trail || has(Modifier.TRAIL) && (!word || index % (shape == Shapes.DRAWING ? 16 : 5) == 0), has(Modifier.TWINKLE), split,
            delay, shape == Shapes.VORTEX, swim));
    }
}
