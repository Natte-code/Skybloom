package dev.skybloom;

/**
 * Three curling arms unfurl in a steeply tilted plane.
 * For arm fraction u, radius is 9gu and phase is arm angle + 4.8gu + 0.02t, with g = 1-exp(-t/10).
 */
public record Spiral(double x, double y, double z) {
    public static final int TIPS = 48;
    public static final int TICKS = 42;

    public static Spiral tip(int index, int tick) {
        if (index < 0 || index >= TIPS) {
            throw new IllegalArgumentException("Invalid index: " + index);
        }
        if (tick < 0 || tick > TICKS) {
            throw new IllegalArgumentException("Invalid tick: " + tick);
        }
        double g = -StrictMath.expm1(-tick / 10.0);
        double u = (index / 3 + 1) / 16.0;
        double angle = (index % 3) * StrictMath.TAU / 3 + 4.8 * g * u + .02 * tick;
        double r = 9 * g * u;
        double v = r * StrictMath.sin(angle);
        return new Spiral(r * StrictMath.cos(angle) + 0.0, .8 * v + 0.0, .6 * v + 0.0);
    }
}
