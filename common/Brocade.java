package dev.skybloom;

/*
 * Based on Skybloom by Natte-code (@Natte-code): https://github.com/Natte-code/Skybloom
 * Licensed under Skybloom License 1.0; see ../LICENSE.
 */

/**
 * Four-point strands swell into a brocade sphere, then their tips bow into a short cascade.
 *
 * <p>Four samples share each of 14 Fibonacci-sphere rays; radius grows to 8.4 blocks while
 * a late quadratic sag bends the outer samples downward.
 */
public record Brocade(double x, double y, double z) {
    public static final int TIPS = 56;
    public static final int TICKS = 48;

    private static final int SAMPLES_PER_RAY = 4;
    private static final int RAYS = TIPS / SAMPLES_PER_RAY;
    private static final double GOLDEN_ANGLE = StrictMath.PI * (3.0 - StrictMath.sqrt(5.0));
    private static final double FINAL_GROWTH = -StrictMath.expm1(-TICKS / 8.0);

    /** Position of one spark in the brocade burst, relative to its origin. */
    public static Brocade tip(int index, int tick) {
        checkRange(index, tick);

        int ray = index / SAMPLES_PER_RAY;
        int sample = index % SAMPLES_PER_RAY;
        double directionY = 1.0 - 2.0 * (ray + 0.5) / RAYS;
        double horizontal = StrictMath.sqrt(1.0 - directionY * directionY);
        double angle = ray * GOLDEN_ANGLE;
        double directionX = horizontal * StrictMath.cos(angle);
        double directionZ = horizontal * StrictMath.sin(angle);
        double distanceAlongRay = (sample + 1.0) / SAMPLES_PER_RAY;
        double growth = -StrictMath.expm1(-tick / 8.0) / FINAL_GROWTH;
        double sag = tick <= 14 ? 0.0 : (tick - 14.0) / (TICKS - 14.0);
        double radius = 8.4 * growth * distanceAlongRay;
        double droop = 1.8 * sag * sag * distanceAlongRay * distanceAlongRay;
        double curl = 0.35 * sag * distanceAlongRay
            * StrictMath.sin(angle + 0.7 * sample);

        double x = radius * directionX - curl * StrictMath.sin(angle);
        double y = radius * directionY - droop;
        double z = radius * directionZ + curl * StrictMath.cos(angle);
        return new Brocade(x + 0.0, y + 0.0, z + 0.0);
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
