import dev.skybloom.Distribution;
import dev.skybloom.LaunchEvent;
import dev.skybloom.Modifier;
import dev.skybloom.Rocket;
import dev.skybloom.Star;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Standalone tests for Rocket (no dependencies).
 *
 * <pre>
 *   javac --release 21 -d out common/*.java RocketTest.java
 *   java -ea -cp out RocketTest
 * </pre>
 * Explicit checks, no {@code assert}; exits 1 on any failure.
 */
public final class RocketTest {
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

    private static final Star WHITE_RING = new Star(LaunchEvent.RING, List.of(0), List.of(), Distribution.MIXED, Set.of());
    private static final Star BLUE_PEONY = new Star(LaunchEvent.PEONY, List.of(11, 3), List.of(), Distribution.GRADIENT, Set.of());
    private static final Star GOLD_WILLOW = new Star(LaunchEvent.WILLOW, List.of(4, 1), List.of(14),
        Distribution.MIXED, EnumSet.of(Modifier.TRAIL, Modifier.TWINKLE));
    /** Largest possible star (all limits at max). */
    private static final Star BIG = new Star(LaunchEvent.PALM, List.of(1, 2, 3, 4), List.of(5, 6, 7, 8),
        Distribution.ALTERNATING, EnumSet.allOf(Modifier.class));

    private static List<Star> stars(int n) {
        List<Star> l = new ArrayList<>();
        for (int i = 0; i < n; i++) l.add(WHITE_RING);
        return l;
    }

    public static void main(String[] args) {
        test("design example round-trips and is equal", RocketTest::roundTrip);
        test("wire layout is exact", RocketTest::wireLayout);
        test("flight limits", RocketTest::flight);
        test("stage and star limits", RocketTest::stageLimits);
        test("single() is the crafting-table shape", RocketTest::single);
        test("nulls throw NullPointerException", RocketTest::nulls);
        test("instances are immutable", RocketTest::immutability);
        test("decode rejects bad version, truncation, trailing and oversize", RocketTest::badFrames);
        test("MAX_ENCODED_SIZE matches the limits", RocketTest::maxSize);
        test("fuzz: decode only throws IAE, accepted bytes re-encode identically", RocketTest::fuzz);

        System.out.println();
        if (FAILED.isEmpty()) {
            System.out.println("All " + executed + " tests passed.");
        } else {
            System.out.println(FAILED.size() + " of " + executed + " tests FAILED: " + FAILED);
            System.exit(1);
        }
    }

    private static void roundTrip() {
        // Two white rings together, then a blue peony, last a golden willow.
        Rocket r = new Rocket(2, List.of(List.of(WHITE_RING, WHITE_RING), List.of(BLUE_PEONY), List.of(GOLD_WILLOW)));
        Rocket back = Rocket.decode(r.encode());
        require(r.equals(back) && r.hashCode() == back.hashCode(), "equal after round trip");
        require(Arrays.equals(r.encode(), back.encode()), "re-encode identical");
        require(r.totalStars() == 4, "totalStars");
        Rocket plain = new Rocket(1, List.of());
        require(plain.equals(Rocket.decode(plain.encode())) && plain.totalStars() == 0, "plain rocket");
        require(Rocket.STAGE_GAP_TICKS == 10, "stage gap");
    }

    private static void wireLayout() {
        require(Arrays.equals(new Rocket(3, List.of()).encode(), new byte[] {1, 3, 0}), "plain layout");
        Rocket r = new Rocket(1, List.of(List.of(WHITE_RING)));
        // version, flight, stages, starCount, star{shape 1, 1 color: 0, 0 fades, mixed, 0 mods}
        require(Arrays.equals(r.encode(), new byte[] {1, 1, 1, 1, 1, 1, 0, 0, 0, 0}), "layout " + Arrays.toString(r.encode()));
    }

    private static void flight() {
        rejects("flight 0", () -> new Rocket(0, List.of()));
        new Rocket(1, List.of());
        new Rocket(Rocket.MAX_FLIGHT, List.of());
        rejects("flight max+1", () -> new Rocket(Rocket.MAX_FLIGHT + 1, List.of()));
        rejects("flight -1", () -> new Rocket(-1, List.of()));
        rejects("flight 0 on the wire", () -> Rocket.decode(new byte[] {1, 0, 0}));
        rejects("flight 4 on the wire", () -> Rocket.decode(new byte[] {1, 4, 0}));
    }

    private static void stageLimits() {
        for (int n = 0; n <= Rocket.MAX_STAGES; n++) {
            List<List<Star>> stages = new ArrayList<>();
            for (int i = 0; i < n; i++) stages.add(List.of(WHITE_RING));
            require(new Rocket(1, stages).stages().size() == n, "stages " + n);
        }
        List<List<Star>> tooMany = new ArrayList<>();
        for (int i = 0; i <= Rocket.MAX_STAGES; i++) tooMany.add(List.of(WHITE_RING));
        rejects("max+1 stages", () -> new Rocket(1, tooMany));
        rejects("empty stage", () -> new Rocket(1, List.of(List.of())));
        rejects("empty middle stage", () -> new Rocket(1, List.of(List.of(WHITE_RING), List.of(), List.of(WHITE_RING))));
        new Rocket(1, List.of(stars(1)));
        new Rocket(1, List.of(stars(Rocket.MAX_STARS_PER_STAGE)));
        rejects("max+1 stars in a stage", () -> new Rocket(1, List.of(stars(Rocket.MAX_STARS_PER_STAGE + 1))));
        rejects("4 stages on the wire", () -> Rocket.decode(new byte[] {1, 1, 4}));
        rejects("0-star stage on the wire", () -> Rocket.decode(new byte[] {1, 1, 1, 0}));
        rejects("4-star stage on the wire", () -> Rocket.decode(new byte[] {1, 1, 1, 4}));
        Rocket full = new Rocket(3, List.of(stars(3), stars(3), stars(3)));
        require(full.totalStars() == 9 && full.equals(Rocket.decode(full.encode())), "full rocket");
    }

    private static void single() {
        require(Rocket.single(1, List.of()).equals(new Rocket(1, List.of())), "no stars -> plain");
        require(Rocket.single(2, List.of(BLUE_PEONY)).equals(new Rocket(2, List.of(List.of(BLUE_PEONY)))), "one star");
        Rocket three = Rocket.single(3, List.of(WHITE_RING, BLUE_PEONY, GOLD_WILLOW));
        require(three.stages().size() == 1 && three.totalStars() == 3, "three stars, one stage");
        rejects("four stars", () -> Rocket.single(1, stars(4)));
        rejects("bad flight", () -> Rocket.single(0, List.of()));
    }

    private static void nulls() {
        throwsType(NullPointerException.class, "null stages", () -> new Rocket(1, null));
        throwsType(NullPointerException.class, "null stage", () -> new Rocket(1, Arrays.asList((List<Star>) null)));
        throwsType(NullPointerException.class, "null star", () -> new Rocket(1, List.of(Arrays.asList(WHITE_RING, null))));
        throwsType(NullPointerException.class, "single null", () -> Rocket.single(1, null));
        throwsType(NullPointerException.class, "decode null", () -> Rocket.decode(null));
    }

    private static void immutability() {
        List<Star> stage = new ArrayList<>(List.of(WHITE_RING));
        List<List<Star>> stages = new ArrayList<>();
        stages.add(stage);
        Rocket r = new Rocket(1, stages);
        stage.add(BLUE_PEONY);
        stages.add(List.of(GOLD_WILLOW));
        require(r.equals(new Rocket(1, List.of(List.of(WHITE_RING)))), "inputs mutated after construction do not leak in");
        throwsType(UnsupportedOperationException.class, "outer", () -> r.stages().add(List.of(WHITE_RING)));
        throwsType(UnsupportedOperationException.class, "inner", () -> r.stages().get(0).add(WHITE_RING));
        List<Star> single = new ArrayList<>(List.of(WHITE_RING));
        Rocket s = Rocket.single(1, single);
        single.add(BLUE_PEONY);
        require(s.totalStars() == 1, "single copies its input");
    }

    private static void badFrames() {
        byte[] good = new Rocket(2, List.of(List.of(WHITE_RING, BLUE_PEONY), List.of(GOLD_WILLOW))).encode();
        for (int v : new int[] {0, 2, 255}) {
            byte[] bad = good.clone();
            bad[0] = (byte) v;
            rejects("version " + v, () -> Rocket.decode(bad));
        }
        for (int len = 0; len < good.length; len++) {
            byte[] cut = Arrays.copyOf(good, len);
            rejects("truncated to " + len, () -> Rocket.decode(cut));
        }
        byte[] trailing = Arrays.copyOf(good, good.length + 1);
        rejects("one trailing byte", () -> Rocket.decode(trailing));
        rejects("oversize", () -> Rocket.decode(new byte[Rocket.MAX_ENCODED_SIZE + 1]));
        rejects("empty", () -> Rocket.decode(new byte[0]));
    }

    private static void maxSize() {
        List<Star> three = List.of(BIG, BIG, BIG);
        Rocket max = new Rocket(3, List.of(three, three, three));
        // Only Modifier.values().length modifiers exist today, fewer than MAX_MODIFIERS, so the
        // largest buildable star is that many bytes short of Star.MAX_ENCODED_SIZE.
        int missing = Star.MAX_MODIFIERS - Modifier.values().length;
        require(BIG.encodedSize() == Star.MAX_ENCODED_SIZE - missing, "BIG is the largest buildable star");
        int stars = Rocket.MAX_STAGES * Rocket.MAX_STARS_PER_STAGE;
        require(max.encode().length == Rocket.MAX_ENCODED_SIZE - stars * missing, "max rocket size");
        require(max.encode().length <= Rocket.MAX_ENCODED_SIZE, "within MAX_ENCODED_SIZE");
        require(Rocket.MAX_ENCODED_SIZE == 150, "MAX_ENCODED_SIZE == 150");
        require(max.equals(Rocket.decode(max.encode())), "max round trip");
    }

    private static Rocket randomRocket(Random r) {
        Distribution[] ds = Distribution.values();
        List<List<Star>> stages = new ArrayList<>();
        for (int s = r.nextInt(Rocket.MAX_STAGES + 1); s > 0; s--) {
            List<Star> stage = new ArrayList<>();
            for (int k = 1 + r.nextInt(Rocket.MAX_STARS_PER_STAGE); k > 0; k--) {
                List<Integer> c = new ArrayList<>();
                for (int n = 1 + r.nextInt(Star.MAX_COLORS); n > 0; n--) c.add(r.nextInt(Star.DYES));
                List<Integer> f = new ArrayList<>();
                for (int n = r.nextInt(Star.MAX_FADES + 1); n > 0; n--) f.add(r.nextInt(Star.DYES));
                Set<Modifier> m = EnumSet.noneOf(Modifier.class);
                for (Modifier mod : Modifier.values()) if (r.nextBoolean()) m.add(mod);
                stage.add(new Star(r.nextInt(4), c, f, ds[r.nextInt(ds.length)], m));
            }
            stages.add(stage);
        }
        return new Rocket(1 + r.nextInt(Rocket.MAX_FLIGHT), stages);
    }

    private static void fuzz() {
        Random r = new Random(0xF1AE);
        int accepted = 0;
        for (int i = 0; i < 20_000; i++) {
            byte[] data = new byte[r.nextInt(Rocket.MAX_ENCODED_SIZE + 8)];
            for (int k = 0; k < data.length; k++) data[k] = (byte) (r.nextInt(4) == 0 ? r.nextInt(256) : r.nextInt(4));
            if (data.length > 0 && r.nextBoolean()) data[0] = 1; // valid version half the time
            accepted += check(data);
        }
        for (int i = 0; i < 20_000; i++) {
            Rocket valid = randomRocket(r);
            byte[] data = valid.encode();
            require(Rocket.decode(data).equals(valid), "valid rocket round-trips");
            data[r.nextInt(data.length)] = (byte) r.nextInt(256);
            accepted += check(data);
        }
        System.out.println("      fuzz accepted " + accepted + " of 40000 inputs");
    }

    private static int check(byte[] data) {
        Rocket rocket;
        try {
            rocket = Rocket.decode(data);
        } catch (IllegalArgumentException expected) {
            return 0;
        } catch (Throwable t) {
            throw new AssertionError("decode threw " + t + " for " + Arrays.toString(data));
        }
        require(Arrays.equals(rocket.encode(), data), "accepted bytes re-encode identically: " + Arrays.toString(data));
        return 1;
    }
}
