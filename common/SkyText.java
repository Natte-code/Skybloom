package dev.skybloom;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * What {@code /skybloom text} writes: words, with colors first if wanted: {@code HELLO},
 * {@code red,yellow HELLO} or {@code #ff8800 HELLO}. A star only knows the 16 dyes, so any other
 * color becomes the one or two dyes that together look most like it.
 */
public final class SkyText {
    /** How much two unlike dyes must gain to be better than a single one, which looks cleaner. */
    private static final double MIX_COST = 0.35;

    private SkyText() {}

    /** @throws IllegalArgumentException with a sentence for the player */
    public static Star parse(String input) {
        String text = input.strip();
        int space = text.indexOf(' ');
        List<Integer> colors = space < 0 ? null : colors(text.substring(0, space));
        String words = Letters.clean(colors == null ? text : text.substring(space + 1));
        if (words.isEmpty()) throw new IllegalArgumentException("nothing of that can be written in the sky");
        if (colors == null) return Showcase.letters(Shapes.LETTERS, words);
        return new Star(Shapes.LETTERS, colors, List.of(), colors.size() > 1 && !text.startsWith("#") ? Distribution.GRADIENT : Distribution.MIXED, Set.of(), words);
    }

    /** The dyes a word names, or null if it is not about colors. */
    static List<Integer> colors(String word) {
        if (word.matches("#[0-9a-fA-F]{6}")) return nearest(Integer.parseInt(word.substring(1), 16));
        List<Integer> dyes = new ArrayList<>();
        for (String name : word.split(",", -1)) {
            int id = 0;
            while (id < Dyes.COUNT && !Dyes.name(id).equals(name)) id++;
            if (id == Dyes.COUNT) return null;
            dyes.add(id);
        }
        if (dyes.size() > Star.MAX_COLORS) throw new IllegalArgumentException("at most " + Star.MAX_COLORS + " colors");
        return dyes;
    }

    /** The one or two dyes whose glow comes closest to this color. */
    public static List<Integer> nearest(int rgb) {
        List<Integer> best = List.of();
        double least = Double.MAX_VALUE;
        for (int a = 0; a < Dyes.COUNT; a++) {
            for (int b = a; b < Dyes.COUNT; b++) {
                List<Integer> dyes = a == b ? List.of(a) : List.of(a, b);
                double cost = distance(Dyes.mix(dyes), rgb) + MIX_COST * distance(Dyes.glow(a), Dyes.glow(b));
                if (cost < least) {
                    least = cost;
                    best = dyes;
                }
            }
        }
        return best;
    }

    /** Between two colors as the eye sees them, more or less: green counts most, blue least. */
    private static double distance(int a, int b) {
        double r = (a >> 16 & 255) - (b >> 16 & 255), g = (a >> 8 & 255) - (b >> 8 & 255), blue = (a & 255) - (b & 255);
        return Math.sqrt(3 * r * r + 4 * g * g + 2 * blue * blue);
    }
}
