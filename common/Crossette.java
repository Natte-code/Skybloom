package dev.skybloom;

/**
 * Eight rising and falling stars split into four-point crosses.
 * Centres expand on a tilted octagon of radius 6(1-exp(-t/9)). After tick 16 the four arms grow to 3(1-exp(-(t-16)/6)) with a shared downward drift.
 */
public record Crossette(double x, double y, double z) {
    public static final int TIPS = 32;
    public static final int TICKS = 40;

    public static Crossette tip(int index, int tick) {
        if (index < 0 || index >= TIPS) {
            throw new IllegalArgumentException("Invalid index: " + index);
        }
        if (tick < 0 || tick > TICKS) {
            throw new IllegalArgumentException("Invalid tick: " + tick);
        }
        // Stride four preserves both opposite stars and all four arms of each.
        int star = index % 8;
        int arm = index / 8;
        double a = (star + .5) * StrictMath.TAU / 8;
        double r = 6 * -StrictMath.expm1(-tick / 9.0);
        double elapsed = StrictMath.max(0, tick - 16);
        double split = 3 * -StrictMath.expm1(-elapsed / 6);
        double x = r * StrictMath.cos(a) + (arm == 0 ? split : arm == 2 ? -split : 0);
        double v = r * StrictMath.sin(a) + (arm == 1 ? split : arm == 3 ? -split : 0);
        return new Crossette(x + 0.0, .8 * v - .002 * elapsed * elapsed + 0.0, .6 * v + 0.0);
    }
}
