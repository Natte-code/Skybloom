package dev.skybloom;

public record Willow(double x, double y, double z) {
    public static final int BRANCHES = 24;
    public static final int TICKS = 46;

    // Stagger the crown so that neighboring tips fall at different heights.
    public static Willow tip(int branch, int tick) {
        double angle = branch * Math.TAU / BRANCHES;
        double reach = 1 - Math.exp(-tick / 12.0);
        double radius = (6 + branch % 3) * reach;
        double height = (5 + branch % 4) * reach - 0.0065 * tick * tick;
        return new Willow(radius * Math.cos(angle), height, radius * Math.sin(angle));
    }
}
