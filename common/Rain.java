package dev.skybloom;

/**
 * A disk of sparks expands outward, then each spark falls on a fixed vertical rain line.
 *
 * <p>Tip {@code i} is distributed over a golden-angle disk of radius {@code 5.6};
 * its horizontal scale reaches one at tick 10 and stays fixed, while height rises to
 * {@code 2.4} and then falls by {@code 0.3} blocks per tick.
 */
public record Rain(double x, double y, double z) {
    public static final int TIPS = 40;
    public static final int TICKS = 44;

    private static final int SPREAD_TICKS = 10;
    private static final double SPREAD_RADIUS = 5.6;
    private static final double RISE = 2.4;
    private static final double FALL_PER_TICK = 0.3;
    private static final double GOLDEN_ANGLE = StrictMath.PI * (3.0 - StrictMath.sqrt(5.0));

    /**
     * Position of one spark relative to the burst origin.
     *
     * @throws IllegalArgumentException if the index or tick is outside its valid range
     */
    public static Rain tip(int index, int tick) {
        checkRange(index, tick);

        double angle = index * GOLDEN_ANGLE;
        double diskRadius = SPREAD_RADIUS * StrictMath.sqrt((index + 0.5) / TIPS);
        double horizontalScale = StrictMath.min(1.0, tick / (double) SPREAD_TICKS);
        double height = tick <= SPREAD_TICKS
            ? RISE * tick / SPREAD_TICKS
            : RISE - FALL_PER_TICK * (tick - SPREAD_TICKS);

        return new Rain(diskRadius * StrictMath.cos(angle) * horizontalScale + 0.0,
            height + 0.0,
            diskRadius * StrictMath.sin(angle) * horizontalScale + 0.0);
    }

    private static void checkRange(int index, int tick) {
        if (index < 0 || index >= TIPS) {
            throw new IllegalArgumentException("index must be in 0.." + (TIPS - 1) + " but was " + index);
        }
        if (tick < 0 || tick > TICKS) {
            throw new IllegalArgumentException("tick must be in 0.." + TICKS + " but was " + tick);
        }
    }
}
