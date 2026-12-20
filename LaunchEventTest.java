import dev.skybloom.LaunchEvent;
import dev.skybloom.LaunchLimiter;
import dev.skybloom.ParticleEngine;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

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
        require(bytes[0] == LaunchEvent.VERSION && bytes[1] == LaunchEvent.PALM, "version and effect lead the frame");
        require(bytes[37] == 5 && bytes[36] == 0, "seed is big-endian in the last four bytes");
    }

    private static void invalidFields() {
        for (int bad : new int[] {-1, 4, 255, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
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
        for (int version : new int[] {0, 2, 255}) {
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
                data[0] = LaunchEvent.VERSION;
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

    private static void timing() {
        LaunchEvent event = new LaunchEvent(0, 0, 0, 0, 1000, 0);
        require(event.isSchedulable(1000), "starting now");
        require(event.isSchedulable(900), "starting in 100");
        require(event.isSchedulable(800), "exactly at the maximum delay");
        require(!event.isSchedulable(799), "one tick beyond the maximum delay");
        require(!event.isSchedulable(1001), "already in the past");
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
