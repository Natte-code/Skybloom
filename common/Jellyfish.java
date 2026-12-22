package dev.skybloom;

/*
 * Based on Skybloom by Natte-code (@Natte-code): https://github.com/Natte-code/Skybloom
 * Licensed under Skybloom License 1.0; see ../LICENSE.
 */

/**
 * A domed bell opens above six wavering tentacles that trail down from its rim.
 *
 * <p>Twelve tips trace the upper half of a 3.6-block bell; six strands of six tips descend
 * from its centreline, with a small sinusoidal sway in depth.
 */
public record Jellyfish(double x, double y, double z) {
    public static final int TIPS = 48;
    public static final int TICKS = 48;

    private static final int BELL_TIPS = 12;
    private static final int TIPS_PER_TENTACLE = 6;
    private static final int TENTACLES = (TIPS - BELL_TIPS) / TIPS_PER_TENTACLE;
    private static final double FINAL_GROWTH = -StrictMath.expm1(-TICKS / 9.0);

    /** Position of one bell or tentacle spark relative to the burst origin. */
    public static Jellyfish tip(int index, int tick) {
        checkRange(index, tick);
        double growth = -StrictMath.expm1(-tick / 9.0) / FINAL_GROWTH;
        double x;
        double y;
        double z;

        if (index < BELL_TIPS) {
            double angle = StrictMath.PI * index / (BELL_TIPS - 1.0);
            x = 3.6 * StrictMath.cos(angle) * growth;
            y = (1.1 + 2.6 * StrictMath.sin(angle)) * growth;
            z = 0.25 * StrictMath.sin(2.0 * angle) * growth;
        } else {
            int local = index - BELL_TIPS;
            int tentacle = local / TIPS_PER_TENTACLE;
            int segment = local % TIPS_PER_TENTACLE;
            double along = (segment + 1.0) / TIPS_PER_TENTACLE;
            double phase = 2.0 * StrictMath.PI * along + tentacle * 0.73;
            double attachmentX = (tentacle - (TENTACLES - 1) / 2.0) * 1.05;
            x = (attachmentX + 0.32 * along * StrictMath.sin(phase)) * growth;
            y = (1.4 - 9.2 * along) * growth;
            z = 0.45 * StrictMath.sin(phase) * growth;
        }
        return new Jellyfish(x + 0.0, y + 0.0, z + 0.0);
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
