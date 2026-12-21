package dev.skybloom;

import java.util.List;
import java.util.Locale;

/**
 * What a firework cake holds: a box of tubes that plays a small show of its own. The size is the
 * block, everything else is this design. {@link CakePlan} turns both into shots.
 *
 * @param stars  1 to {@value #MAX_STARS} effects, in the order they are first seen
 * @param rarity how special it is; {@link Rarity#LEGENDARY} is only found, never crafted
 * @param theme  name of a finished show, or empty; {@code [a-z_]}, see {@link #themeKey}
 */
public record Cake(List<Star> stars, Aim aim, Finale finale, Rarity rarity, String theme) {
    public static final int MAX_STARS = 4;
    private static final int MAX_THEME = 32;

    /** Four boxes. The ids are block ids and saved in worlds, so they never change. */
    public enum Size {
        SMALL(9, 3, 200), MEDIUM(16, 4, 360), LARGE(25, 5, 560), GRAND(49, 7, 900);

        public final int shots;
        /** Tubes in one row. */
        final int row;
        /** Ticks from the first shot to the last. */
        final int length;

        Size(int shots, int row, int length) {
            this.shots = shots;
            this.row = row;
            this.length = length;
        }

        public String id() {
            return Cake.name(this) + "_cake";
        }
    }

    public enum Rarity { COMMON, UNCOMMON, RARE, EPIC, LEGENDARY }

    /** Where the tubes point, as seen by whoever placed the box. */
    public enum Aim { UP, FAN, ZIGZAG, V }

    public enum Finale { NONE, BURST, GRAND }

    /** For a box placed without a design, for example by a command. */
    public static final Cake PLAIN = new Cake(List.of(Showcase.star(Shapes.PEONY)), Aim.UP, Finale.NONE, Rarity.COMMON, "");

    /** @throws IllegalArgumentException if there are too few or many stars or the theme is malformed */
    public Cake {
        stars = List.copyOf(stars);
        if (stars.isEmpty() || stars.size() > MAX_STARS) {
            throw new IllegalArgumentException("a cake needs 1.." + MAX_STARS + " stars but got " + stars.size());
        }
        if (aim == null || finale == null || rarity == null) throw new NullPointerException();
        if (!isTheme(theme)) throw new IllegalArgumentException("bad theme " + theme);
    }

    public static boolean isTheme(String theme) {
        return theme.length() <= MAX_THEME && theme.chars().allMatch(c -> c >= 'a' && c <= 'z' || c == '_');
    }

    /** Translation key of the show's name; only for a cake with a theme. */
    public String themeKey() {
        return "cake.skybloom.theme." + theme;
    }

    /** Translation key of a rarity, aim or finale. */
    public static String key(Enum<?> part) {
        return "cake.skybloom." + part.getDeclaringClass().getSimpleName().toLowerCase(Locale.ROOT) + "." + name(part);
    }

    static String name(Enum<?> part) {
        return part.name().toLowerCase(Locale.ROOT);
    }
}
