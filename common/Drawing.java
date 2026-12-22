package dev.skybloom;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * A picture a player drew: 8, 16 or 32 pixels square, each empty or one of the 16 dyes. Kept as text,
 * so that a star can carry it like any other text and it can be written by hand: one character per
 * pixel, row by row from the top left, {@code .} for empty and {@code 0} to {@code f} for the dye.
 */
public final class Drawing {
    public static final List<Integer> SIZES = List.of(8, 16, 32);
    public static final int MAX_SIZE = 32;
    public static final char EMPTY = '.';
    /** Largest form on the wire: the size, a bit per pixel and half a byte per filled pixel. */
    public static final int MAX_ENCODED_SIZE = 1 + MAX_SIZE * MAX_SIZE / 8 + MAX_SIZE * MAX_SIZE / 2;

    private static final String DYES = "0123456789abcdef";

    /** Something to start from; also shows what is possible. */
    public static final List<String> EXAMPLES = List.of(
        ".ee..ee." + "e60eeeee" + "e6eeeeee" + "eeeeeeee" + ".eeeeee." + "..eeee.." + "...ee..." + "........",
        "55555555" + "55d55555" + "5..55..5" + "5..55..5" + "d55..55d" + "55....55" + "55....5d" + "55.55.55",
        smile(),
        ".............999" + "............9309" + "...........93039" + "..........93039." + ".........93039.." + "........93039..."
            + "..99...93039...." + "..939.93039....." + "...939039......." + "...93939........" + "....9399........" + "...cc9939......."
            + "..cc..9999......" + "99c............." + "9c9............." + "999.............");

    private Drawing() {}

    private static String smile() {
        StringBuilder out = new StringBuilder();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double dx = Math.abs(x - 7.5), dy = y - 7.5, far = Math.hypot(dx, dy);
                boolean eye = dx > 2 && dx < 4 && dy > -4 && dy < -1, mouth = dy > 1 && far > 4 && far < 5.3;
                out.append(far > 7.9 || eye || mouth ? EMPTY : far > 6.9 ? '1' : '4');
            }
        }
        return out.toString();
    }

    /** One spark of a picture: where it ends up, in blocks from the middle, and its dye. */
    public record Dot(double x, double y, int dye) {}

    /** The side of a drawing, or 0 if the text has the wrong length. */
    public static int size(String drawing) {
        for (int size : SIZES) if (drawing.length() == size * size) return size;
        return 0;
    }

    /** Whether this is a drawing with at least one pixel in it. */
    public static boolean isDrawing(String text) {
        if (size(text) == 0) return false;
        boolean filled = false;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == EMPTY) continue;
            if (DYES.indexOf(text.charAt(i)) < 0) return false;
            filled = true;
        }
        return filled;
    }

    public static String blank(int size) {
        return String.valueOf(EMPTY).repeat(size * size);
    }

    /** The dye of a pixel, or -1. */
    public static int dye(String drawing, int index) {
        return DYES.indexOf(drawing.charAt(index));
    }

    /** @param dye -1 for empty */
    static char pixel(int dye) {
        return dye < 0 ? EMPTY : DYES.charAt(dye);
    }

    /** The dyes used most, at most as many as a star has colors; the most common first. */
    public static List<Integer> colors(String drawing) {
        int[] count = new int[Dyes.COUNT];
        for (int i = 0; i < drawing.length(); i++) if (dye(drawing, i) >= 0) count[dye(drawing, i)]++;
        return java.util.stream.IntStream.range(0, Dyes.COUNT).filter(d -> count[d] > 0).boxed()
            .sorted((a, b) -> count[b] - count[a]).limit(Star.MAX_COLORS).toList();
    }

    /** The same picture on another grid: pixels become squares, or the most common of a square wins. */
    public static String resize(String drawing, int size) {
        int old = size(drawing);
        StringBuilder out = new StringBuilder();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (size >= old) {
                    out.append(drawing.charAt(y * old / size * old + x * old / size));
                    continue;
                }
                int step = old / size, best = 0;
                int[] count = new int[Dyes.COUNT + 1];
                for (int i = 0; i < step * step; i++) {
                    count[1 + dye(drawing, (y * step + i / step) * old + x * step + i % step)]++;
                }
                // Lines are thinner than half a square, so any color beats empty.
                for (int c = 1; c < count.length; c++) if (count[c] > (best == 0 ? 0 : count[best])) best = c;
                out.append(pixel(best - 1));
            }
        }
        return out.toString();
    }

    static int encodedSize(String drawing) {
        return 1 + drawing.length() / 8 + (filled(drawing) + 1) / 2;
    }

    /** Also takes an empty drawing. */
    public static void encode(String drawing, ByteBuffer out) {
        out.put((byte) size(drawing));
        for (int i = 0; i < drawing.length(); i += 8) {
            int bits = 0;
            for (int k = 0; k < 8; k++) if (drawing.charAt(i + k) != EMPTY) bits |= 1 << k;
            out.put((byte) bits);
        }
        int half = -1;
        for (int i = 0; i < drawing.length(); i++) {
            int dye = dye(drawing, i);
            if (dye < 0) continue;
            if (half < 0) {
                half = dye;
            } else {
                out.put((byte) (half | dye << 4));
                half = -1;
            }
        }
        if (half >= 0) out.put((byte) half);
    }

    /** @throws IllegalArgumentException for a size that does not exist or a second form of the same drawing */
    public static String decode(ByteBuffer in) {
        int size = in.get() & 0xFF;
        if (!SIZES.contains(size)) throw new IllegalArgumentException("a drawing of size " + size);
        byte[] filled = new byte[size * size / 8];
        in.get(filled);
        StringBuilder out = new StringBuilder();
        int pair = -1;
        for (int i = 0; i < size * size; i++) {
            if ((filled[i / 8] >> i % 8 & 1) == 0) {
                out.append(EMPTY);
            } else if (pair < 0) {
                pair = in.get() & 0xFF;
                out.append(pixel(pair & 15));
                pair >>= 4;
            } else {
                out.append(pixel(pair));
                pair = -1;
            }
        }
        if (pair > 0) throw new IllegalArgumentException("a color too many");
        return out.toString();
    }

    /** Blocks between two pixels; larger grids make larger pictures, but finer ones. */
    static double spacing(int size) {
        return size == 8 ? 2.4 : size == 16 ? 1.6 : 1;
    }

    /** Blocks across the whole grid. */
    static double width(String drawing) {
        return size(drawing) * spacing(size(drawing));
    }

    /** Sparks along one side of a pixel, so that coarse pixels are squares and not dots. */
    static int fine(int size) {
        return size == 8 ? 3 : size == 16 ? 2 : 1;
    }

    /** Pixels with a color. */
    static int filled(String drawing) {
        return (int) drawing.chars().filter(c -> c != EMPTY).count();
    }

    /** Half the height in blocks of what is drawn: {@code y} of the highest of its {@link #dots}. */
    static double half(String drawing) {
        int size = size(drawing), first = 0, last = drawing.length() - 1;
        while (drawing.charAt(first) == EMPTY) first++;
        while (drawing.charAt(last) == EMPTY) last--;
        return (last / size - first / size + (fine(size) - 1.0) / fine(size)) / 2 * spacing(size);
    }

    /** How many sparks the picture has when nothing holds it back. */
    static int sparks(String drawing) {
        return filled(drawing) * fine(size(drawing)) * fine(size(drawing));
    }

    /** All sparks of a picture. */
    public static List<Dot> dots(String drawing) {
        return dots(drawing, Integer.MAX_VALUE);
    }

    /**
     * The sparks of a picture, with what is drawn in the middle wherever it was on the grid. With
     * too little room for all of them it gets coarser but stays whole and as large.
     *
     * @param most sparks there is room for; the coarsest picture may have a few more
     */
    public static List<Dot> dots(String drawing, int most) {
        double width = width(drawing);
        int fine = fine(size(drawing));
        while (filled(drawing) * fine * fine > most) {
            if (fine > 1) fine--;
            else if (size(drawing) > SIZES.getFirst()) drawing = resize(drawing, size(drawing) / 2);
            else break;
        }
        int size = size(drawing), left = size, right = 0, top = size, bottom = 0;
        for (int i = 0; i < drawing.length(); i++) {
            if (dye(drawing, i) < 0) continue;
            left = Math.min(left, i % size);
            right = Math.max(right, i % size);
            top = Math.min(top, i / size);
            bottom = Math.max(bottom, i / size);
        }
        double step = width / size, part = step / fine;
        List<Dot> dots = new ArrayList<>();
        for (int i = 0; i < drawing.length(); i++) {
            int dye = dye(drawing, i);
            if (dye < 0) continue;
            double x = (i % size - (left + right) / 2.0) * step, y = ((top + bottom) / 2.0 - i / size) * step;
            for (int k = 0; k < fine * fine; k++) {
                dots.add(new Dot(x + (k % fine - (fine - 1) / 2.0) * part, y + (k / fine - (fine - 1) / 2.0) * part, dye));
            }
        }
        return dots;
    }
}
