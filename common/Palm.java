package dev.skybloom;

/**
 * Palm burst: twelve fronds that leave the burst point in an upward arc, slow under drag
 * and then droop under gravity.
 *
 * <p>Each frond follows the closed-form solution of a particle with linear drag
 * {@code k} and constant gravity {@code g}, launched with horizontal speed {@code u} and
 * vertical speed {@code v}, where {@code R = 1 - exp(-k t)}:
 * <pre>
 *   horizontal(t) = (u / k) * R
 *   y(t)          = (v / k) * R + (g / k^2) * R - (g / k) * t
 * </pre>
 * The result is deterministic: it depends only on {@code (index, tick)} and uses
 * {@link StrictMath}, so every platform produces identical bits.
 */
public record Palm(double x, double y, double z) {
    /** Number of fronds. */
    public static final int TIPS = 12;
    /** Last valid tick; valid ticks are {@code 0..TICKS} inclusive. */
    public static final int TICKS = 44;

    private static final double DRAG = 0.08;
    private static final double GRAVITY = 0.02;
    private static final double LAUNCH_HORIZONTAL = 0.64;
    private static final double LAUNCH_VERTICAL = 0.6;
    /** Odd fronds are this much shorter, giving the crown a layered look. */
    private static final double ODD_FROND_SHRINK = 0.12;

    /**
     * Position of a frond tip relative to the burst origin.
     *
     * @param index frond, {@code 0..TIPS-1}
     * @param tick  age in ticks, {@code 0..TICKS}
     * @throws IllegalArgumentException if either argument is out of range
     */
    public static Palm tip(int index, int tick) {
        if (index < 0 || index >= TIPS) {
            throw new IllegalArgumentException("index must be in 0.." + (TIPS - 1) + " but was " + index);
        }
        if (tick < 0 || tick > TICKS) {
            throw new IllegalArgumentException("tick must be in 0.." + TICKS + " but was " + tick);
        }
        double angle = 2.0 * StrictMath.PI * index / TIPS;
        double reach = -StrictMath.expm1(-DRAG * tick);
        double scale = 1.0 - ODD_FROND_SHRINK * (index & 1);
        double horizontal = LAUNCH_HORIZONTAL * scale / DRAG * reach;
        double height = LAUNCH_VERTICAL * scale / DRAG * reach
            + GRAVITY / (DRAG * DRAG) * reach
            - GRAVITY / DRAG * tick;
        // "+ 0.0" turns a negative zero into +0.0 so the origin is exactly (0, 0, 0).
        return new Palm(horizontal * StrictMath.cos(angle) + 0.0, height + 0.0,
            horizontal * StrictMath.sin(angle) + 0.0);
    }
}
