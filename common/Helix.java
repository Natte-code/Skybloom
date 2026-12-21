package dev.skybloom;

/**
 * Twin strands rise and wind around a vertical axis.
 * At fraction u, height is g(14u-7)+0.05t and phase is 3 pi u + 0.12t with opposite strands at radius 3.2g, g = 1-exp(-t/9).
 */
public record Helix(double x, double y, double z) {
    public static final int TIPS = 48;
    public static final int TICKS = 48;

    public static Helix tip(int index, int tick) {
        if (index < 0 || index >= TIPS) {
            throw new IllegalArgumentException("Invalid index: " + index);
        }
        if (tick < 0 || tick > TICKS) {
            throw new IllegalArgumentException("Invalid tick: " + tick);
        }
        double g = -StrictMath.expm1(-tick / 9.0);
        double u = (index % 24) / 23.0;
        double a = 3 * StrictMath.PI * u + .12 * tick;
        double r = (index < 24 ? 3.2 : -3.2) * g;
        return new Helix(r * StrictMath.cos(a) + 0.0, g * (14 * u - 7) + .05 * tick + 0.0,
            r * StrictMath.sin(a) + 0.0);
    }
}
