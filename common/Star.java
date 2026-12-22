package dev.skybloom;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * One firework star: the reusable design a pattern produces and a rocket carries.
 *
 * <p>The record validates itself and holds only immutable copies of its inputs, so an instance is
 * always well-formed and two stars with the same design are {@code equal}. {@link #decode} turns
 * untrusted bytes into an instance or throws {@link IllegalArgumentException}.
 *
 * <p>Wire format, big-endian, {@link #encodedSize()} bytes, at most {@value #MAX_ENCODED_SIZE}:
 * shape (1), color count (1), colors (1 each), fade count (1), fades (1 each), distribution id
 * (1), modifier count (1), modifier ids (1 each, strictly ascending). A star that
 * {@linkplain Shapes#isWord writes} then has its text: length (1), characters (1 each). One of the
 * shape {@link Shapes#DRAWING} has its {@link Drawing} there instead. Every byte is unsigned.
 * Ascending modifier ids make the encoding canonical: one star has exactly one byte form.
 *
 * <p>Nulls: a null distribution, list, set or element throws {@link NullPointerException}. Every
 * other invalid value throws {@link IllegalArgumentException}.
 *
 * @param shape        effect id, any {@link Shapes#isKnown known} id, drawable or not; see
 *                     {@link #isKnownShape}
 * @param colors       1 to {@value #MAX_COLORS} base dye ids, each {@code 0..15}; order matters and
 *                     repeats are allowed
 * @param fades        0 to {@value #MAX_FADES} fade dye ids, each {@code 0..15}; order matters and
 *                     repeats are allowed
 * @param distribution how the base colors spread over the particles
 * @param modifiers    0 to {@value #MAX_MODIFIERS} distinct modifiers; iterates in id order
 * @param text         what a star of a {@linkplain Shapes#isWord word shape} writes, see {@link Letters#clean}, or its {@link Drawing}; empty for
 *                     every other shape
 */
public record Star(int shape, List<Integer> colors, List<Integer> fades, Distribution distribution,
                   Set<Modifier> modifiers, String text) {
    public static final int MAX_COLORS = 4;
    public static final int MAX_FADES = 4;
    public static final int MAX_MODIFIERS = 3;
    /** Number of Minecraft dye colors; valid dye ids are {@code 0..DYES-1}. */
    public static final int DYES = 16;
    /** Largest possible {@link #encodedSize()}. */
    public static final int MAX_ENCODED_SIZE = 1 + 1 + MAX_COLORS + 1 + MAX_FADES + 1 + 1 + MAX_MODIFIERS
        + Math.max(1 + Letters.MAX_LENGTH, Drawing.MAX_ENCODED_SIZE);

    public Star {
        if (!isKnownShape(shape)) {
            throw new IllegalArgumentException("unknown shape id " + shape);
        }
        colors = dyes("colors", colors, 1, MAX_COLORS);
        fades = dyes("fades", fades, 0, MAX_FADES);
        if (distribution == null) {
            throw new NullPointerException("distribution");
        }
        if (modifiers == null) {
            throw new NullPointerException("modifiers");
        }
        EnumSet<Modifier> copy = EnumSet.noneOf(Modifier.class);
        for (Modifier m : modifiers) { // EnumSet.add would also reject null, but name it clearly
            if (m == null) {
                throw new NullPointerException("modifiers contains null");
            }
            copy.add(m);
        }
        if (copy.size() > MAX_MODIFIERS) {
            throw new IllegalArgumentException("at most " + MAX_MODIFIERS + " modifiers but got " + copy.size());
        }
        modifiers = Collections.unmodifiableSet(copy);
        if (shape == Shapes.DRAWING ? !Drawing.isDrawing(text) : Shapes.isWord(shape) ? !Letters.isText(text) : !text.isEmpty()) {
            throw new IllegalArgumentException("shape " + shape + " cannot write \"" + text + "\"");
        }
    }

    /** A star of any shape that {@linkplain Shapes#isWord writes} nothing. */
    public Star(int shape, List<Integer> colors, List<Integer> fades, Distribution distribution, Set<Modifier> modifiers) {
        this(shape, colors, fades, distribution, modifiers, "");
    }

    /**
     * For designs written by hand, which must never fail to load: letters without a text write a
     * question mark, a broken drawing becomes a heart, and other shapes ignore the text.
     */
    public static Star lenient(int shape, List<Integer> colors, List<Integer> fades, Distribution distribution,
                               Set<Modifier> modifiers, String text) {
        if (shape == Shapes.DRAWING) {
            return new Star(shape, colors, fades, distribution, modifiers, Drawing.isDrawing(text) ? text : Drawing.EXAMPLES.getFirst());
        }
        String clean = Shapes.isWord(shape) ? Letters.clean(text) : "";
        return new Star(shape, colors, fades, distribution, modifiers, Shapes.isWord(shape) && clean.isEmpty() ? "?" : clean);
    }

    /**
     * Whether {@code id} is an effect id a star may use as its shape: any {@link Shapes#isKnown
     * known} id, so items for every pattern can exist before its geometry does. Launching still
     * needs a {@link Shapes#isDrawable drawable} shape.
     */
    public static boolean isKnownShape(int id) {
        return Shapes.isKnown(id);
    }

    /** Number of bytes {@link #encode} writes. */
    public int encodedSize() {
        return 1 + 1 + colors.size() + 1 + fades.size() + 1 + 1 + modifiers.size()
            + (shape == Shapes.DRAWING ? Drawing.encodedSize(text) : Shapes.isWord(shape) ? 1 + text.length() : 0);
    }

    /**
     * Writes this star at the buffer's position.
     *
     * @throws java.nio.BufferOverflowException if fewer than {@link #encodedSize()} bytes remain
     */
    public void encode(ByteBuffer out) {
        out.put((byte) shape);
        out.put((byte) colors.size());
        for (int c : colors) out.put((byte) c);
        out.put((byte) fades.size());
        for (int f : fades) out.put((byte) f);
        out.put((byte) distribution.id());
        out.put((byte) modifiers.size());
        // Encode in ascending id order regardless of enum declaration order, so decode can
        // demand a canonical form.
        modifiers.stream().mapToInt(Modifier::id).sorted().forEach(id -> out.put((byte) id));
        if (shape == Shapes.DRAWING) Drawing.encode(text, out);
        else if (Shapes.isWord(shape)) Letters.encode(text, out);
    }

    /**
     * Reads one star from the buffer's position and advances past it. On failure the position is
     * unspecified.
     *
     * @throws NullPointerException     if {@code in} is null
     * @throws IllegalArgumentException if the bytes run out or any field is invalid, including
     *                                  modifier ids that are not strictly ascending
     */
    public static Star decode(ByteBuffer in) {
        try {
            int shape = in.get() & 0xFF;
            List<Integer> colors = readDyes(in, MAX_COLORS, "color");
            List<Integer> fades = readDyes(in, MAX_FADES, "fade");
            Distribution distribution = Distribution.byId(in.get() & 0xFF);
            int count = in.get() & 0xFF;
            if (count > MAX_MODIFIERS) {
                throw new IllegalArgumentException("at most " + MAX_MODIFIERS + " modifiers but got " + count);
            }
            EnumSet<Modifier> modifiers = EnumSet.noneOf(Modifier.class);
            int previous = -1;
            for (int i = 0; i < count; i++) {
                int id = in.get() & 0xFF;
                if (id <= previous) {
                    throw new IllegalArgumentException("modifier ids must be strictly ascending");
                }
                previous = id;
                modifiers.add(Modifier.byId(id));
            }
            return new Star(shape, colors, fades, distribution, modifiers, 
                shape == Shapes.DRAWING ? Drawing.decode(in) : Shapes.isWord(shape) ? Letters.decode(in) : "");
        } catch (BufferUnderflowException e) {
            throw new IllegalArgumentException("truncated star", e);
        }
    }

    private static List<Integer> readDyes(ByteBuffer in, int max, String what) {
        int count = in.get() & 0xFF;
        if (count > max) {
            throw new IllegalArgumentException("at most " + max + " " + what + "s but got " + count);
        }
        Integer[] dyes = new Integer[count];
        for (int i = 0; i < count; i++) {
            dyes[i] = in.get() & 0xFF; // range checked by the constructor
        }
        return List.of(dyes);
    }

    private static List<Integer> dyes(String name, List<Integer> dyes, int min, int max) {
        if (dyes == null) {
            throw new NullPointerException(name);
        }
        List<Integer> copy = List.copyOf(dyes); // throws NullPointerException on a null element
        if (copy.size() < min || copy.size() > max) {
            throw new IllegalArgumentException(name + " needs " + min + ".." + max + " entries but got " + copy.size());
        }
        for (int dye : copy) {
            if (dye < 0 || dye >= DYES) {
                throw new IllegalArgumentException(name + " has invalid dye id " + dye);
            }
        }
        return copy;
    }
}
