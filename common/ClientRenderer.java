package dev.skybloom;

/** One instance per client world. A sink submits transient pixels, never persistent particles. */
public final class ClientRenderer {
    public interface Sink {
        void draw(double x, double y, double z, int rgb, double opacity);
    }

    private final BurstQueue queue;
    private final ParticleEngine[] engines;
    private final long[] starts;
    /** Per-burst palette, parallel to {@link #engines}; null means the shape's legacy colors. */
    private final StarPalette[] palettes;
    private final RenderCallbacks callbacks = new RenderCallbacks();
    private int burstCount;
    private boolean rendering;
    private static final int[] PALM = {0xfff5ac, 0xff9733, 0xef4125};
    private static final int[] DEFAULT = {0xfff1b8, 0xffc84a, 0xff6f91};
    private static final int[] BLOSSOM = {0xff5588, 0xd354ef, 0x846aff};
    /** Trail layers of a legacy burst. */
    private static final int LEGACY_TRAIL_LAYERS = 9;

    public ClientRenderer(int capacity) {
        queue = new BurstQueue(capacity);
        engines = new ParticleEngine[capacity];
        starts = new long[capacity];
        palettes = new StarPalette[capacity];
    }

    public void clear() {
        queue.clear();
        for (int i = 0; i < burstCount; i++) {
            engines[i] = null;
            palettes[i] = null;
        }
        burstCount = 0;
    }

    public boolean launch(ParticleEngine shape, double x, double y, double z, long tick) {
        return add(shape, null, x, y, z, tick);
    }

    /** Launches a burst whose colors, twinkle and trail length come from {@code palette}. */
    public boolean launch(ParticleEngine shape, StarPalette palette, double x, double y, double z, long tick) {
        if (palette == null) throw new IllegalArgumentException("palette must not be null");
        return add(shape, palette, x, y, z, tick);
    }

    private boolean add(ParticleEngine shape, StarPalette palette, double x, double y, double z, long tick) {
        if (!queue.add(shape.name(), x, y, z, tick, shape.ticks() + 1)) {
            return false;
        }
        engines[burstCount] = shape;
        starts[burstCount] = tick;
        palettes[burstCount] = palette;
        burstCount++;
        return true;
    }

    private static int trailLayers(StarPalette palette) {
        if (palette == null) return LEGACY_TRAIL_LAYERS;
        return Math.min(StarPalette.MAX_TRAIL_LAYERS, palette.trailLayers(LEGACY_TRAIL_LAYERS));
    }

    /** The data pack's own colors, for bursts without a star. */
    public static int color(ParticleEngine shape, int i, double progress) {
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
            }
            kept++;
        }
        for (int i = kept; i < burstCount; i++) {
            engines[i] = null;
            palettes[i] = null;
        }
        burstCount = kept;
    }

    /** Draw heads before trails so a small budget preserves the silhouettes. */
    public int render(long tick, double partial, double cx, double cy, double cz, int limit, Sink sink) {
        if (limit < 0) throw new IllegalArgumentException();
        if (tick < 0) throw new IllegalArgumentException();
        if (rendering) throw new IllegalStateException("renderer is already rendering");
        partial = Double.isNaN(partial) ? 0.0 : Math.max(0.0, Math.min(Math.nextDown(1.0), partial));

        rendering = true;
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
        private int remaining;
        private int eligibleBursts;
        private int burstIndex;
        private int rgb;
        private ParticleEngine shape;
        private StarPalette palette;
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
            ParticleEngine current = engines[burstIndex++];
            if (trail >= trailLayers(currentPalette) || age < trail * 0.45) {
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
            double time = Math.min(current.ticks(), age - trail * 0.45);
            shape = current;
            palette = currentPalette;
            progress = time / current.ticks();
            rgb = currentPalette == null && current == ParticleEngine.WILLOW ? willowColor(progress) : 0;
            originX = x;
            originY = y;
            originZ = z;
            opacity = Math.min(1, (current.ticks() + 1 - age) / 6) * Math.pow(0.76, trail);
            remaining -= current.emit(time, count, this);
        }

        @Override
        public void accept(int index, double x, double y, double z) {
            if (palette != null) {
                sink.draw(originX + x, originY + y, originZ + z,
                        palette.color(index, shape.tips(), progress),
                        opacity * palette.opacity(index, tick, progress));
                return;
            }
            int particleColor = shape == ParticleEngine.WILLOW ? rgb : color(shape, index, progress);
            sink.draw(originX + x, originY + y, originZ + z, particleColor, opacity);
        }
    }
}
