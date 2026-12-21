package dev.skybloom;

/**
 * Extra behaviour a star can carry, at most three distinct ones per star. The ids are stored in
 * items and sent over the network, so they never change meaning; new modifiers get new ids.
 */
public enum Modifier {
    /** Diamond: particles leave a longer trail. */
    TRAIL(0),
    /** Glowstone dust: particles twinkle as they fade. */
    TWINKLE(1);

    private final int id;

    Modifier(int id) {
        this.id = id;
    }

    public int id() {
        return id;
    }

    /** @throws IllegalArgumentException for an unknown id */
    public static Modifier byId(int id) {
        for (Modifier m : values()) {
            if (m.id == id) return m;
        }
        throw new IllegalArgumentException("unknown modifier id " + id);
    }
}
