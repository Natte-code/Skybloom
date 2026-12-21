package dev.skybloom;

/**
 * Six expanding spokes form a snowflake, each with three paired side branches.
 *
 * <p>Every arm has one main tip at radius {@code 8}, three stem samples at radii
 * {@code 2, 4, 6}, and three pairs of length-{@code 1.8} branches angled by
 * {@code pi / 3}; all coordinates scale by
 * {@code (1 - exp(-0.12 * tick)) / (1 - exp(-0.12 * TICKS))}.
 */
public record Snowflake(double x, double y, double z) {
    public static final int TIPS = 60;
    public static final int TICKS = 36;

    private static final int ARMS = 6;
    private static final int TIPS_PER_ARM = TIPS / ARMS;
    private static final double GROWTH_RATE = 0.12;
    private static final double FINAL_REACH = -StrictMath.expm1(-GROWTH_RATE * TICKS);
    private static final double BRANCH_ANGLE = StrictMath.PI / 3.0;
    private static final double BRANCH_LENGTH = 1.8;

    /**
     * Position of one spoke or branch tip relative to the burst origin.
     *
     * @throws IllegalArgumentException if the index or tick is outside its valid range
     */
    public static Snowflake tip(int index, int tick) {
        checkRange(index, tick);

        int arm = index / TIPS_PER_ARM;
        int point = index % TIPS_PER_ARM;
        double armAngle = 2.0 * StrictMath.PI * arm / ARMS;
        double armX = StrictMath.cos(armAngle);
        double armY = StrictMath.sin(armAngle);
        double x;
        double y;

        if (point == 0) {
            x = 8.0 * armX;
            y = 8.0 * armY;
        } else if (point <= 3) {
            double radius = point * 2.0;
            x = radius * armX;
            y = radius * armY;
        } else {
            int branch = (point - 4) / 2;
            int sign = (point & 1) == 0 ? 1 : -1;
            double base = 2.0 + branch * 2.0;
            double branchAngle = armAngle + sign * BRANCH_ANGLE;
            x = base * armX + BRANCH_LENGTH * StrictMath.cos(branchAngle);
            y = base * armY + BRANCH_LENGTH * StrictMath.sin(branchAngle);
        }

        double growth = -StrictMath.expm1(-GROWTH_RATE * tick) / FINAL_REACH;
        return new Snowflake(x * growth + 0.0, y * growth + 0.0, 0.0);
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
