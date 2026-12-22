package dev.skybloom;

import java.util.Locale;

/** How many particles something may use. */
public final class ParticleBudget {
    /** How many sparks a player wants. */
    public enum Amount {
        /** Follows the game's own particle setting. */
        MINECRAFT(-1), LOW(0.25), MEDIUM(0.5), HIGH(1);

        private final double share;

        Amount(double share) {
            this.share = share;
        }

        /**
         * Part of all sparks to draw, over 0 and at most 1.
         *
         * @param game the game's setting: 0 all, 1 decreased, 2 minimal
         */
        public double share(int game) {
            if (this != MINECRAFT) return share;
            return game <= 0 ? HIGH.share : game == 1 ? MEDIUM.share : LOW.share;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** Null if there is none with this name. */
        static Amount byKey(String key) {
            for (Amount amount : values()) if (amount.key().equals(key.toLowerCase(Locale.ROOT))) return amount;
            return null;
        }
    }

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
