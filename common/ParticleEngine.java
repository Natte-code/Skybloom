package dev.skybloom;

import java.util.Objects;

/** Immutable local-space trajectories shared by the pack generator and render consumers. */
public enum ParticleEngine {
    WILLOW(Willow.BRANCHES, Willow.TICKS, (i, t, out) -> {
        Willow p = Willow.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    PALM(Palm.TIPS, Palm.TICKS, (i, t, out) -> {
        Palm p = Palm.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    PEONY(Peony.TIPS, Peony.TICKS, (i, t, out) -> {
        Peony p = Peony.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    RING(Ring.TIPS, Ring.TICKS, (i, t, out) -> {
        Ring p = Ring.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    });

    @FunctionalInterface
    private interface Source {
        void sample(int index, int tick, Sink out);
    }

    @FunctionalInterface
    public interface Sink {
        void accept(int index, double x, double y, double z);
    }

    private final int tips;
    private final int ticks;
    private final double[] positions;

    ParticleEngine(int tips, int ticks, Source source) {
        this.tips = tips;
        this.ticks = ticks;
        positions = new double[(ticks + 1) * tips * 3];
        for (int t = 0; t <= ticks; t++) {
            int offset = t * tips * 3;
            Sink write = (i, x, y, z) -> {
                int k = offset + i * 3;
                positions[k] = x;
                positions[k + 1] = y;
                positions[k + 2] = z;
            };
            for (int i = 0; i < tips; i++) source.sample(i, t, write);
        }
    }

    public int tips() { return tips; }
    public int ticks() { return ticks; }

    /** Caller owns time and origin. A stable subset avoids flicker under a fixed budget. */
    public int emit(double age, int budget, Sink out) {
        Objects.requireNonNull(out);
        if (!Double.isFinite(age) || budget < 0) throw new IllegalArgumentException();
        if (age < 0 || age > ticks || budget == 0) return 0;
        int tick = (int) age;
        double fraction = age - tick;
        int count = Math.min(budget, tips);
        for (int n = 0; n < count; n++) {
            int index = n * tips / count;
            int k = (tick * tips + index) * 3;
            out.accept(index, axis(k, fraction), axis(k + 1, fraction), axis(k + 2, fraction));
        }
        return count;
    }

    private double axis(int k, double fraction) {
        double a = positions[k];
        if (fraction == 0) return a;
        return a + fraction * (positions[k + tips * 3] - a);
    }
}
