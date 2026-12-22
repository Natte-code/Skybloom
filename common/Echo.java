package dev.skybloom;

/*
 * Based on Skybloom by Natte-code (@Natte-code): https://github.com/Natte-code/Skybloom
 * Licensed under Skybloom License 1.0; see ../LICENSE.
 */

/**
 * A first spherical bloom is followed by a smaller, offset afterimage.
 *
 * <p>The first 24 directions expand to radius 7.6 immediately; the second shell begins
 * eight ticks later, reaches radius 5.3, and settles 2.4 blocks to the side.
 */
public record Echo(double x, double y, double z) {
    public static final int TIPS = 48;
    public static final int TICKS = 44;

    private static final int SHELL_TIPS = TIPS / 2;
    static final int ECHO_DELAY = 8;
    private static final double GOLDEN_ANGLE = StrictMath.PI * (3.0 - StrictMath.sqrt(5.0));
    private static final double FINAL_GROWTH = -StrictMath.expm1(-TICKS / 7.5);

    /** Position of one spark in either echo shell, relative to the burst origin. */
    public static Echo tip(int index, int tick) {
        checkRange(index, tick);

        int localIndex = index % SHELL_TIPS;
        double directionY = 1.0 - 2.0 * (localIndex + 0.5) / SHELL_TIPS;
        double horizontal = StrictMath.sqrt(1.0 - directionY * directionY);
        double angle = localIndex * GOLDEN_ANGLE;
        double directionX = horizontal * StrictMath.cos(angle);
        double directionZ = horizontal * StrictMath.sin(angle);
        double radius;
        double centerX;
        double centerY;

        if (index < SHELL_TIPS) {
            double growth = -StrictMath.expm1(-tick / 7.5) / FINAL_GROWTH;
            radius = 7.6 * growth;
            centerX = 0.0;
            centerY = 0.0;
        } else {
            double echoProgress = tick <= ECHO_DELAY
                ? 0.0
                : (tick - ECHO_DELAY) / (TICKS - (double) ECHO_DELAY);
            double echoGrowth = echoProgress * echoProgress * (3.0 - 2.0 * echoProgress);
            radius = 5.3 * echoGrowth;
            centerX = 2.4 * echoGrowth;
            centerY = 0.75 * echoGrowth;
        }

        return new Echo(
            directionX * radius + centerX + 0.0,
            directionY * radius + centerY + 0.0,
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
