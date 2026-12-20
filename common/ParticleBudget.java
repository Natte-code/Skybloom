package dev.skybloom;

public final class ParticleBudget {
    private ParticleBudget() {
    }

    public static int tips(int requested, double distanceSquared, int remaining) {
        if (requested < 0) {
            throw new IllegalArgumentException("requested must not be negative");
        }
        if (!Double.isFinite(distanceSquared) || distanceSquared < 0.0) {
            throw new IllegalArgumentException("distanceSquared must be finite and nonnegative");
        }
        if (remaining < 0) {
            throw new IllegalArgumentException("remaining must not be negative");
        }

        int scaled;
        if (distanceSquared <= 24.0 * 24.0) {
            scaled = requested;
        } else if (distanceSquared <= 48.0 * 48.0) {
            scaled = requested / 2;
        } else if (distanceSquared <= 80.0 * 80.0) {
            scaled = requested / 4;
        } else {
            scaled = 0;
        }
        return Math.min(scaled, remaining);
    }
}
