package dev.skybloom;

/**
 * Thins bursts by distance. Rockets burst 15 to 45 blocks up and shows are watched from further
 * away, so shapes stay complete to 64 blocks and fade out of the budget at the 160 blocks within
 * which launches are sent.
 */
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
        if (distanceSquared <= 64.0 * 64.0) {
            scaled = requested;
        } else if (distanceSquared <= 112.0 * 112.0) {
            scaled = requested / 2;
        } else if (distanceSquared <= 160.0 * 160.0) {
            scaled = requested / 4;
        } else {
            scaled = 0;
        }
        return Math.min(scaled, remaining);
    }
}
