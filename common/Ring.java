package dev.skybloom;

public record Ring(double x, double y, double z) {
    public static final int TIPS = 32;
    public static final int TICKS = 32;

    public static Ring tip(int index, int tick) {
        if (index < 0 || index >= TIPS || tick < 0 || tick > TICKS)
            throw new IllegalArgumentException("Invalid ring tip or tick");
        double angle = index * Math.TAU / TIPS;
        double remaining = 1.0 - (double) tick / TICKS;
        double radius = 7 * (1 - remaining * remaining);
        double fall = Math.max(0, tick - 16) / 16.0;
        return new Ring(radius * Math.cos(angle), -1.5 * fall * fall, radius * Math.sin(angle));
    }
}
