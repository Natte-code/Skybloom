package dev.skybloom;

import java.nio.ByteBuffer;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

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
    /** Half the thickness of an outlined letter, in columns; the least blocks between its sparks; the shortest edge drawn, in columns. */
    private static final double HALF_STROKE = 0.6, EDGE_STEP = 0.45, SMALLEST_LOOP = 2.2;
    private static final Map<Character, List<List<Dot>>> EDGES = new ConcurrentHashMap<>();

    static {
        if (GLYPHS.length != ALPHABET.length()) throw new AssertionError("a glyph for every character");
    }

    private Letters() {}

    /**
     * Where one spark ends up, in blocks from the middle: x to the reader's right, y up.
     *
     * @param letter which of the text's letters it belongs to, spaces not counted
     */
    public record Dot(double x, double y, int letter) {}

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
        return dots(text, false, most);
    }

    /** What a star writes, in at most as many sparks as one star may have. */
    static List<Dot> of(Star star) {
        return of(star, Sparks.MAX_SPARKS);
    }

    /** The same, coarser if there is little room, but always readable and so never fewer than it takes. */
    static List<Dot> of(Star star, int most) {
        // Few steps, so that nearly every burst finds its word in the memory.
        int fits = most >= Sparks.MAX_SPARKS ? Sparks.MAX_SPARKS : most >= 300 ? 300 : 200;
        boolean outline = star.shape() == Shapes.OUTLINE_LETTERS;
        Written key = new Written(star.text(), outline, fits);
        synchronized (WRITTEN) {
            List<Dot> known = WRITTEN.get(key);
            if (known != null) return known;
        }
        List<Dot> dots = List.copyOf(dots(star.text(), outline, fits));
        synchronized (WRITTEN) {
            WRITTEN.put(key, dots);
        }
        return dots;
    }

    private record Written(String text, boolean outline, int most) {}

    /** The words written last. A show repeats its words, on the server as well as on the client. */
    private static final Map<Written, List<Dot>> WRITTEN = new LinkedHashMap<>(16, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Written, List<Dot>> eldest) {
            return size() > 64;
        }
    };

    /** @param outline thick letters of which only the edge is drawn */
    public static List<Dot> dots(String text, boolean outline, int most) {
        double thick = outline ? 2 * HALF_STROKE : 0;
        List<String> best = List.of();
        double size = 0;
        for (int width = 1; width <= text.length(); width++) {
            List<String> lines = wrap(text, width);
            int wide = lines.stream().mapToInt(line -> width(line, outline)).max().orElse(1);
            double fits = Math.min(LARGEST, Math.min(WIDTH / (wide + thick), HEIGHT / (height(lines, outline) + thick)));
            // Of two that are equally large, the one with fewer lines.
            if (fits > size + 1e-9 || fits > size - 1e-9 && lines.size() < best.size()) {
                best = lines;
                size = fits;
            }
        }

        if (outline) return edges(best, size, most);
        List<int[]> lit = new ArrayList<>();
        int top = 0, letter = 0;
        for (String line : best) {
            // In half steps, so every line can be centered.
            int left = -width(line, false);
            if (marked(line)) top += 2;
            for (char c : line.toCharArray()) {
                for (int[] at : glyph(c)) lit.add(new int[] {left + 2 * at[0], -2 * (top + at[1]), letter});
                if (c != ' ') letter++;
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
                joined.add(new int[] {p[0] + step[0] / 2, p[1] + step[1] / 2, p[2]});
            }
        }
        double middle = height(best, false) - 1;
        double half = size / 2;
        List<Dot> dots = new ArrayList<>();
        for (int[] p : joined.size() <= most ? joined : all) dots.add(new Dot((p[0] + 1) * half, (p[1] + middle) * half, p[2]));
        return dots;
    }

    private static List<Dot> edges(List<String> lines, double size, int most) {
        List<List<Dot>> loops = new ArrayList<>();
        double top = (height(lines, true) - 1) / 2.0;
        int letter = 0;
        for (String line : lines) {
            double left = -(width(line, true) - 1) / 2.0;
            if (marked(line)) top -= 2;
            for (char c : line.toCharArray()) {
                if (c != ' ') {
                    for (List<Dot> loop : EDGES.computeIfAbsent(c, Letters::trace)) {
                        double x = left, y = top;
                        int of = letter;
                        loops.add(loop.stream().map(d -> new Dot((d.x() + x) * size, (d.y() + y) * size, of)).toList());
                    }
                    letter++;
                }
                left += advance(c) + 2;
            }
            top -= 10;
        }
        double length = loops.stream().mapToDouble(Letters::length).sum();
        // Every loop may round up by one spark.
        double step = Math.max(EDGE_STEP, length / (most - loops.size()));
        List<Dot> dots = new ArrayList<>();
        for (List<Dot> loop : loops) {
            int count = Math.max(4, (int) Math.ceil(length(loop) / step));
            double each = length(loop) / count, walked = 0;
            int next = 0;
            for (int i = 0; i < loop.size() && next < count; i++) {
                Dot a = loop.get(i), b = loop.get((i + 1) % loop.size());
                double part = Math.hypot(b.x() - a.x(), b.y() - a.y());
                for (; next < count && next * each < walked + part; next++) {
                    double at = (next * each - walked) / part;
                    dots.add(new Dot(a.x() + (b.x() - a.x()) * at, a.y() + (b.y() - a.y()) * at, a.letter()));
                }
                walked += part;
            }
        }
        dots.sort(Comparator.comparingDouble(Dot::x).thenComparingDouble(Dot::y));
        return dots;
    }

    private static double length(List<Dot> loop) {
        double length = 0;
        for (int i = 0; i < loop.size(); i++) {
            Dot a = loop.get(i), b = loop.get((i + 1) % loop.size());
            length += Math.hypot(b.x() - a.x(), b.y() - a.y());
        }
        return length;
    }

    /** The closed edges of a glyph with thick strokes: its outside, and the inside of every hole. */
    private static List<List<Dot>> trace(char c) {
        List<double[]> strokes = new ArrayList<>();
        List<int[]> points = glyph(c);
        for (int[] p : points) {
            strokes.add(new double[] {p[0], -p[1], p[0], -p[1]});
            for (int[] q : points) {
                int dx = q[0] - p[0], dy = q[1] - p[1];
                if (dx < 0 || dx > 1 || Math.abs(dy) > 1 || dx == 0 && dy <= 0) continue;
                boolean corner = dx != 0 && dy != 0 && points.stream().anyMatch(o ->
                    o[0] == q[0] && o[1] == p[1] || o[0] == p[0] && o[1] == q[1]);
                if (!corner) strokes.add(new double[] {p[0], -p[1], q[0], -q[1]});
            }
        }
        // Follow the border between grid points inside and outside the strokes.
        int cells = 10, wide = 7 * cells, high = 12 * cells;
        double[][] depth = new double[wide + 1][high + 1];
        for (int i = 0; i <= wide; i++) {
            for (int j = 0; j <= high; j++) {
                double x = (double) i / cells - 1.503, y = (double) j / cells - 8.003, near = 99;
                for (double[] s : strokes) near = Math.min(near, distance(x, y, s));
                depth[i][j] = HALF_STROKE - near;
            }
        }
        Map<Long, List<Long>> next = new LinkedHashMap<>();
        Map<Long, Dot> at = new HashMap<>();
        for (int i = 0; i < wide; i++) {
            for (int j = 0; j < high; j++) {
                int[][] corners = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                List<Long> crossed = new ArrayList<>();
                for (int k = 0; k < 4; k++) {
                    int[] a = corners[k], b = corners[(k + 1) % 4];
                    double da = depth[a[0]][a[1]], db = depth[b[0]][b[1]];
                    if (da > 0 == db > 0) continue;
                    long key = 2L * (Math.min(a[0], b[0]) * 1000L + Math.min(a[1], b[1])) + (a[0] == b[0] ? 1 : 0);
                    double f = da / (da - db);
                    at.putIfAbsent(key, new Dot((a[0] + f * (b[0] - a[0])) / cells - 1.503, (a[1] + f * (b[1] - a[1])) / cells - 8.003, 0));
                    crossed.add(key);
                }
                for (int k = 0; k + 1 < crossed.size(); k += 2) {
                    next.computeIfAbsent(crossed.get(k), n -> new ArrayList<>()).add(crossed.get(k + 1));
                    next.computeIfAbsent(crossed.get(k + 1), n -> new ArrayList<>()).add(crossed.get(k));
                }
            }
        }
        List<List<Dot>> loops = new ArrayList<>();
        Set<Long> done = new HashSet<>();
        for (Long start : next.keySet()) {
            List<Dot> loop = new ArrayList<>();
            for (Long here = start; here != null; ) {
                if (!done.add(here)) break;
                loop.add(at.get(here));
                here = next.get(here).stream().filter(n -> !done.contains(n)).findFirst().orElse(null);
            }
            // A hole this small is a blot, not a part of the letter.
            if (length(loop) > SMALLEST_LOOP) loops.add(loop);
        }
        return loops;
    }

    private static double distance(double x, double y, double[] s) {
        double dx = s[2] - s[0], dy = s[3] - s[1], square = dx * dx + dy * dy;
        double along = square == 0 ? 0 : Math.clamp(((x - s[0]) * dx + (y - s[1]) * dy) / square, 0, 1);
        double ox = Math.abs(x - s[0] - along * dx), oy = Math.abs(y - s[1] - along * dy);
        // Octagons instead of circles give the strokes cut corners.
        return Math.max(Math.max(ox, oy), (ox + oy) / 1.41);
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

    /** From the first column to the last, counted in columns. Thick letters stand further apart. */
    private static int width(String line, boolean outline) {
        int gap = outline ? 2 : 1, width = -gap;
        for (char c : line.toCharArray()) width += advance(c) + gap;
        return width;
    }

    private static int height(List<String> lines, boolean outline) {
        int height = (outline ? 10 : 9) * lines.size() - (outline ? 3 : 2);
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
