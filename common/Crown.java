package dev.skybloom;

/*
 * Based on Skybloom by Natte-code (@Natte-code): https://github.com/Natte-code/Skybloom
 * Licensed under Skybloom License 1.0; see ../LICENSE.
 */

/**
 * Five rising points and a broad base form a crisp crown outline.
 *
 * <p>Eleven vertices describe the front-facing crown profile; four samples interpolate
 * each edge as the whole outline grows to its final size.
 */
public record Crown(double x, double y, double z) {
    public static final int TIPS = 44;
    public static final int TICKS = 40;

    private static final int SAMPLES_PER_EDGE = 4;
    private static final int VERTICES = TIPS / SAMPLES_PER_EDGE;
    private static final double FINAL_GROWTH = -StrictMath.expm1(-TICKS / 8.0);

    /** Position of one sampled crown-outline point, relative to the burst origin. */
    public static Crown tip(int index, int tick) {
        checkRange(index, tick);

        int edge = index / SAMPLES_PER_EDGE;
        int sample = index % SAMPLES_PER_EDGE;
        int next = (edge + 1) % VERTICES;
        double fraction = sample / (double) SAMPLES_PER_EDGE;
        double growth = -StrictMath.expm1(-tick / 8.0) / FINAL_GROWTH;
        double x = (vertexX(edge) + (vertexX(next) - vertexX(edge)) * fraction) * growth;
        double y = (vertexY(edge) + (vertexY(next) - vertexY(edge)) * fraction) * growth;
        return new Crown(x + 0.0, y + 0.0, 0.0);
    }

    private static double vertexX(int vertex) {
        return switch (vertex) {
            case 0 -> -4.8;
            case 1 -> 4.8;
            case 2 -> 4.0;
            case 3 -> 2.9;
            case 4 -> 1.9;
            case 5 -> 0.95;
            case 6 -> 0.0;
            case 7 -> -0.95;
            case 8 -> -1.9;
            case 9 -> -2.9;
            case 10 -> -4.0;
            default -> throw new IllegalArgumentException("invalid crown vertex " + vertex);
        };
    }

    private static double vertexY(int vertex) {
        return switch (vertex) {
            case 0, 1 -> -3.0;
            case 2, 10 -> 3.0;
            case 3, 5, 7, 9 -> 0.2;
            case 4, 8 -> 4.0;
            case 6 -> 3.2;
            default -> throw new IllegalArgumentException("invalid crown vertex " + vertex);
        };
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
