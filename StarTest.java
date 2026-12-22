import dev.skybloom.Distribution;
import dev.skybloom.Drawing;
import dev.skybloom.Letters;
import dev.skybloom.LaunchEvent;
import dev.skybloom.Modifier;
import dev.skybloom.Shapes;
import dev.skybloom.Star;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Standalone tests for Star (no dependencies).
 *
 * <pre>
 *   javac --release 21 -d out common/*.java StarTest.java
 *   java -ea -cp out StarTest
 * </pre>
 * Explicit checks, no {@code assert}; exits 1 on any failure.
 */
public final class StarTest {
    private interface Body { void run() throws Exception; }

    private static final List<String> FAILED = new ArrayList<>();
    private static int executed;

    private static void test(String name, Body body) {
        executed++;
        try {
            body.run();
            System.out.println("PASS  " + name);
        } catch (Throwable t) {
            FAILED.add(name);
            System.out.println("FAIL  " + name + "\n      " + t);
            if (!(t instanceof AssertionError)) {
                t.printStackTrace(System.out);
            }
        }
    }

    private static void require(boolean ok, String message) {
        if (!ok) {
            throw new AssertionError(message);
        }
    }

    private static void throwsType(Class<? extends Throwable> type, String what, Runnable action) {
        try {
            action.run();
        } catch (Throwable t) {
            if (type.isInstance(t)) return;
            throw new AssertionError(what + ": expected " + type.getSimpleName() + " but got " + t);
        }
        throw new AssertionError(what + ": expected " + type.getSimpleName() + " but nothing was thrown");
    }

    private static void rejects(String what, Runnable action) {
        throwsType(IllegalArgumentException.class, what, action);
    }

    private static List<Integer> dyes(int n) {
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < n; i++) l.add(i % Star.DYES);
        return l;
    }

    private static Star star(int colors, int fades, Set<Modifier> mods) {
        return new Star(LaunchEvent.PEONY, dyes(colors), dyes(fades), Distribution.GRADIENT, mods);
    }

    static byte[] bytes(Star s) {
        ByteBuffer b = ByteBuffer.allocate(s.encodedSize());
        s.encode(b);
        require(!b.hasRemaining(), "encodedSize matches written bytes");
        return b.array();
    }

    static Star decodeExact(byte[] data) {
        ByteBuffer in = ByteBuffer.wrap(data);
        Star s = Star.decode(in);
        if (in.hasRemaining()) throw new IllegalArgumentException("trailing");
        return s;
    }

    public static void main(String[] args) {
        test("example star round-trips and is equal", StarTest::roundTrip);
        test("wire layout is exact", StarTest::wireLayout);
        test("shape ids: known accepted, unknown rejected", StarTest::shapes);
        test("color, fade and modifier count limits", StarTest::limits);
        test("dye ids 0..15 only", StarTest::dyeIds);
        test("nulls throw NullPointerException", StarTest::nulls);
        test("modifiers are a set; duplicates impossible", StarTest::modifierSet);
        test("instances are immutable", StarTest::immutability);
        test("decode rejects bad bytes", StarTest::badBytes);
        test("fuzz: decode only throws IAE, accepted bytes re-encode identically", StarTest::fuzz);

        System.out.println();
        if (FAILED.isEmpty()) {
            System.out.println("All " + executed + " tests passed.");
        } else {
            System.out.println(FAILED.size() + " of " + executed + " tests FAILED: " + FAILED);
            System.exit(1);
        }
    }

    private static void roundTrip() {
        // Willow, yellow + orange fading to red, trail + twinkle.
        Star s = new Star(LaunchEvent.WILLOW, List.of(4, 1), List.of(14), Distribution.MIXED,
            EnumSet.of(Modifier.TRAIL, Modifier.TWINKLE));
        Star back = decodeExact(bytes(s));
        require(s.equals(back) && s.hashCode() == back.hashCode(), "round trip equal");
        require(Arrays.equals(bytes(s), bytes(back)), "re-encode identical");
        for (Distribution d : Distribution.values()) {
            Star t = new Star(LaunchEvent.RING, List.of(0, 0, 15, 15), List.of(), d, Set.of());
            require(t.equals(decodeExact(bytes(t))), "distribution " + d);
        }
        Star max = star(Star.MAX_COLORS, Star.MAX_FADES, EnumSet.of(Modifier.TRAIL, Modifier.TWINKLE, Modifier.AMETHYST_CHIME));
        require(max.equals(decodeExact(bytes(max))), "max star");
        // Two stars back to back in one buffer.
        ByteBuffer b = ByteBuffer.allocate(s.encodedSize() + max.encodedSize());
        s.encode(b);
        max.encode(b);
        b.flip();
        require(Star.decode(b).equals(s) && Star.decode(b).equals(max) && !b.hasRemaining(), "sequential decode");
    }

    private static void wireLayout() {
        Star s = new Star(LaunchEvent.PALM, List.of(3, 7), List.of(9), Distribution.ALTERNATING,
            EnumSet.of(Modifier.TWINKLE, Modifier.TRAIL));
        byte[] expected = {2, 2, 3, 7, 1, 9, 1, 2, 0, 1};
        require(Arrays.equals(bytes(s), expected), "layout " + Arrays.toString(bytes(s)));
        require(s.encodedSize() == 10, "size");
        require(Star.MAX_ENCODED_SIZE == 16 + Drawing.MAX_ENCODED_SIZE, "max size: 16, or with a drawing");
    }

    private static void shapes() {
        // Every one of the 24 pattern ids is a valid star shape, drawable yet or not.
        for (int id = 0; id < Shapes.COUNT; id++) {
            require(Star.isKnownShape(id), "known " + id);
            Star s = new Star(id, List.of(0), List.of(), Distribution.MIXED, Set.of());
            ByteBuffer buf = ByteBuffer.allocate(s.encodedSize());
            s.encode(buf);
            buf.flip();
            require(Star.decode(buf).equals(s), "round trip of shape " + id);
        }
        require(Star.isKnownShape(LaunchEvent.WILLOW) && Star.isKnownShape(Shapes.VORTEX), "edges");
        for (int id : new int[] {-1, Shapes.COUNT, 255, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            require(!Star.isKnownShape(id), "unknown " + id);
            rejects("shape " + id, () -> new Star(id, List.of(0), List.of(), Distribution.MIXED, Set.of()));
        }
    }

    private static void limits() {
        rejects("0 colors", () -> star(0, 0, Set.of()));
        star(1, 0, Set.of());
        star(Star.MAX_COLORS, 0, Set.of());
        rejects("max+1 colors", () -> star(Star.MAX_COLORS + 1, 0, Set.of()));
        star(1, 1, Set.of());
        star(1, Star.MAX_FADES, Set.of());
        rejects("max+1 fades", () -> star(1, Star.MAX_FADES + 1, Set.of()));
        star(1, 0, EnumSet.of(Modifier.TRAIL));
        star(1, 0, EnumSet.of(Modifier.TRAIL, Modifier.TWINKLE, Modifier.AMETHYST_CHIME));
        rejects("too many modifiers", () -> star(1, 0, EnumSet.allOf(Modifier.class)));
        // Hand-built bytes with 4 modifier ids.
        rejects("4 modifiers on the wire", () -> decodeExact(new byte[] {0, 1, 0, 0, 0, 4, 0, 1, 2, 3}));
        rejects("5 colors on the wire", () -> decodeExact(new byte[] {0, 5, 0, 0, 0, 0, 0, 0, 0, 0}));
        rejects("0 colors on the wire", () -> decodeExact(new byte[] {0, 0, 0, 0, 0}));
        rejects("5 fades on the wire", () -> decodeExact(new byte[] {0, 1, 0, 5, 0, 0, 0, 0, 0, 0, 0}));
    }

    private static void dyeIds() {
        new Star(0, List.of(0, 15), List.of(0, 15), Distribution.MIXED, Set.of());
        rejects("color -1", () -> new Star(0, List.of(-1), List.of(), Distribution.MIXED, Set.of()));
        rejects("color 16", () -> new Star(0, List.of(16), List.of(), Distribution.MIXED, Set.of()));
        rejects("fade -1", () -> new Star(0, List.of(1), List.of(-1), Distribution.MIXED, Set.of()));
        rejects("fade 16", () -> new Star(0, List.of(1), List.of(16), Distribution.MIXED, Set.of()));
        rejects("color 16 on the wire", () -> decodeExact(new byte[] {0, 1, 16, 0, 0, 0}));
        rejects("fade 255 on the wire", () -> decodeExact(new byte[] {0, 1, 1, 1, (byte) 255, 0, 0}));
        rejects("distribution 8 on the wire", () -> decodeExact(new byte[] {0, 1, 1, 0, 8, 0}));
    }

    private static void nulls() {
        throwsType(NullPointerException.class, "null colors",
            () -> new Star(0, null, List.of(), Distribution.MIXED, Set.of()));
        throwsType(NullPointerException.class, "null fades",
            () -> new Star(0, List.of(1), null, Distribution.MIXED, Set.of()));
        throwsType(NullPointerException.class, "null distribution",
            () -> new Star(0, List.of(1), List.of(), null, Set.of()));
        throwsType(NullPointerException.class, "null modifiers",
            () -> new Star(0, List.of(1), List.of(), Distribution.MIXED, null));
        throwsType(NullPointerException.class, "null color element",
            () -> new Star(0, Arrays.asList(1, null), List.of(), Distribution.MIXED, Set.of()));
        throwsType(NullPointerException.class, "null fade element",
            () -> new Star(0, List.of(1), Arrays.asList((Integer) null), Distribution.MIXED, Set.of()));
        Set<Modifier> withNull = new HashSet<>();
        withNull.add(null);
        throwsType(NullPointerException.class, "null modifier element",
            () -> new Star(0, List.of(1), List.of(), Distribution.MIXED, withNull));
        throwsType(NullPointerException.class, "decode null", () -> Star.decode(null));
    }

    private static void modifierSet() {
        Star a = new Star(0, List.of(1), List.of(), Distribution.MIXED, EnumSet.of(Modifier.TWINKLE, Modifier.TRAIL));
        Star b = new Star(0, List.of(1), List.of(), Distribution.MIXED, new HashSet<>(List.of(Modifier.TRAIL, Modifier.TWINKLE)));
        require(a.equals(b) && Arrays.equals(bytes(a), bytes(b)), "set order irrelevant");
        require(new ArrayList<>(a.modifiers()).equals(List.of(Modifier.TRAIL, Modifier.TWINKLE)), "id order");
        rejects("duplicate modifier on the wire", () -> decodeExact(new byte[] {0, 1, 1, 0, 0, 2, 0, 0}));
        rejects("descending modifiers on the wire", () -> decodeExact(new byte[] {0, 1, 1, 0, 0, 2, 1, 0}));
        rejects("unknown modifier on the wire", () -> decodeExact(new byte[] {0, 1, 1, 0, 0, 1, 26}));
    }

    private static void immutability() {
        List<Integer> colors = new ArrayList<>(List.of(1, 2));
        List<Integer> fades = new ArrayList<>(List.of(3));
        Set<Modifier> mods = EnumSet.of(Modifier.TRAIL);
        Star s = new Star(0, colors, fades, Distribution.MIXED, mods);
        Star copy = new Star(0, List.of(1, 2), List.of(3), Distribution.MIXED, EnumSet.of(Modifier.TRAIL));
        colors.add(5);
        colors.set(0, 9);
        fades.clear();
        mods.add(Modifier.TWINKLE);
        require(s.equals(copy), "inputs mutated after construction do not leak in");
        throwsType(UnsupportedOperationException.class, "colors", () -> s.colors().add(1));
        throwsType(UnsupportedOperationException.class, "fades", () -> s.fades().add(1));
        throwsType(UnsupportedOperationException.class, "modifiers", () -> s.modifiers().add(Modifier.TWINKLE));
        require(!s.colors().equals(List.of(1, 2, 2)) && s.colors().equals(List.of(1, 2)), "order kept");
        require(!new Star(0, List.of(1, 2), List.of(), Distribution.MIXED, Set.of())
            .equals(new Star(0, List.of(2, 1), List.of(), Distribution.MIXED, Set.of())), "color order matters");
    }

    private static void badBytes() {
        byte[] good = bytes(star(3, 2, EnumSet.of(Modifier.TWINKLE)));
        for (int len = 0; len < good.length; len++) {
            byte[] cut = Arrays.copyOf(good, len);
            rejects("truncated to " + len, () -> Star.decode(ByteBuffer.wrap(cut)));
        }
    }

    private static void fuzz() {
        Random r = new Random(0x5EED);
        int accepted = 0;
        for (int i = 0; i < 20_000; i++) {
            byte[] data = new byte[r.nextInt(Star.MAX_ENCODED_SIZE + 4)];
            // Bias towards small values so some inputs are valid.
            for (int k = 0; k < data.length; k++) data[k] = (byte) (r.nextInt(4) == 0 ? r.nextInt(256) : r.nextInt(5));
            accepted += check(data);
        }
        Distribution[] ds = Distribution.values();
        Modifier[] ms = Modifier.values();
        for (int i = 0; i < 20_000; i++) {
            List<Integer> c = new ArrayList<>();
            for (int k = 1 + r.nextInt(Star.MAX_COLORS); k > 0; k--) c.add(r.nextInt(Star.DYES));
            List<Integer> f = new ArrayList<>();
            for (int k = r.nextInt(Star.MAX_FADES + 1); k > 0; k--) f.add(r.nextInt(Star.DYES));
            Set<Modifier> m = EnumSet.noneOf(Modifier.class);
            for (Modifier mod : ms) if (r.nextBoolean() && m.size() < Star.MAX_MODIFIERS) m.add(mod);
            Star s = new Star(r.nextInt(4), c, f, ds[r.nextInt(ds.length)], m);
            byte[] data = bytes(s);
            require(decodeExact(data).equals(s), "valid star round-trips");
            data[r.nextInt(data.length)] = (byte) r.nextInt(256);
            accepted += check(data);
        }
        System.out.println("      fuzz accepted " + accepted + " of 40000 inputs");
    }

    private static int check(byte[] data) {
        Star s;
        try {
            s = decodeExact(data);
        } catch (IllegalArgumentException expected) {
            return 0;
        } catch (Throwable t) {
            throw new AssertionError("decode threw " + t + " for " + Arrays.toString(data));
        }
        require(Arrays.equals(bytes(s), data), "accepted bytes re-encode identically: " + Arrays.toString(data));
        return 1;
    }
}
