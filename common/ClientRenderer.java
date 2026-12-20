package dev.skybloom;

/** One instance per client world. A sink submits transient pixels, never persistent particles. */
public final class ClientRenderer {
    public interface Sink {
        void draw(double x, double y, double z, int rgb, double opacity);
    }
    private final BurstQueue queue;
    private static final int[] PALM = {0xfff5ac,0xff9733,0xef4125};
    private static final int[] BLOSSOM = {0xff5588,0xd354ef,0x846aff};

    public ClientRenderer(int capacity) { queue = new BurstQueue(capacity); }
    public void clear() { queue.clear(); }

    public boolean launch(ParticleEngine shape, double x, double y, double z, long tick) {
        return queue.add(shape.name(), x, y, z, tick, shape.ticks()+1);
    }

    private static int color(ParticleEngine shape, int i, double progress) {
        return switch (shape) {
            case PALM -> Colors.gradient(PALM, progress);
            case WILLOW -> Colors.blend(0xffeda0,0xff6508,progress);
            case RING -> (i & 1) == 0 ? 0x287eff : 0xffcc18;
            case PEONY -> Colors.blend(Colors.alternating(BLOSSOM,i),0xffc7e4,progress*progress);
        };
    }

    /** Draw heads before trails so a small budget preserves the silhouettes. */
    public int render(long tick, double partial, double cx, double cy, double cz, int limit, Sink sink) {
        if (limit < 0) throw new IllegalArgumentException();
        int[] left = {limit};
        for (int layer = 0; layer < 9 && (layer == 0 || left[0] > 0); layer++) {
            int trail = layer;
            queue.visit(tick, partial, (name,x,y,z,age) -> {
                if (left[0] == 0 || age < trail * .45) return;
                ParticleEngine shape = ParticleEngine.valueOf(name);
                double dx = x-cx, dy = y-cy, dz = z-cz;
                int count = ParticleBudget.tips(shape.tips(), dx*dx+dy*dy+dz*dz, left[0]);
                if (count == 0) return;
                double time = Math.min(shape.ticks(), age - trail * .45);
                double opacity = Math.min(1, (shape.ticks()+1-age)/6) * Math.pow(.76,trail);
                left[0] -= shape.emit(time, count, (i,a,b,c) ->
                    sink.draw(x+a,y+b,z+c,color(shape,i,time/shape.ticks()),opacity));
            });
        }
        return limit-left[0];
    }
}
