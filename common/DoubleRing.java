package dev.skybloom;

/**
 * Two hoops of different sizes expand on opposing slopes.
 * Radii are 9g and 6.5g with g = 1-exp(-t/9), rotating the two planes about X by +/- pi/4.
 */
public record DoubleRing(double x, double y, double z) {
    public static final int TIPS = 56;
    public static final int TICKS = 38;

    public static DoubleRing tip(int index, int tick) {
        if (index < 0 || index >= TIPS) {
            throw new IllegalArgumentException("Invalid index: " + index);
        }
        if (tick < 0 || tick > TICKS) {
            throw new IllegalArgumentException("Invalid tick: " + tick);
        }
        boolean outer = index < 28;
        double a = (index % 28) * StrictMath.TAU / 28;
        double r = (outer ? 9 : 6.5) * -StrictMath.expm1(-tick / 9.0);
        double v = r * StrictMath.sin(a) / StrictMath.sqrt(2);
        return new DoubleRing(r * StrictMath.cos(a) + 0.0, (outer ? v : -v) + 0.0, v + 0.0);
    }
}
