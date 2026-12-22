package dev.skybloom;

/**
 * Extra behaviour a star can carry, at most three distinct ones per star. The ids are stored in
 * items and sent over the network, so they never change meaning; new modifiers get new ids.
 */
public enum Modifier {
    /** Diamond: particles leave a longer trail. */
    TRAIL(0),
    /** Glowstone dust: particles twinkle as they fade. */
    TWINKLE(1),
    AMETHYST_CHIME(2),
    GOLD_GLITTER(3),
    HONEYCOMB_PERSISTENCE(4),
    PHANTOM_SLOW_FALL(5),
    // What each of these does is described in ModifierCatalog.
    SMALL(6),
    LARGE(7),
    GIANT(8),
    DELAYED(9),
    DOUBLE_BURST(10),
    STROBE(11),
    CRACKLE(12),
    COLOR_SHIFT(13),
    HEAVY(14),
    RISING(15),
    WIND(16),
    SPIN(17),
    SWARM(18),
    PIECE_BY_PIECE(19),
    WAVE(20),
    HOLD(21),
    SCATTER(22),
    SILENT(23),
    WHISTLE(24),
    THUNDER(25);

    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

    public String translation() {
        return switch (this) {
            case TRAIL -> "item.minecraft.firework_star.trail";
            case TWINKLE -> "item.minecraft.firework_star.flicker";
            default -> "modifier.skybloom." + key();
        };
    }

    static boolean compatible(java.util.Set<Modifier> mods) {
        return ModifierCatalog.compatibleSelection(mods.stream().map(Modifier::key).toList());
    }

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
