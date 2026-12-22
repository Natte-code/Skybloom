package dev.skybloom;

/*
 * Based on Skybloom by Natte-code (@Natte-code): https://github.com/Natte-code/Skybloom
 * Licensed under Skybloom License 1.0; see ../LICENSE.
 */

/**
 * A broad vertical sheet spreads first, then its parallel streams descend like a waterfall.
 *
 * <p>Eight columns and six staggered stream heights span 10.5 blocks; the curtain falls
 * at most 5.5 blocks after its 14-tick spread.
 */
public record Waterfall(double x, double y, double z) {
    public static final int TIPS = 48;
    public static final int TICKS = 44;

    private static final int COLUMNS = 8;
    private static final int ROWS = TIPS / COLUMNS;
    private static final int SPREAD_TICKS = 14;

    /** Position of one spark in the falling curtain, relative to the burst origin. */
    public static Waterfall tip(int index, int tick) {
        checkRange(index, tick);

        int column = index % COLUMNS;
        int row = index / COLUMNS;
        double spread = StrictMath.min(1.0, tick / (double) SPREAD_TICKS);
        double fall = tick <= SPREAD_TICKS
            ? 0.0
            : (tick - SPREAD_TICKS) / (TICKS - (double) SPREAD_TICKS);
        double streamDepth = (row + 1.0) / ROWS;
        double x = (column - (COLUMNS - 1) / 2.0) * 1.5 * spread;
        double y = 3.0 * spread - 8.5 * fall * (0.25 + 0.75 * streamDepth);
        double z = 0.45 * spread * StrictMath.sin(column * 0.8 + row * 0.55);
        return new Waterfall(x + 0.0, y + 0.0, z + 0.0);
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
