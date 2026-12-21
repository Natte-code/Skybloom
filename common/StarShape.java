package dev.skybloom;

/**
 * A five-pointed star outline grows from the origin to its ten alternating vertices.
 *
 * <p>Each edge is sampled uniformly between outer radius {@code 8} and inner radius
 * {@code 3.4}; its position is multiplied by
 * {@code (1 - exp(-0.12 * tick)) / (1 - exp(-0.12 * TICKS))}.
 */
public record StarShape(double x, double y, double z) {
    public static final int TIPS = 40;
    public static final int TICKS = 40;

    private static final int VERTICES = 10;
    private static final int SAMPLES_PER_EDGE = TIPS / VERTICES;
    private static final double GROWTH_RATE = 0.12;
    private static final double FINAL_REACH = -StrictMath.expm1(-GROWTH_RATE * TICKS);

    /**
     * Position of one star-outline tip relative to the burst origin.
     *
     * @throws IllegalArgumentException if the index or tick is outside its valid range
     */
    public static StarShape tip(int index, int tick) {
        checkRange(index, tick);

        int vertex = index / SAMPLES_PER_EDGE;
        double fraction = (index % SAMPLES_PER_EDGE) / (double) SAMPLES_PER_EDGE;
        double angle0 = StrictMath.PI / 2.0 + vertex * StrictMath.PI / 5.0;
        double angle1 = StrictMath.PI / 2.0 + ((vertex + 1) % VERTICES) * StrictMath.PI / 5.0;
        double radius0 = (vertex & 1) == 0 ? 8.0 : 3.4;
        double radius1 = (vertex & 1) == 0 ? 3.4 : 8.0;
        double x0 = radius0 * StrictMath.cos(angle0);
        double y0 = radius0 * StrictMath.sin(angle0);
        double x1 = radius1 * StrictMath.cos(angle1);
        double y1 = radius1 * StrictMath.sin(angle1);
        double growth = -StrictMath.expm1(-GROWTH_RATE * tick) / FINAL_REACH;

        return new StarShape((x0 + (x1 - x0) * fraction) * growth + 0.0,
            (y0 + (y1 - y0) * fraction) * growth + 0.0,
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
