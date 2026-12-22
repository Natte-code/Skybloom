package dev.skybloom;

/** Eight shells fly apart and each opens into a small ball of its own. */
public record Cluster(double x, double y, double z) {
    public static final int BALLS = 8;
    public static final int TIPS = 64;
    public static final int TICKS = 44;
    private static final double GOLDEN = StrictMath.PI * (3 - StrictMath.sqrt(5));

    public static Cluster tip(int index, int tick) {
        if (index < 0 || index >= TIPS || tick < 0 || tick > TICKS) throw new IllegalArgumentException("no spark " + index + " at " + tick);
        double out = -8 * StrictMath.expm1(-Math.min(tick, Sparks.SPLIT_AGE) / 8.0), open = -3 * StrictMath.expm1(-Math.max(0, tick - Sparks.SPLIT_AGE) / 8.0);
        Cluster ball = direction(index % BALLS, BALLS), spark = direction(index / BALLS, TIPS / BALLS);
        return new Cluster(out * ball.x + open * spark.x + 0.0, out * ball.y + open * spark.y + 0.0, out * ball.z + open * spark.z + 0.0);
    }

    /** One of {@code count} even directions. */
    static Cluster direction(int index, int count) {
        double y = 1 - 2 * (index + 0.5) / count, flat = StrictMath.sqrt(1 - y * y);
        return new Cluster(flat * StrictMath.cos(index * GOLDEN), y, flat * StrictMath.sin(index * GOLDEN));
    }
}
