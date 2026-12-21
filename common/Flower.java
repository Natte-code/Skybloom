package dev.skybloom;

/**
 * An eight-petal flower outline opens from the origin as a radial rose curve.
 *
 * <p>At angle {@code a = 2 pi index / TIPS}, its radius is
 * {@code 7.6 * (0.55 + 0.45 cos(8 a))} times
 * {@code (1 - exp(-0.12 * tick)) / (1 - exp(-0.12 * TICKS))}.
 */
public record Flower(double x, double y, double z) {
    public static final int TIPS = 48;
    public static final int TICKS = 36;

    private static final double PETALS = 8.0;
    private static final double GROWTH_RATE = 0.12;
    private static final double FINAL_REACH = -StrictMath.expm1(-GROWTH_RATE * TICKS);

    /**
     * Position of one petal-outline tip relative to the burst origin.
     *
     * @throws IllegalArgumentException if the index or tick is outside its valid range
     */
    public static Flower tip(int index, int tick) {
        checkRange(index, tick);

        double angle = 2.0 * StrictMath.PI * index / TIPS;
        double radius = 7.6 * (0.55 + 0.45 * StrictMath.cos(PETALS * angle));
        double growth = -StrictMath.expm1(-GROWTH_RATE * tick) / FINAL_REACH;

        return new Flower(radius * StrictMath.cos(angle) * growth + 0.0,
            radius * StrictMath.sin(angle) * growth + 0.0,
            0.0);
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
