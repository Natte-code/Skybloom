package dev.skybloom;

/**
 * A mirror-symmetric heart outline grows from its top cleft to its pointed bottom.
 *
 * <p>For {@code a = 2 pi index / TIPS}, the outline is
 * {@code (0.42 * 16 sin^3(a), 0.42 * (13 cos(a) - 5 cos(2a) - 2 cos(3a) - cos(4a)))}
 * times {@code (1 - exp(-0.12 * tick)) / (1 - exp(-0.12 * TICKS))}.
 */
public record Heart(double x, double y, double z) {
    public static final int TIPS = 48;
    public static final int TICKS = 40;

    private static final double SCALE = 0.42;
    private static final double GROWTH_RATE = 0.12;
    private static final double FINAL_REACH = -StrictMath.expm1(-GROWTH_RATE * TICKS);

    /**
     * Position of one heart-outline tip relative to the burst origin.
     *
     * @throws IllegalArgumentException if the index or tick is outside its valid range
     */
    public static Heart tip(int index, int tick) {
        checkRange(index, tick);

        double angle = 2.0 * StrictMath.PI * index / TIPS;
        double sin = StrictMath.sin(angle);
        double x = 16.0 * sin * sin * sin;
        double y = 13.0 * StrictMath.cos(angle)
            - 5.0 * StrictMath.cos(2.0 * angle)
            - 2.0 * StrictMath.cos(3.0 * angle)
            - StrictMath.cos(4.0 * angle);
        double growth = -StrictMath.expm1(-GROWTH_RATE * tick) / FINAL_REACH;

        return new Heart(SCALE * x * growth + 0.0, SCALE * y * growth + 0.0, 0.0);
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
