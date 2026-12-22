package dev.skybloom;

/*
 * Based on Skybloom by Natte-code (@Natte-code): https://github.com/Natte-code/Skybloom
 * Licensed under Skybloom License 1.0; see ../LICENSE.
 */

/**
 * A dense, nearly spherical chrysanthemum shell opens with a gently scalloped outer edge.
 *
 * <p>Sixty-four Fibonacci-sphere directions reach a mean radius of 8.4 blocks, with a
 * small deterministic eight-lobed radial variation.
 */
public record Chrysanthemum(double x, double y, double z) {
    public static final int TIPS = 64;
    public static final int TICKS = 42;

    private static final double GOLDEN_ANGLE = StrictMath.PI * (3.0 - StrictMath.sqrt(5.0));
    private static final double FINAL_GROWTH = -StrictMath.expm1(-TICKS / 7.0);

    /** Position of one spark in the chrysanthemum shell, relative to the burst origin. */
    public static Chrysanthemum tip(int index, int tick) {
        checkRange(index, tick);

        double directionY = 1.0 - 2.0 * (index + 0.5) / TIPS;
        double horizontal = StrictMath.sqrt(1.0 - directionY * directionY);
        double angle = index * GOLDEN_ANGLE;
        double directionX = horizontal * StrictMath.cos(angle);
        double directionZ = horizontal * StrictMath.sin(angle);
        double growth = -StrictMath.expm1(-tick / 7.0) / FINAL_GROWTH;
        double scallop = 1.0 + 0.045 * StrictMath.sin(8.0 * angle + 1.5 * directionY);
        double radius = 8.4 * growth * scallop;

        return new Chrysanthemum(
            directionX * radius + 0.0,
            directionY * radius + 0.0,
            directionZ * radius + 0.0);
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
