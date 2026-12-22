import dev.skybloom.Distribution;
import dev.skybloom.LaunchEvent;
import dev.skybloom.LaunchLimiter;
import dev.skybloom.Modifier;
import dev.skybloom.ParticleEngine;
import dev.skybloom.Shapes;
import dev.skybloom.Star;
import dev.skybloom.StarPalette;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Standalone tests for LaunchEvent and LaunchLimiter (no dependencies).
 *
 * <pre>
 *   javac --release 21 -d out common/*.java LaunchEventTest.java   (plus ParticleEngine's sources)
 *   java -ea -cp out LaunchEventTest
 * </pre>
 * Explicit checks, no {@code assert}; exits 1 on any failure. Coordinates are compared
 * bit-for-bit because the wire format stores raw IEEE 754 doubles, so no tolerance is needed.
 */
public final class LaunchEventTest {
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

    private static void rejects(String what, Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            return;
        } catch (Throwable t) {
            throw new AssertionError(what + ": expected IllegalArgumentException but got " + t);
        }
        throw new AssertionError(what + ": expected IllegalArgumentException but nothing was thrown");
    }

    private static boolean sameBits(double a, double b) {
        return Double.doubleToRawLongBits(a) == Double.doubleToRawLongBits(b);
    }

    public static void main(String[] args) {
        test("effect ids map to the right shapes", LaunchEventTest::shapes);
        test("encode/decode round trip is bit-exact", LaunchEventTest::roundTrip);
        test("wire format is 38 bytes with version and id first", LaunchEventTest::wireLayout);
        test("constructor rejects invalid fields", LaunchEventTest::invalidFields);
        test("boundary values are accepted", LaunchEventTest::boundaries);
        test("decode rejects bad length and version", LaunchEventTest::badFrames);
        test("decode of random bytes only ever throws IllegalArgumentException", LaunchEventTest::fuzz);
        test("timing window against the receiver clock", LaunchEventTest::timing);
        test("v1 golden bytes: legacy encode is unchanged and still decodes", LaunchEventTest::legacyGolden);
        test("v2 golden bytes with a star", LaunchEventTest::v2Golden);
        test("v2 round trip with random stars", LaunchEventTest::v2RoundTrip);
        test("star shape must match the effect; undrawable shapes cannot launch", LaunchEventTest::starRules);
        test("v2 rejects truncation, trailing bytes, oversize and bad presence", LaunchEventTest::v2BadFrames);
        test("v1/v2 fuzz: random frames and mutations only throw IllegalArgumentException", LaunchEventTest::v2Fuzz);
        test("limiter: window, burst and expiry", LaunchEventTest::limiter);
        test("limiter: clock reset and invalid input", LaunchEventTest::limiterEdges);

        System.out.println();
        if (FAILED.isEmpty()) {
            System.out.println("All " + executed + " tests passed.");
        } else {
            System.out.println(FAILED.size() + " of " + executed + " tests FAILED: " + FAILED);
            System.exit(1);
        }
    }

    private static void shapes() {
        require(new LaunchEvent(LaunchEvent.WILLOW, 0, 0, 0, 0, 0).shape() == ParticleEngine.WILLOW, "willow");
        require(new LaunchEvent(LaunchEvent.RING, 0, 0, 0, 0, 0).shape() == ParticleEngine.RING, "ring");
        require(new LaunchEvent(LaunchEvent.PALM, 0, 0, 0, 0, 0).shape() == ParticleEngine.PALM, "palm");
        require(new LaunchEvent(LaunchEvent.PEONY, 0, 0, 0, 0, 0).shape() == ParticleEngine.PEONY, "peony");
        require(LaunchEvent.WILLOW == 0 && LaunchEvent.RING == 1 && LaunchEvent.PALM == 2 && LaunchEvent.PEONY == 3,
            "wire ids are part of the format and must not change");
    }

    private static void roundTrip() {
        Random random = new Random(7);
        for (int i = 0; i < 2_000; i++) {
            LaunchEvent original = new LaunchEvent(random.nextInt(4),
                (random.nextDouble() - 0.5) * 2 * LaunchEvent.MAX_HORIZONTAL,
                (random.nextDouble() - 0.5) * 2 * LaunchEvent.MAX_VERTICAL,
                (random.nextDouble() - 0.5) * 2 * LaunchEvent.MAX_HORIZONTAL,
                random.nextLong() & Long.MAX_VALUE, random.nextInt());
            LaunchEvent copy = LaunchEvent.decode(original.encode());
            require(copy.effect() == original.effect() && sameBits(copy.x(), original.x())
                && sameBits(copy.y(), original.y()) && sameBits(copy.z(), original.z())
                && copy.startTick() == original.startTick() && copy.seed() == original.seed(),
                "round trip changed " + original + " into " + copy);
        }
        LaunchEvent negativeZero = LaunchEvent.decode(new LaunchEvent(0, -0.0, 0.0, -0.0, 0, 0).encode());
        require(sameBits(negativeZero.x(), -0.0) && sameBits(negativeZero.y(), 0.0), "signed zero preserved");
    }

    private static void wireLayout() {
        byte[] bytes = new LaunchEvent(LaunchEvent.PALM, 1, 2, 3, 4, 5).encode();
        require(LaunchEvent.ENCODED_SIZE == 38 && bytes.length == 38, "size " + bytes.length);
        require(bytes[0] == LaunchEvent.VERSION_LEGACY && bytes[1] == LaunchEvent.PALM, "version and effect lead the frame");
        require(LaunchEvent.VERSION == 2 && LaunchEvent.VERSION_LEGACY == 1, "versions");
        require(LaunchEvent.MAX_ENCODED_SIZE == 38 + 1 + Star.MAX_ENCODED_SIZE, "max size " + LaunchEvent.MAX_ENCODED_SIZE);
        require(bytes[37] == 5 && bytes[36] == 0, "seed is big-endian in the last four bytes");
    }

    private static void invalidFields() {
        for (int bad : new int[] {-1, Shapes.COUNT, 255, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
            rejects("effect " + bad, () -> new LaunchEvent(bad, 0, 0, 0, 0, 0));
        }
        for (double bad : new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY,
            LaunchEvent.MAX_HORIZONTAL + 1, -LaunchEvent.MAX_HORIZONTAL - 1, Double.MAX_VALUE}) {
            rejects("x " + bad, () -> new LaunchEvent(0, bad, 0, 0, 0, 0));
            rejects("z " + bad, () -> new LaunchEvent(0, 0, 0, bad, 0, 0));
        }
        for (double bad : new double[] {Double.NaN, Double.POSITIVE_INFINITY, LaunchEvent.MAX_VERTICAL + 1,
            -LaunchEvent.MAX_VERTICAL - 1}) {
            rejects("y " + bad, () -> new LaunchEvent(0, 0, bad, 0, 0, 0));
        }
        rejects("negative start", () -> new LaunchEvent(0, 0, 0, 0, -1, 0));
        rejects("min start", () -> new LaunchEvent(0, 0, 0, 0, Long.MIN_VALUE, 0));
    }

    private static void boundaries() {
        new LaunchEvent(3, LaunchEvent.MAX_HORIZONTAL, LaunchEvent.MAX_VERTICAL, -LaunchEvent.MAX_HORIZONTAL, Long.MAX_VALUE, Integer.MIN_VALUE);
        new LaunchEvent(0, -LaunchEvent.MAX_HORIZONTAL, -LaunchEvent.MAX_VERTICAL, LaunchEvent.MAX_HORIZONTAL, 0, Integer.MAX_VALUE);
    }

    private static void badFrames() {
        byte[] good = new LaunchEvent(1, 1, 2, 3, 4, 5).encode();
        for (int length : new int[] {0, 1, 37, 39, 76, 1000}) {
            byte[] bad = new byte[length];
            System.arraycopy(good, 0, bad, 0, Math.min(length, good.length));
            rejects("length " + length, () -> LaunchEvent.decode(bad));
        }
        for (int version : new int[] {0, 2, 3, 255}) { // 2 needs a star after the 38 bytes
            byte[] bad = good.clone();
            bad[0] = (byte) version;
            rejects("version " + version, () -> LaunchEvent.decode(bad));
        }
        byte[] unknown = good.clone();
        unknown[1] = (byte) 200;
        rejects("effect 200", () -> LaunchEvent.decode(unknown));
        byte[] nan = good.clone();
        for (int i = 2; i < 10; i++) {
            nan[i] = (byte) 0xFF; // x becomes NaN
        }
        rejects("NaN x", () -> LaunchEvent.decode(nan));
        try {
            LaunchEvent.decode(null);
            throw new AssertionError("null data should throw");
        } catch (NullPointerException expected) {
            // fine: null is a programming error, not a malformed packet
        }
    }

    private static void fuzz() {
        Random random = new Random(99);
        int accepted = 0;
        for (int i = 0; i < 200_000; i++) {
            byte[] data = new byte[random.nextInt(4) == 0 ? random.nextInt(80) : LaunchEvent.ENCODED_SIZE];
            random.nextBytes(data);
            if (data.length > 0 && random.nextBoolean()) {
                data[0] = LaunchEvent.VERSION_LEGACY;
            }
            if (data.length > 1 && random.nextBoolean()) {
                data[1] = (byte) random.nextInt(4);
            }
            try {
                LaunchEvent event = LaunchEvent.decode(data);
                accepted++;
                require(LaunchEvent.decode(event.encode()).equals(event), "accepted frame must re-encode identically");
            } catch (IllegalArgumentException expected) {
                // malformed input is rejected, which is the point
            }
        }
        System.out.println("      frames accepted out of 200000 random ones: " + accepted);
    }

    /** PALM at (1, 2, 3), tick 4, seed 5, exactly as version 1 wrote it before stars existed. */
    private static final String LEGACY_PALM =
        "0102" + "3ff0000000000000" + "4000000000000000" + "4008000000000000" + "0000000000000004" + "00000005";

    private static void legacyGolden() {
        byte[] golden = HexFormat.of().parseHex(LEGACY_PALM);
        LaunchEvent event = new LaunchEvent(LaunchEvent.PALM, 1, 2, 3, 4, 5);
        require(event.star() == null, "6-arg constructor has no star");
        require(event.equals(new LaunchEvent(LaunchEvent.PALM, 1, 2, 3, 4, 5, null)), "same as explicit null star");
        require(Arrays.equals(event.encode(), golden), "legacy encode changed: " + HexFormat.of().formatHex(event.encode()));
        require(event.encodedSize() == LaunchEvent.ENCODED_SIZE, "legacy size");
        require(LaunchEvent.decode(golden).equals(event), "v1 golden bytes decode");
    }

    private static final Star GOLD_WILLOW = new Star(Shapes.WILLOW, List.of(4, 1), List.of(14),
        Distribution.GRADIENT, EnumSet.of(Modifier.TRAIL, Modifier.TWINKLE));

    private static void v2Golden() {
        LaunchEvent event = new LaunchEvent(Shapes.WILLOW, 1, 2, 3, 4, 5, GOLD_WILLOW);
        String expected = "0200" + LEGACY_PALM.substring(4)
            + "01"                       // star present
            + "00" + "02" + "0401" + "01" + "0e" + "02" + "02" + "0001"; // the star
        byte[] bytes = event.encode();
        require(HexFormat.of().formatHex(bytes).equals(expected), "v2 bytes " + HexFormat.of().formatHex(bytes));
        require(bytes.length == event.encodedSize() && bytes.length == 38 + 1 + GOLD_WILLOW.encodedSize(), "v2 size");
        require(LaunchEvent.decode(bytes).equals(event), "v2 golden decodes");
        StarPalette palette = StarPalette.of(event.star());
        require(Arrays.equals(palette.colorIds(), new int[] {4, 1}) && Arrays.equals(palette.fadeIds(), new int[] {14})
            && palette.distribution() == Distribution.GRADIENT
            && palette.modifiers().equals(EnumSet.of(Modifier.TRAIL, Modifier.TWINKLE)), "StarPalette.of copies the star");
        rejects("StarPalette.of(null)", () -> StarPalette.of(null));
    }

    static Star randomStar(Random random, int shape) {
        List<Integer> colors = new ArrayList<>();
        for (int i = 1 + random.nextInt(Star.MAX_COLORS); i > 0; i--) colors.add(random.nextInt(Star.DYES));
        List<Integer> fades = new ArrayList<>();
        for (int i = random.nextInt(Star.MAX_FADES + 1); i > 0; i--) fades.add(random.nextInt(Star.DYES));
        Set<Modifier> mods = EnumSet.noneOf(Modifier.class);
        for (Modifier m : Modifier.values()) {
            if (random.nextBoolean() && mods.size() < Star.MAX_MODIFIERS) mods.add(m);
        }
        Distribution[] ds = Distribution.values();
        return new Star(shape, colors, fades, ds[random.nextInt(ds.length)], mods);
    }

    private static int randomDrawable(Random random) {
        while (true) {
            int id = random.nextInt(Shapes.COUNT);
            if (Shapes.isDrawable(id)) return id;
        }
    }

    private static LaunchEvent randomEvent(Random random, boolean withStar) {
        int effect = randomDrawable(random);
        return new LaunchEvent(effect,
            (random.nextDouble() - 0.5) * 2 * LaunchEvent.MAX_HORIZONTAL,
            (random.nextDouble() - 0.5) * 2 * LaunchEvent.MAX_VERTICAL,
            (random.nextDouble() - 0.5) * 2 * LaunchEvent.MAX_HORIZONTAL,
            random.nextLong() & Long.MAX_VALUE, random.nextInt(),
            withStar ? randomStar(random, effect) : null);
    }

    private static void v2RoundTrip() {
        Random random = new Random(11);
        int largest = 0;
        for (int i = 0; i < 5_000; i++) {
            LaunchEvent original = randomEvent(random, true);
            byte[] bytes = original.encode();
            require(bytes[0] == LaunchEvent.VERSION && bytes.length == original.encodedSize(), "v2 frame");
            require(bytes.length <= LaunchEvent.MAX_ENCODED_SIZE, "within max size");
            largest = Math.max(largest, bytes.length);
            LaunchEvent copy = LaunchEvent.decode(bytes);
            require(copy.equals(original) && sameBits(copy.x(), original.x()) && sameBits(copy.z(), original.z()),
                "round trip changed " + original + " into " + copy);
            require(Arrays.equals(copy.encode(), bytes), "re-encode is identical");
        }
        Star max = new Star(Shapes.PEONY, List.of(1, 2, 3, 4), List.of(5, 6, 7, 8), Distribution.MIXED,
            EnumSet.of(Modifier.TRAIL, Modifier.TWINKLE, Modifier.AMETHYST_CHIME));
        int maxFrame = new LaunchEvent(Shapes.PEONY, 0, 0, 0, 0, 0, max).encode().length;
        require(maxFrame <= LaunchEvent.MAX_ENCODED_SIZE, "largest real frame " + maxFrame);
        require(maxFrame <= 64, "stars from before letters fit the first version's 64-byte transport cap");
    }

    private static void starRules() {
        Star ring = new Star(Shapes.RING, List.of(0), List.of(), Distribution.MIXED, Set.of());
        rejects("star shape mismatch", () -> new LaunchEvent(Shapes.PEONY, 0, 0, 0, 0, 0, ring));
        new LaunchEvent(Shapes.RING, 0, 0, 0, 0, 0, ring);
        // Mismatch on the wire: patch the effect byte of a valid ring frame to peony.
        byte[] bytes = new LaunchEvent(Shapes.RING, 0, 0, 0, 0, 0, ring).encode();
        bytes[1] = (byte) Shapes.PEONY;
        rejects("decoded star shape mismatch", () -> LaunchEvent.decode(bytes));
        // Star shape patched instead (byte 39 is the star's shape).
        byte[] bytes2 = new LaunchEvent(Shapes.RING, 0, 0, 0, 0, 0, ring).encode();
        bytes2[LaunchEvent.ENCODED_SIZE + 1] = (byte) Shapes.WILLOW;
        rejects("decoded star shape mismatch 2", () -> LaunchEvent.decode(bytes2));
        // A star may name any known shape, but an event needs a drawable one.
        for (int id = 0; id < Shapes.COUNT; id++) {
            Star star = new Star(id, List.of(0), List.of(), Distribution.MIXED, Set.of());
            int shape = id;
            if (Shapes.isDrawable(id)) {
                new LaunchEvent(id, 0, 0, 0, 0, 0, star);
            } else {
                rejects("undrawable " + id, () -> new LaunchEvent(shape, 0, 0, 0, 0, 0, star));
                byte[] frame = new LaunchEvent(Shapes.WILLOW, 0, 0, 0, 0, 0,
                    new Star(Shapes.WILLOW, List.of(0), List.of(), Distribution.MIXED, Set.of())).encode();
                frame[1] = (byte) id;
                frame[LaunchEvent.ENCODED_SIZE + 1] = (byte) id;
                rejects("undrawable frame " + id, () -> LaunchEvent.decode(frame));
            }
        }
    }

    private static void v2BadFrames() {
        byte[] good = new LaunchEvent(Shapes.WILLOW, 1, 2, 3, 4, 5, GOLD_WILLOW).encode();
        for (int length = 0; length < good.length; length++) {
            byte[] cut = Arrays.copyOf(good, length);
            rejects("truncated to " + length, () -> LaunchEvent.decode(cut));
        }
        for (int extra = 1; extra <= 20; extra++) {
            byte[] longer = Arrays.copyOf(good, good.length + extra);
            rejects("trailing " + extra, () -> LaunchEvent.decode(longer));
        }
        rejects("oversize", () -> LaunchEvent.decode(new byte[LaunchEvent.MAX_ENCODED_SIZE + 1]));
        rejects("huge", () -> LaunchEvent.decode(new byte[100_000]));
        byte[] legacyLong = Arrays.copyOf(new LaunchEvent(1, 1, 2, 3, 4, 5).encode(), good.length);
        rejects("v1 with a star tail", () -> LaunchEvent.decode(legacyLong));
        for (int present : new int[] {0, 2, 255}) {
            byte[] bad = good.clone();
            bad[LaunchEvent.ENCODED_SIZE] = (byte) present;
            rejects("presence " + present, () -> LaunchEvent.decode(bad));
        }
        // A v2 frame with presence 0 and nothing else is not canonical: it is written as v1.
        byte[] absent = Arrays.copyOf(good, LaunchEvent.ENCODED_SIZE + 1);
        absent[LaunchEvent.ENCODED_SIZE] = 0;
        rejects("v2 without star", () -> LaunchEvent.decode(absent));
        byte[] v2Bare = Arrays.copyOf(good, LaunchEvent.ENCODED_SIZE);
        rejects("v2 without presence byte", () -> LaunchEvent.decode(v2Bare));
    }

    private static void check(byte[] data, int[] accepted) {
        LaunchEvent event;
        try {
            event = LaunchEvent.decode(data);
        } catch (IllegalArgumentException expected) {
            return;
        }
        accepted[0]++;
        byte[] again = event.encode();
        require(Arrays.equals(again, data), "accepted frame must re-encode identically: " + HexFormat.of().formatHex(data));
        require(LaunchEvent.decode(again).equals(event), "and decode to the same event");
    }

    private static void v2Fuzz() {
        Random random = new Random(2026);
        int[] accepted = {0};
        // 20000 random arrays, nudged toward plausible headers so many get deep into the parser.
        for (int i = 0; i < 20_000; i++) {
            byte[] data = new byte[random.nextInt(LaunchEvent.MAX_ENCODED_SIZE + 10)];
            random.nextBytes(data);
            int effect = random.nextInt(Shapes.COUNT + 1);
            if (data.length > 0 && random.nextInt(4) != 0) data[0] = (byte) (1 + random.nextInt(2));
            if (data.length > 1 && random.nextBoolean()) data[1] = (byte) effect;
            if (data.length > 2) { // keep coordinates and tick sane half of the time
                if (random.nextBoolean()) Arrays.fill(data, 2, Math.min(data.length, 34), (byte) 0);
            }
            if (data.length > LaunchEvent.ENCODED_SIZE && random.nextBoolean()) data[LaunchEvent.ENCODED_SIZE] = 1;
            if (data.length > LaunchEvent.ENCODED_SIZE + 1 && random.nextBoolean()) data[LaunchEvent.ENCODED_SIZE + 1] = (byte) effect;
            if (data.length > LaunchEvent.ENCODED_SIZE + 2 && random.nextBoolean()) {
                data[LaunchEvent.ENCODED_SIZE + 2] = (byte) random.nextInt(Star.MAX_COLORS + 2);
            }
            check(data, accepted);
        }
        int randomAccepted = accepted[0];
        // 20000 mutations of valid v1 and v2 frames: byte flips, truncation and extension.
        for (int i = 0; i < 20_000; i++) {
            byte[] data = randomEvent(random, random.nextInt(3) != 0).encode();
            switch (random.nextInt(4)) {
                case 0 -> data[random.nextInt(data.length)] ^= (byte) (1 << random.nextInt(8));
                case 1 -> data[random.nextInt(data.length)] = (byte) random.nextInt(256);
                case 2 -> data = Arrays.copyOf(data, random.nextInt(data.length + 1));
                default -> {
                    int old = data.length;
                    data = Arrays.copyOf(data, old + 1 + random.nextInt(4));
                    for (int k = old; k < data.length; k++) data[k] = (byte) random.nextInt(256);
                }
            }
            check(data, accepted);
        }
        System.out.println("      accepted: " + randomAccepted + " of 20000 random, "
            + (accepted[0] - randomAccepted) + " of 20000 mutated");
    }

    private static void timing() {
        LaunchEvent event = new LaunchEvent(0, 0, 0, 0, 1000, 0);
        require(event.isSchedulable(1000), "starting now");
        require(event.isSchedulable(900), "starting in 100");
        require(event.isSchedulable(800), "exactly at the maximum delay");
        require(!event.isSchedulable(799), "one tick beyond the maximum delay");
        require(event.isSchedulable(1001), "one tick late");
        require(event.isSchedulable(1006), "exactly at the late limit");
        require(!event.isSchedulable(1007), "too late");
        require(!event.isSchedulable(Long.MAX_VALUE), "far past without overflow");
        require(new LaunchEvent(0, 0, 0, 0, Long.MAX_VALUE, 0).isSchedulable(Long.MAX_VALUE), "no overflow at the top");
        require(!new LaunchEvent(0, 0, 0, 0, Long.MAX_VALUE, 0).isSchedulable(0), "far future rejected without overflow");
        rejects("negative now", () -> event.isSchedulable(-1));
    }

    private static void limiter() {
        LaunchLimiter limiter = new LaunchLimiter(3, 10);
        require(limiter.tryAcquire(0) && limiter.tryAcquire(0) && limiter.tryAcquire(0), "burst of three allowed");
        require(!limiter.tryAcquire(0), "fourth in the same tick refused");
        require(!limiter.tryAcquire(9), "still inside the window at tick 9");
        require(limiter.tryAcquire(10), "window of 10 ticks has passed at tick 10");
        require(limiter.tryAcquire(10) && limiter.tryAcquire(10), "all three slots freed together");
        require(!limiter.tryAcquire(10), "full again");
        // Sliding behaviour: spaced launches free one slot at a time.
        LaunchLimiter spaced = new LaunchLimiter(2, 10);
        require(spaced.tryAcquire(0) && spaced.tryAcquire(5), "two spaced launches");
        require(!spaced.tryAcquire(9), "full");
        require(spaced.tryAcquire(10), "the tick-0 launch has expired");
        require(!spaced.tryAcquire(14), "tick-5 launch still counts");
        require(spaced.tryAcquire(15), "tick-5 launch has expired");
        // A refusal must not consume a slot.
        LaunchLimiter one = new LaunchLimiter(1, 5);
        require(one.tryAcquire(0), "first");
        for (int i = 0; i < 100; i++) {
            require(!one.tryAcquire(1 + i % 4), "refused inside the window");
        }
        require(one.tryAcquire(5), "refusals did not extend the window");
    }

    private static void limiterEdges() {
        LaunchLimiter limiter = new LaunchLimiter(1, 100);
        require(limiter.tryAcquire(5000), "first");
        require(!limiter.tryAcquire(5001), "limited");
        require(limiter.tryAcquire(10), "clock moved backwards: history discarded");
        rejects("negative tick", () -> limiter.tryAcquire(-1));
        rejects("zero max", () -> new LaunchLimiter(0, 10));
        rejects("zero window", () -> new LaunchLimiter(1, 0));
        rejects("negative window", () -> new LaunchLimiter(1, -1));
        LaunchLimiter huge = new LaunchLimiter(2, Integer.MAX_VALUE);
        require(huge.tryAcquire(Long.MAX_VALUE - 1) && huge.tryAcquire(Long.MAX_VALUE), "no overflow near Long.MAX_VALUE");
        require(!huge.tryAcquire(Long.MAX_VALUE), "full");
    }

    private LaunchEventTest() {
    }
}
