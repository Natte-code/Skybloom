package dev.skybloom;

/**
 * A compact, bright head glides upward, leaving a widening trail that bends down.
 * With g = 1-exp(-t/16), the head travels 11g. Tail lag is 12g u,
 * where u = (s+s*s)/2 for sample fraction s. Gravity adds 0.0015 t^2 u^2 of drop.
 */
public record Comet(double x, double y, double z) {
    public static final int TIPS = 60;
    public static final int TICKS = 40;
    private static final int HEAD = 36;

    public static Comet tip(int index, int tick) {
        if (index < 0 || index >= TIPS) {
            throw new IllegalArgumentException("Invalid index: " + index);
        }
        if (tick < 0 || tick > TICKS) {
            throw new IllegalArgumentException("Invalid tick: " + tick);
        }
        double g = -StrictMath.expm1(-tick / 16.0);
        double angle = index * StrictMath.PI * (3 - StrictMath.sqrt(5));
        double travel = 11 * g;
        double spread;
        double drop = 0;
        if (index < HEAD) {
            // Tip zero marks the centre. Fill the ball with a golden-angle spiral.
            double axis = 1 - 2 * (index - .5) / (HEAD - 1);
            double radius = index == 0 ? 0 : .95 * g * StrictMath.cbrt(((index * 13) % HEAD) / (HEAD - 1.0));
            travel += radius * axis;
            spread = radius * StrictMath.sqrt(StrictMath.max(0, 1 - axis * axis));
        } else {
            // Increasing gaps and spread leave fewer sparks at the trailing edge.
            double s = (index - HEAD + 1.0) / (TIPS - HEAD);
            double u = .5 * s * (1 + s);
            travel -= 12 * g * u;
            spread = (.18 + 1.1 * u) * g;
            drop = .0015 * tick * tick * u * u;
        }
        double side = spread * StrictMath.cos(angle);
        return new Comet(.8 * travel - .6 * side + 0.0,
            .6 * travel + .8 * side - drop + 0.0,
            spread * StrictMath.sin(angle) + 0.0);
    }
}
