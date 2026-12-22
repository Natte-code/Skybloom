package dev.skybloom;

/** Where a rocket bursts that has pushed someone gliding with an elytra: never in their face. */
public final class Boost {
    /** Blocks between the glider and the burst; more than any rocket's burst reaches. */
    static final double AWAY = 20;
    /** Below this speed, in blocks per tick, there is no clear "behind". */
    private static final double SLOW = 0.4;

    private Boost() {}

    /**
     * Behind someone who is moving, so the sparks become a trail, and above someone who has stopped.
     *
     * @param x  where the glider is; {@code vx} and so on is how they move, in blocks per tick
     * @return x, y and z of the burst
     */
    public static double[] burst(double x, double y, double z, double vx, double vy, double vz) {
        double speed = Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (!(speed >= SLOW) || !Double.isFinite(speed)) return new double[] {x, y + AWAY, z};
        double back = AWAY / speed;
        return new double[] {x - vx * back, y - vy * back, z - vz * back};
    }
}
