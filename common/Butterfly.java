package dev.skybloom;

/*
 * Based on Skybloom by Natte-code (@Natte-code): https://github.com/Natte-code/Skybloom
 * Licensed under Skybloom License 1.0; see ../LICENSE.
 */

/**
 * Paired upper and lower wings spread from a narrow body in a flat, mirrored silhouette.
 *
 * <p>Forty perimeter samples follow a symmetric four-lobed curve; eight more samples form
 * the central body, all growing together in the XY plane.
 */
public record Butterfly(double x, double y, double z) {
    public static final int TIPS = 48;
    public static final int TICKS = 40;

    private static final int OUTLINE_TIPS = 40;
    private static final double FINAL_GROWTH = -StrictMath.expm1(-TICKS / 8.0);

    /** Position of one wing-outline or body spark, relative to the burst origin. */
    public static Butterfly tip(int index, int tick) {
        checkRange(index, tick);

        double growth = -StrictMath.expm1(-tick / 8.0) / FINAL_GROWTH;
        double x;
        double y;
        if (index < OUTLINE_TIPS) {
            double angle = 2.0 * StrictMath.PI * index / OUTLINE_TIPS;
            double lobe = 1 - StrictMath.cos(4.0 * angle);
            x = StrictMath.sin(angle) * (2.8 + 2.8 * lobe) * growth;
            y = StrictMath.cos(angle) * (1.9 + 2.3 * lobe) * growth;
        } else {
            int bodyIndex = index - OUTLINE_TIPS;
            x = 0.0;
            y = (bodyIndex - 3.5) * 0.55 * growth;
        }
        return new Butterfly(x + 0.0, y + 0.0, 0.0);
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
