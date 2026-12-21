package dev.skybloom;

/** One instance per client world. A sink submits transient pixels, never persistent particles. */
public final class ClientRenderer {
    public interface Sink {
        void draw(double x, double y, double z, int rgb, double opacity);

    }

    /**
     * Takes the corners of the triangles that make up soft round lights: a point in the world plus
     * an offset in blocks along the camera's right and up. Draw them additively and without
     * writing depth, or the transparent rims cut holes in the clouds behind them.
     */
    public interface GlowSink {
        void vertex(double x, double y, double z, double right, double up, int rgb, double opacity);
    }

    private static final int GLOW_VALUES = 6;
    private static final int GLOW_SIDES = 16;
    private static final double[] GLOW_COS = new double[GLOW_SIDES + 1];
    private static final double[] GLOW_SIN = new double[GLOW_SIDES + 1];

    static {
        for (int i = 0; i <= GLOW_SIDES; i++) {
            GLOW_COS[i] = Math.cos(2 * Math.PI * i / GLOW_SIDES);
            GLOW_SIN[i] = Math.sin(2 * Math.PI * i / GLOW_SIDES);
        }
    }

    /** Lights of the last rendered frame: x, y, z, color, opacity, radius. */
    private double[] glows = new double[64 * GLOW_VALUES];
    private int glowCount;

    private final BurstQueue queue;
    private final ParticleEngine[] engines;
    private final long[] starts;
    /** Per-burst palette, parallel to {@link #engines}; null means the shape's legacy colors. */
    private final StarPalette[] palettes;
    /** Per-burst {@link Facing#basis}, parallel to {@link #engines}; null means not turned. */
    private final double[][] bases;
    private final RenderCallbacks callbacks = new RenderCallbacks();
    private int burstCount;
    private boolean rendering;
    private static final int[] PALM = {0xfff5ac, 0xff9733, 0xef4125};
    private static final int[] DEFAULT = {0xfff1b8, 0xffc84a, 0xff6f91};
    private static final int[] BLOSSOM = {0xff5588, 0xd354ef, 0x846aff};
    /** Trail layers of a legacy burst. */
    private static final int LEGACY_TRAIL_LAYERS = 9;
    /** Ticks between two trail layers of a legacy burst. */
    private static final double LEGACY_TRAIL_GAP = 0.45;
    /** Stars burst this much larger than the shapes' own size, which was made for the data pack. */
    public static final double STAR_SCALE = 1.5;
    /** Ticks the flash at the heart of a new star lasts. */
    private static final double FLASH_TICKS = 5;

    public ClientRenderer(int capacity) {
        queue = new BurstQueue(capacity);
        engines = new ParticleEngine[capacity];
        starts = new long[capacity];
        palettes = new StarPalette[capacity];
        bases = new double[capacity][];
    }

    public void clear() {
        queue.clear();
        glowCount = 0;
        for (int i = 0; i < burstCount; i++) {
            engines[i] = null;
            palettes[i] = null;
            bases[i] = null;
        }
        burstCount = 0;
    }

    public boolean launch(ParticleEngine shape, double x, double y, double z, long tick) {
        return add(shape, null, null, x, y, z, tick);
    }

    /** Launches a burst whose colors, twinkle and trail length come from {@code palette}. */
    public boolean launch(ParticleEngine shape, StarPalette palette, double x, double y, double z, long tick) {
        if (palette == null) throw new IllegalArgumentException("palette must not be null");
        return add(shape, palette, null, x, y, z, tick);
    }

    /**
     * Launches a received event for a viewer: its star's colors if it has one, and flat shapes
     * turned towards the viewer's eye. False if the event is badly timed or the queue is full.
     */
    public boolean launch(LaunchEvent event, long now, double eyeX, double eyeY, double eyeZ, double viewerYaw) {
        if (!event.isSchedulable(now)) return false;
        double[] basis = Shapes.isFlat(event.effect())
            ? Facing.basis(event.x(), event.y(), event.z(), eyeX, eyeY, eyeZ, viewerYaw) : null;
        return add(event.shape(), event.star() == null ? null : StarPalette.of(event.star()), basis,
            event.x(), event.y(), event.z(), event.startTick());
    }

    /**
     * Half the width of one drawn point. It grows with distance once a point would shrink below
     * a few pixels, so shapes high in the sky stay readable.
     */
    public static float halfSize(double distance, double opacity) {
        return (float) (Math.max(0.09, 0.0022 * distance) * (0.6 + 0.4 * opacity));
    }

    private boolean add(ParticleEngine shape, StarPalette palette, double[] basis, double x, double y, double z, long tick) {
        if (!queue.add(shape.name(), x, y, z, tick, shape.ticks() + 1)) {
            return false;
        }
        engines[burstCount] = shape;
        starts[burstCount] = tick;
        palettes[burstCount] = palette;
        bases[burstCount] = basis;
        burstCount++;
        return true;
    }

    private static int trailLayers(StarPalette palette) {
        if (palette == null) return LEGACY_TRAIL_LAYERS;
        return Math.min(StarPalette.MAX_TRAIL_LAYERS, palette.trailLayers(LEGACY_TRAIL_LAYERS));
    }

    /**
     * Star trails stretch as the burst slows down; with an even gap they would shrink to nothing
     * just when the shape is fully open.
     */
    private static double trailGap(StarPalette palette, double lived) {
        if (palette == null) return LEGACY_TRAIL_GAP;
        double gap = LEGACY_TRAIL_GAP * (1 + 2 * lived);
        return palette.modifiers().contains(Modifier.TRAIL) ? 1.8 * gap : gap;
    }

    private static int color(ParticleEngine shape, int i, double progress) {
        return switch (shape) {
            case PALM -> Colors.gradient(PALM, progress);
            case WILLOW -> willowColor(progress);
            case RING -> (i & 1) == 0 ? 0x287eff : 0xffcc18;
            case PEONY -> Colors.blend(Colors.alternating(BLOSSOM, i), 0xffc7e4, progress * progress);
            // Shapes without colors of their own: warm gold that cools to rose as it fades.
            default -> Colors.gradient(DEFAULT, progress);
        };
    }

    private static int willowColor(double progress) {
        double life = 1.0 - progress;
        int green = (int) Math.round(Math.round((0.28 + 0.63 * life) * 1000.0) / 1000.0 * 255.0);
        int blue = (int) Math.round(Math.round((0.04 + 0.36 * life) * 1000.0) / 1000.0 * 255.0);
        return 0xff0000 | (green << 8) | blue;
    }

    private void prune(long tick) {
        int kept = 0;
        for (int i = 0; i < burstCount; i++) {
            ParticleEngine engine = engines[i];
            if (tick >= starts[i] && tick - starts[i] >= engine.ticks() + 1L) {
                continue;
            }
            if (kept != i) {
                engines[kept] = engine;
                starts[kept] = starts[i];
                palettes[kept] = palettes[i];
                bases[kept] = bases[i];
            }
            kept++;
        }
        for (int i = kept; i < burstCount; i++) {
            engines[i] = null;
            palettes[i] = null;
            bases[i] = null;
        }
        burstCount = kept;
    }

    /**
     * Draws the lights of the frame {@link #render} just drew: one per spark and a flash at the
     * start of each burst. Only bursts with a star have them. Returns the number of lights.
     */
    public int renderGlows(GlowSink sink) {
        for (int g = 0; g < glowCount; g++) {
            int at = g * GLOW_VALUES;
            double x = glows[at], y = glows[at + 1], z = glows[at + 2], opacity = glows[at + 4], radius = glows[at + 5];
            int rgb = (int) glows[at + 3];
            // Large lights get every side and a brighter core; a spark is only a few pixels wide.
            boolean large = radius > 2;
            int step = large ? 1 : 2;
            for (int i = 0; i < GLOW_SIDES; i += step) {
                wedge(sink, x, y, z, i, i + step, rgb, large ? 0.45 * opacity : opacity, radius);
                if (large) wedge(sink, x, y, z, i, i + step, rgb, 0.55 * opacity, 0.45 * radius);
            }
        }
        return glowCount;
    }

    private static void wedge(GlowSink sink, double x, double y, double z, int from, int to, int rgb,
                              double opacity, double radius) {
        sink.vertex(x, y, z, 0, 0, rgb, opacity);
        sink.vertex(x, y, z, radius * GLOW_COS[from], radius * GLOW_SIN[from], rgb, 0);
        sink.vertex(x, y, z, radius * GLOW_COS[to], radius * GLOW_SIN[to], rgb, 0);
    }

    private void glow(double x, double y, double z, int rgb, double opacity, double radius) {
        int at = glowCount++ * GLOW_VALUES;
        if (at == glows.length) glows = java.util.Arrays.copyOf(glows, 2 * glows.length);
        glows[at] = x;
        glows[at + 1] = y;
        glows[at + 2] = z;
        glows[at + 3] = rgb;
        glows[at + 4] = opacity;
        glows[at + 5] = radius;
    }

    /** Draw heads before trails so a small budget preserves the silhouettes. */
    public int render(long tick, double partial, double cx, double cy, double cz, int limit, Sink sink) {
        if (limit < 0) throw new IllegalArgumentException();
        if (tick < 0) throw new IllegalArgumentException();
        if (rendering) throw new IllegalStateException("renderer is already rendering");
        partial = Double.isNaN(partial) ? 0.0 : Math.max(0.0, Math.min(Math.nextDown(1.0), partial));

        rendering = true;
        glowCount = 0;
        try {
            prune(tick);
            callbacks.sink = sink;
            callbacks.tick = tick;
            callbacks.cx = cx;
            callbacks.cy = cy;
            callbacks.cz = cz;
            callbacks.remaining = limit;
            int layers = LEGACY_TRAIL_LAYERS;
            for (int i = 0; i < burstCount; i++) {
                layers = Math.max(layers, trailLayers(palettes[i]));
            }
            for (int layer = 0; layer < layers && (layer == 0 || callbacks.remaining > 0); layer++) {
                callbacks.trail = layer;
                callbacks.countOnly = true;
                callbacks.eligibleBursts = 0;
                callbacks.burstIndex = 0;
                queue.visit(tick, partial, callbacks);

                if (callbacks.eligibleBursts == 0 || callbacks.remaining == 0) {
                    continue;
                }

                callbacks.countOnly = false;
                callbacks.burstIndex = 0;
                queue.visit(tick, partial, callbacks);
            }
            return limit - callbacks.remaining;
        } finally {
            callbacks.sink = null;
            rendering = false;
        }
    }

    private final class RenderCallbacks implements BurstQueue.Visitor, ParticleEngine.Sink {
        private Sink sink;
        private long tick;
        private double cx;
        private double cy;
        private double cz;
        private double originX;
        private double originY;
        private double originZ;
        private double opacity;
        private double progress;
        private int trail;
        private double glowRadius;
        private int remaining;
        private int eligibleBursts;
        private int burstIndex;
        private int rgb;
        private ParticleEngine shape;
        private StarPalette palette;
        private double[] basis;
        private boolean countOnly;

        @Override
        public void accept(String effect, double x, double y, double z, double age) {
            while (burstIndex < burstCount && starts[burstIndex] > tick) {
                burstIndex++;
            }
            // The engine list mirrors the queue; fail loudly if the two ever drift apart.
            if (burstIndex >= burstCount || !engines[burstIndex].name().equals(effect)) {
                throw new IllegalStateException("renderer state does not match the burst queue");
            }
            StarPalette currentPalette = palettes[burstIndex];
            double[] currentBasis = bases[burstIndex];
            ParticleEngine current = engines[burstIndex++];
            double behind = trail * trailGap(currentPalette, Math.min(1, age / current.ticks()));
            if (trail >= trailLayers(currentPalette) || age < behind) {
                return;
            }

            double dx = x - cx;
            double dy = y - cy;
            double dz = z - cz;
            double distanceSquared = dx * dx + dy * dy + dz * dz;
            // A non-finite or absurdly distant camera (NaN, infinity, overflow) draws nothing
            // instead of throwing out of the frame.
            if (!(distanceSquared < Double.POSITIVE_INFINITY)) {
                return;
            }
            int available = ParticleBudget.tips(current.tips(), distanceSquared, remaining);
            if (available == 0) {
                return;
            }
            if (countOnly) {
                eligibleBursts++;
                return;
            }

            int share = remaining / eligibleBursts;
            if (remaining % eligibleBursts != 0) {
                share++;
            }
            int count = Math.min(available, share);
            eligibleBursts--;
            double time = Math.min(current.ticks(), age - behind);
            shape = current;
            palette = currentPalette;
            basis = currentBasis;
            progress = time / current.ticks();
            rgb = currentPalette == null && current == ParticleEngine.WILLOW ? willowColor(progress) : 0;
            originX = x;
            originY = y;
            originZ = z;
            opacity = Math.min(1, (current.ticks() + 1 - age) / 6) * Math.pow(0.76, trail);
            if (currentPalette != null && trail == 0) {
                glowRadius = Math.max(0.4, 0.011 * Math.sqrt(distanceSquared));
                if (age < FLASH_TICKS) {
                    double left = 1 - age / FLASH_TICKS;
                    glow(x, y, z, Colors.blend(currentPalette.color(0, current.tips(), 0), 0xffffff, 0.5),
                        left, 3 + 4 * left);
                }
            }
            remaining -= current.emit(time, count, this);
        }

        @Override
        public void accept(int index, double x, double y, double z) {
            if (basis != null) {
                double wx = x * basis[0] + y * basis[3] + z * basis[6];
                double wy = x * basis[1] + y * basis[4] + z * basis[7];
                z = x * basis[2] + y * basis[5] + z * basis[8];
                x = wx;
                y = wy;
            }
            if (palette != null) {
                double px = originX + x * STAR_SCALE, py = originY + y * STAR_SCALE, pz = originZ + z * STAR_SCALE;
                int color = palette.color(index, shape.tips(), progress);
                double visible = opacity * palette.opacity(index, tick, progress);
                sink.draw(px, py, pz, color, visible);
                if (trail == 0 && visible > 0) glow(px, py, pz, color, 0.45 * visible, glowRadius);
                return;
            }
            int particleColor = shape == ParticleEngine.WILLOW ? rgb : color(shape, index, progress);
            sink.draw(originX + x, originY + y, originZ + z, particleColor, opacity);
        }
    }
}
