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
    }),
    SPIRAL(Spiral.TIPS, Spiral.TICKS, (i, t, out) -> {
        Spiral p = Spiral.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    SATURN(Saturn.TIPS, Saturn.TICKS, (i, t, out) -> {
        Saturn p = Saturn.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    DOUBLE_RING(DoubleRing.TIPS, DoubleRing.TICKS, (i, t, out) -> {
        DoubleRing p = DoubleRing.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    HELIX(Helix.TIPS, Helix.TICKS, (i, t, out) -> {
        Helix p = Helix.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    COMET(Comet.TIPS, Comet.TICKS, (i, t, out) -> {
        Comet p = Comet.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    CROSSETTE(Crossette.TIPS, Crossette.TICKS, (i, t, out) -> {
        Crossette p = Crossette.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    STAR(StarShape.TIPS, StarShape.TICKS, (i, t, out) -> {
        StarShape p = StarShape.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    FLOWER(Flower.TIPS, Flower.TICKS, (i, t, out) -> {
        Flower p = Flower.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    RAIN(Rain.TIPS, Rain.TICKS, (i, t, out) -> {
        Rain p = Rain.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    SNOWFLAKE(Snowflake.TIPS, Snowflake.TICKS, (i, t, out) -> {
        Snowflake p = Snowflake.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    DANDELION(Dandelion.TIPS, Dandelion.TICKS, (i, t, out) -> {
        Dandelion p = Dandelion.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    HEART(Heart.TIPS, Heart.TICKS, (i, t, out) -> {
        Heart p = Heart.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    BROCADE(Brocade.TIPS, Brocade.TICKS, (i, t, out) -> {
        Brocade p = Brocade.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    JELLYFISH(Jellyfish.TIPS, Jellyfish.TICKS, (i, t, out) -> {
        Jellyfish p = Jellyfish.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    WATERFALL(Waterfall.TIPS, Waterfall.TICKS, (i, t, out) -> {
        Waterfall p = Waterfall.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    CHRYSANTHEMUM(Chrysanthemum.TIPS, Chrysanthemum.TICKS, (i, t, out) -> {
        Chrysanthemum p = Chrysanthemum.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    ECHO(Echo.TIPS, Echo.TICKS, (i, t, out) -> {
        Echo p = Echo.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    BUTTERFLY(Butterfly.TIPS, Butterfly.TICKS, (i, t, out) -> {
        Butterfly p = Butterfly.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    CROWN(Crown.TIPS, Crown.TICKS, (i, t, out) -> {
        Crown p = Crown.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    VORTEX(Vortex.TIPS, Vortex.TICKS, (i, t, out) -> {
        Vortex p = Vortex.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    CUBE(Figures.CUBE.size(), Figures.TICKS, (i, t, out) -> figure(Figures.CUBE, i, t, out)),
    SPRUCE(Figures.SPRUCE.size(), Figures.TICKS, (i, t, out) -> figure(Figures.SPRUCE, i, t, out)),
    MOON(Figures.MOON.size(), Figures.TICKS, (i, t, out) -> figure(Figures.MOON, i, t, out)),
    LIGHTNING(Figures.LIGHTNING.size(), Figures.TICKS, (i, t, out) -> figure(Figures.LIGHTNING, i, t, out)),
    DRAGON(Figures.DRAGON.size(), Figures.TICKS, (i, t, out) -> figure(Figures.DRAGON, i, t, out)),
    CLUSTER(Cluster.TIPS, Cluster.TICKS, (i, t, out) -> {
        Cluster p = Cluster.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    VOLCANO(Volcano.TIPS, Volcano.TICKS, (i, t, out) -> {
        Volcano p = Volcano.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    }),
    BEES(Bees.TIPS, Bees.TICKS, (i, t, out) -> {
        Bees p = Bees.tip(i, t);
        out.accept(i, p.x(), p.y(), p.z());
    });

    private static void figure(java.util.List<Figures.Point> figure, int index, int tick, Sink out) {
        Figures.Point p = Figures.at(figure, index, tick);
        out.accept(index, p.x(), p.y(), p.z());
    }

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
