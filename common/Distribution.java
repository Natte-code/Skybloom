package dev.skybloom;

/**
 * How a star spreads its base colors over its particles. The ids are stored in items and sent
 * over the network, so they never change meaning; new kinds get new ids.
 */
public enum Distribution {
    /** Each particle takes one base color, scattered evenly but irregularly. */
    MIXED(0),
    /** Particles take the base colors in turn. */
    ALTERNATING(1),
    /** The base colors blend smoothly around the burst. */
    GRADIENT(2),
    /** Each base color fills its own sector around the burst. */
    RADIAL(3),
    /** Each base color fills its own band from top to bottom. */
    LAYERED(4),
    /** The first color makes a smaller burst inside the others. */
    CORE(5),
    /** Each base color fills its own part from the viewer's left to right. */
    SPLIT(6),
    /** The base colors wind outwards, or around and up, twice each. */
    SPIRAL(7);

    private final int id;

    Distribution(int id) {
        this.id = id;
    }

    public int id() {
        return id;
    }

    /** @throws IllegalArgumentException for an unknown id */
    public static Distribution byId(int id) {
        for (Distribution d : values()) {
            if (d.id == id) return d;
        }
        throw new IllegalArgumentException("unknown distribution id " + id);
    }
}
