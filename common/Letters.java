package dev.skybloom;

import java.nio.ByteBuffer;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

/**
 * Words written in the sky: which characters there are, and where the sparks of a text go. The
 * player names a letters pattern in an anvil, and {@link #clean} turns that name into the text.
 */
public final class Letters {
    /** Longest text one star writes; more would be too small to read from the ground. */
    public static final int MAX_LENGTH = 16;
    public static final String HEART = "\u2665", STAR = "\u2605";

    /** Position is the id on the wire, so only ever add at the end. The space has no glyph. */
    private static final String ALPHABET = " ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789!?.,-+&':/#%()"
        + HEART + STAR + "\u00c6\u00d8\u00c5\u00c4\u00d6\u00dc\u00c9";

    /** Seven rows of five, top first; one hexadecimal pair per row. In the order of the alphabet. */
    private static final String[] GLYPHS = {
        "00000000000000",
        "0E11111F111111", "1E11111E11111E", "0E11101010110E", "1E11111111111E", "1F10101E10101F", "1F10101E101010",
        "0E11101711110E", "1111111F111111", "0E04040404040E", "0702020202120C", "11121418141211", "1010101010101F",
        "111B1515111111", "11111915131111", "0E11111111110E", "1E11111E101010", "0E11111115120D", "1E11111E141211",
        "0F10100E01011E", "1F040404040404", "1111111111110E", "11111111110A04", "1111111515150A", "11110A040A1111",
        "11110A04040404", "1F01020408101F",
        "0E11131519110E", "040C040404040E", "0E11010204081F", "1F02040201110E", "02060A121F0202", "1F101E0101110E",
        "0608101E11110E", "1F010204080808", "0E11110E11110E", "0E11110F01020C",
        "04040404040004", "0E110102040004", "00000000000004", "00000000000408", "0000000E000000", "0004041F040400",
        "0C12140815120D", "04040800000000", "00000400040000", "01010204081010", "0A0A1F0A1F0A0A", "18190204081303",
        "02040808080402", "08040202020408", "0A151111110A04", "04041F0E0E1B11",
        "0F14141F141417", "010E131519100E",
        // The rest are letters with a mark in two rows above them.
        "0E11111F111111", "0E11111F111111", "0E11111111110E", "1111111111110E", "1F10101E10101F"};
    private static final String[] MARKS = {"040A", "0A00", "0A00", "0A00", "0204"};
    private static final int MARKED = GLYPHS.length - MARKS.length;

    /** Blocks a text may fill in a rocket's burst, and the most between two rows of a glyph. */
    private static final double WIDTH = 32, HEIGHT = 16, LARGEST = 1.6;
    private static final int SPACE = 3;

    static {
        if (GLYPHS.length != ALPHABET.length()) throw new AssertionError("a glyph for every character");
    }

    private Letters() {}

    /** Where one spark ends up, in blocks from the middle: x to the reader's right, y up. */
    public record Dot(double x, double y) {}

    /**
     * The text a name gives: capitals, without what cannot be written, at most
     * {@value #MAX_LENGTH} characters. A heart can be typed as {@code <3}. Empty if nothing is left.
     */
    public static String clean(String name) {
        if (name == null) return "";
        StringBuilder text = new StringBuilder();
        for (char c : name.replace("<3", HEART).toUpperCase(Locale.ROOT).toCharArray()) {
            // An accent that has no glyph is dropped, not the whole letter.
            if (ALPHABET.indexOf(c) < 0) c = Normalizer.normalize(String.valueOf(c), Normalizer.Form.NFD).charAt(0);
            if (ALPHABET.indexOf(c) < 0 || c == ' ' && (text.isEmpty() || text.charAt(text.length() - 1) == ' ')) continue;
            text.append(c);
            if (text.length() == MAX_LENGTH) break;
        }
        return text.toString().strip();
    }

    /** Whether a star can carry this text as it is. */
    static boolean isText(String text) {
        return !text.isEmpty() && text.equals(clean(text));
    }

    static void encode(String text, ByteBuffer out) {
        out.put((byte) text.length());
        for (char c : text.toCharArray()) out.put((byte) ALPHABET.indexOf(c));
    }

    /** @throws IllegalArgumentException for unknown characters; the star checks the rest */
    static String decode(ByteBuffer in) {
        int length = in.get() & 0xFF;
        if (length > MAX_LENGTH) throw new IllegalArgumentException("text of " + length + " characters");
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < length; i++) {
            int id = in.get() & 0xFF;
            if (id >= ALPHABET.length()) throw new IllegalArgumentException("unknown character " + id);
            text.append(ALPHABET.charAt(id));
        }
        return text.toString();
    }

    /** The text around the origin, from left to right, on as many lines as make it largest. */
    public static List<Dot> dots(String text, int most) {
        List<String> best = List.of();
        double size = 0;
        for (int width = 1; width <= text.length(); width++) {
            List<String> lines = wrap(text, width);
            int wide = lines.stream().mapToInt(Letters::width).max().orElse(1);
            double fits = Math.min(LARGEST, Math.min(WIDTH / wide, HEIGHT / height(lines)));
            // Of two that are equally large, the one with fewer lines.
            if (fits > size + 1e-9 || fits > size - 1e-9 && lines.size() < best.size()) {
                best = lines;
                size = fits;
            }
        }

        List<int[]> lit = new ArrayList<>();
        int top = 0;
        for (String line : best) {
            // In half steps, so every line can be centered.
            int left = -width(line);
            if (marked(line)) top += 2;
            for (char c : line.toCharArray()) {
                for (int[] at : glyph(c)) lit.add(new int[] {left + 2 * at[0], -2 * (top + at[1])});
                left += 2 * (advance(c) + 1);
            }
            top += 9;
        }
        TreeSet<int[]> all = new TreeSet<>(Comparator.<int[]>comparingInt(p -> p[0]).thenComparingInt(p -> p[1]));
        all.addAll(lit);
        TreeSet<int[]> joined = new TreeSet<>(all);
        // A spark halfway between neighbors makes strokes of them.
        for (int[] p : lit) {
            for (int[] step : new int[][] {{2, 0}, {0, 2}, {2, 2}, {2, -2}}) {
                boolean diagonal = step[0] != 0 && step[1] != 0;
                if (!all.contains(new int[] {p[0] + step[0], p[1] + step[1]})) continue;
                if (diagonal && (all.contains(new int[] {p[0] + step[0], p[1]}) || all.contains(new int[] {p[0], p[1] + step[1]}))) continue;
                joined.add(new int[] {p[0] + step[0] / 2, p[1] + step[1] / 2});
            }
        }
        double middle = height(best) - 1;
        double half = size / 2;
        List<Dot> dots = new ArrayList<>();
        for (int[] p : joined.size() <= most ? joined : all) dots.add(new Dot((p[0] + 1) * half, (p[1] + middle) * half));
        return dots;
    }

    /** Greedy, but a word longer than the width gets its own line. */
    private static List<String> wrap(String text, int width) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (!line.isEmpty() && line.length() + 1 + word.length() > width) {
                lines.add(line.toString());
                line.setLength(0);
            }
            if (!line.isEmpty()) line.append(' ');
            line.append(word);
        }
        lines.add(line.toString());
        return lines;
    }

    private static int width(String line) {
        int width = -1;
        for (char c : line.toCharArray()) width += advance(c) + 1;
        return width;
    }

    private static int height(List<String> lines) {
        int height = 9 * lines.size() - 2;
        for (String line : lines) if (marked(line)) height += 2;
        return height;
    }

    private static boolean marked(String line) {
        return line.chars().anyMatch(c -> ALPHABET.indexOf(c) >= MARKED);
    }

    private static int advance(char c) {
        return c == ' ' ? SPACE : glyph(c).stream().mapToInt(p -> p[0]).max().orElse(0) + 1;
    }

    /** Lit points as {column, row}; the first column always has one. Marks are in rows -2 and -1. */
    private static List<int[]> glyph(char c) {
        int id = ALPHABET.indexOf(c);
        List<int[]> points = new ArrayList<>();
        rows(points, GLYPHS[id], 0);
        if (id >= MARKED) rows(points, MARKS[id - MARKED], -2);
        int first = points.stream().mapToInt(p -> p[0]).min().orElse(0);
        for (int[] p : points) p[0] -= first;
        return points;
    }

    private static void rows(List<int[]> points, String rows, int top) {
        for (int row = 0; row < rows.length() / 2; row++) {
            int bits = Integer.parseInt(rows.substring(2 * row, 2 * row + 2), 16);
            for (int x = 0; x < 5; x++) if ((bits >> 4 - x & 1) != 0) points.add(new int[] {x, top + row});
        }
    }
}
