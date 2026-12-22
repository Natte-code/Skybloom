package dev.skybloom;

/*
 * Based on Skybloom by Natte-code (@Natte-code): https://github.com/Natte-code/Skybloom
 * Licensed under Skybloom License 1.0; see ../LICENSE.
 */

/**
 * Three rotating arms sweep a tapered, vertically stretched vortex.
 *
 * <p>Each arm has 16 samples; radius increases with arm fraction, height falls from
 * positive to negative, and the shared phase turns by 0.07 radians per tick.
 */
public record Vortex(double x, double y, double z) {
    public static final int TIPS = 48;
    public static final int TICKS = 44;

    private static final int ARMS = 3;
    private static final int TIPS_PER_ARM = TIPS / ARMS;
    private static final double FINAL_GROWTH = -StrictMath.expm1(-TICKS / 8.0);

    /** Position of one rotating vortex spark, relative to the burst origin. */
    public static Vortex tip(int index, int tick) {
        checkRange(index, tick);

        int arm = index / TIPS_PER_ARM;
        int step = index % TIPS_PER_ARM;
        double fraction = (step + 1.0) / TIPS_PER_ARM;
        double growth = -StrictMath.expm1(-tick / 8.0) / FINAL_GROWTH;
        double radius = 7.3 * growth * fraction;
        double angle = arm * 2.0 * StrictMath.PI / ARMS + 5.7 * fraction + 0.07 * tick;
        double x = radius * StrictMath.cos(angle);
        double y = 4.0 * growth * (1.0 - 2.0 * fraction);
        double z = radius * StrictMath.sin(angle);
        return new Vortex(x + 0.0, y + 0.0, z + 0.0);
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
