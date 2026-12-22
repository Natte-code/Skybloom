package dev.skybloom;

/** A narrow jet that keeps erupting for more than a second and rains down around itself. */
public record Volcano(double x, double y, double z) {
    public static final int TIPS = 64;
    public static final int TICKS = 60;
    /** Ticks between the first spark and the last. */
    static final int ERUPTS = 32;

    public static Volcano tip(int index, int tick) {
        if (index < 0 || index >= TIPS || tick < 0 || tick > TICKS) throw new IllegalArgumentException("no spark " + index + " at " + tick);
        double age = Math.max(0, tick - index * ERUPTS / TIPS), angle = index * 2.4;
        double slowed = -StrictMath.expm1(-age / 10), out = (1.5 + index % 7 * 0.6) * slowed;
        double y = 12 * slowed - 0.36 * (age - 10 * slowed);
        return new Volcano(out * StrictMath.cos(angle) + 0.0, y + 0.0, out * StrictMath.sin(angle) + 0.0);
    }
}
