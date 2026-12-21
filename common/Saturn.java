package dev.skybloom;

/**
 * A small spherical planet blooms inside a wide tilted ring.
 * A Fibonacci sphere of radius 3.4g sits inside a radius 9g circle tilted by asin(0.6), g = 1-exp(-t/8).
 */
public record Saturn(double x, double y, double z) {
    public static final int TIPS = 64;
    public static final int TICKS = 40;

    public static Saturn tip(int index, int tick) {
        if (index < 0 || index >= TIPS) {
            throw new IllegalArgumentException("Invalid index: " + index);
        }
        if (tick < 0 || tick > TICKS) {
            throw new IllegalArgumentException("Invalid tick: " + tick);
        }
        double g = -StrictMath.expm1(-tick / 8.0);
        if (index < 24) {
            double y = 1 - (index + .5) / 12;
            double r = 3.4 * g * StrictMath.sqrt(1 - y * y);
            double a = index * StrictMath.PI * (3 - StrictMath.sqrt(5));
            return new Saturn(r * StrictMath.cos(a) + 0.0, 3.4 * g * y + 0.0,
                r * StrictMath.sin(a) + 0.0);
        }
        double a = (index - 24) * StrictMath.TAU / 40;
        double v = 9 * g * StrictMath.sin(a);
        return new Saturn(9 * g * StrictMath.cos(a) + 0.0, .6 * v + 0.0, .8 * v + 0.0);
    }
}
