package dev.skybloom;

/**
 * Peony burst: 64 tips spread evenly over a sphere (a Fibonacci lattice), expanding under
 * drag and sinking under gravity.
 *
 * <p>Tip {@code i} has unit direction {@code d} with {@code d.y = 1 - 2 (i + 0.5) / TIPS}
 * and azimuth {@code i * goldenAngle}. With drag {@code k}, gravity {@code g} and launch
 * speed {@code s}, and {@code R = 1 - exp(-k t)}:
 * <pre>
 *   position(t) = d * (s / k) * R + (0, (g / k^2) * R - (g / k) * t, 0)
 * </pre>
 * so the shell stays spherical while its centre drifts down. Deterministic and
 * platform-independent ({@link StrictMath}).
 */
public record Peony(double x, double y, double z) {
    /** Number of tips. */
    public static final int TIPS = 64;
    /** Last valid tick; valid ticks are {@code 0..TICKS} inclusive. */
    public static final int TICKS = 36;

    private static final double DRAG = 0.1;
    private static final double GRAVITY = 0.01;
    private static final double LAUNCH_SPEED = 0.65;
    private static final double GOLDEN_ANGLE = StrictMath.PI * (3.0 - StrictMath.sqrt(5.0));

    /**
     * Position of a tip relative to the burst origin.
     *
     * @param index tip, {@code 0..TIPS-1}
     * @param tick  age in ticks, {@code 0..TICKS}
     * @throws IllegalArgumentException if either argument is out of range
     */
    public static Peony tip(int index, int tick) {
        if (index < 0 || index >= TIPS) {
            throw new IllegalArgumentException("index must be in 0.." + (TIPS - 1) + " but was " + index);
        }
        if (tick < 0 || tick > TICKS) {
            throw new IllegalArgumentException("tick must be in 0.." + TICKS + " but was " + tick);
        }
        double dy = 1.0 - 2.0 * (index + 0.5) / TIPS;
        double ring = StrictMath.sqrt(1.0 - dy * dy);
        double phi = index * GOLDEN_ANGLE;
        double reach = -StrictMath.expm1(-DRAG * tick);
        double distance = LAUNCH_SPEED / DRAG * reach;
        double sink = GRAVITY / (DRAG * DRAG) * reach - GRAVITY / DRAG * tick;
        // "+ 0.0" turns a negative zero into +0.0 so the origin is exactly (0, 0, 0).
        return new Peony(distance * ring * StrictMath.cos(phi) + 0.0,
            distance * dy + sink + 0.0,
            distance * ring * StrictMath.sin(phi) + 0.0);
    }
}
