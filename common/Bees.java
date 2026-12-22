package dev.skybloom;

/** A swarm: every bee flies its own crooked way, and the sparks of its tail follow it exactly. */
public record Bees(double x, double y, double z) {
    public static final int TIPS = 40;
    public static final int TICKS = 60;
    /** Sparks in one bee, a tick after one another. */
    static final int LENGTH = 7;

    public static Bees tip(int index, int tick) {
        if (index < 0 || index >= TIPS || tick < 0 || tick > TICKS) throw new IllegalArgumentException("no bee " + index + " at " + tick);
        Cluster way = Cluster.direction(index, TIPS);
        double[] v = {0.42 * way.x(), 0.42 * way.y(), 0.42 * way.z()};
        double x = 0, y = 0, z = 0;
        for (int age = 0; age < tick; age++) {
            v = Sparks.Spark.steer(1 + 1000 * index + age, v[0], v[1], v[2]);
            x += v[0];
            y += v[1];
            z += v[2];
            for (int axis = 0; axis < 3; axis++) v[axis] *= Sparks.DRAG;
        }
        return new Bees(x, y, z);
    }
}
