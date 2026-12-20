import dev.skybloom.BurstQueue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Standalone tests for {@link BurstQueue} (no dependencies, no JUnit).
 *
 * <pre>
 *   javac --release 21 -d out common/BurstQueue.java BurstQueueTest.java
 *   java -cp out BurstQueueTest
 * </pre>
 * Checks are explicit (no {@code assert}), so they run with or without {@code -ea}. The process
 * exits with status 1 if any test fails.
 *
 * <p>Ages are {@code (tick - start) + partial}, computed from small exact binary fractions in these
 * tests (0.0, 0.25, 0.5), so they are compared with {@code ==} and need no tolerance.
 */
public final class BurstQueueTest {

    private record Seen(String effect, double x, double y, double z, double age) { }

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

    private static List<Seen> visit(BurstQueue q, long tick, double partial) {
        List<Seen> seen = new ArrayList<>();
        q.visit(tick, partial, (e, x, y, z, age) -> seen.add(new Seen(e, x, y, z, age)));
        return seen;
    }

    private static List<String> names(List<Seen> seen) {
        return seen.stream().map(Seen::effect).toList();
    }

    private static <T extends Throwable> void expectThrows(Class<T> type, String what, Runnable action) {
        try {
            action.run();
        } catch (Throwable t) {
            require(type.isInstance(t), what + ": expected " + type.getSimpleName() + " but got " + t);
            return;
        }
        throw new AssertionError(what + ": expected " + type.getSimpleName() + " but nothing was thrown");
    }

    public static void main(String[] args) {
        test("construction and empty queue", BurstQueueTest::construction);
        test("overlap: concurrent bursts are all visited in insertion order", BurstQueueTest::overlap);
        test("overlap: same effect twice at different positions", BurstQueueTest::sameEffectTwice);
        test("overlap: future bursts are kept but not visited", BurstQueueTest::futureBursts);
        test("expiry: boundary ticks and partial age", BurstQueueTest::expiryBoundary);
        test("expiry: evicted only on visit, order preserved", BurstQueueTest::expiryOnVisitOnly);
        test("expiry: eviction frees capacity", BurstQueueTest::expiryFreesCapacity);
        test("overflow: newest is rejected, existing kept", BurstQueueTest::overflowRejectsNewest);
        test("reset: clear empties and queue is reusable", BurstQueueTest::reset);
        test("invalid inputs: constructor", BurstQueueTest::invalidConstructor);
        test("invalid inputs: add (queue unchanged)", BurstQueueTest::invalidAdd);
        test("invalid inputs: visit (nothing evicted)", BurstQueueTest::invalidVisit);
        test("visitor cannot re-enter the queue", BurstQueueTest::reentrancy);
        test("visitor exception leaves queue consistent", BurstQueueTest::visitorException);
        test("extreme values: no overflow near Long.MAX_VALUE", BurstQueueTest::extremes);
        test("randomised comparison against a simple model", BurstQueueTest::randomised);

        System.out.println();
        if (FAILED.isEmpty()) {
            System.out.println("All " + executed + " tests passed.");
        } else {
            System.out.println(FAILED.size() + " of " + executed + " tests FAILED: " + FAILED);
            System.exit(1);
        }
    }

    private static void construction() {
        BurstQueue q = new BurstQueue(3);
        require(q.size() == 0, "new queue should be empty");
        require(visit(q, 0, 0.0).isEmpty(), "empty queue must not call the visitor");
        new BurstQueue(1);
        new BurstQueue(BurstQueue.MAX_CAPACITY);
    }

    private static void overlap() {
        BurstQueue q = new BurstQueue(4);
        require(q.add("peony", 1, 2, 3, 10, 20), "add 1");
        require(q.add("palm", 4, 5, 6, 15, 10), "add 2");
        require(q.add("willow", -7, -8, -9, 12, 30), "add 3");
        require(q.size() == 3, "size after three adds: " + q.size());

        List<Seen> seen = visit(q, 16, 0.25);
        require(names(seen).equals(List.of("peony", "palm", "willow")), "order/overlap: " + names(seen));
        require(seen.get(0).equals(new Seen("peony", 1, 2, 3, 6.25)), "peony: " + seen.get(0));
        require(seen.get(1).equals(new Seen("palm", 4, 5, 6, 1.25)), "palm: " + seen.get(1));
        require(seen.get(2).equals(new Seen("willow", -7, -8, -9, 4.25)), "willow: " + seen.get(2));
        require(q.size() == 3, "visiting running bursts must not remove them");

        // Visiting again is idempotent and the ages advance with the tick.
        seen = visit(q, 17, 0.5);
        require(seen.get(0).age() == 7.5 && seen.get(1).age() == 2.5 && seen.get(2).age() == 5.5, "ages: " + seen);
    }

    private static void sameEffectTwice() {
        BurstQueue q = new BurstQueue(2);
        q.add("peony", 0, 0, 0, 0, 5);
        q.add("peony", 10, 20, 30, 2, 5);
        List<Seen> seen = visit(q, 3, 0.0);
        require(seen.size() == 2, "both bursts should run: " + seen);
        require(seen.get(0).x() == 0 && seen.get(1).x() == 10, "positions kept apart: " + seen);
        require(seen.get(0).age() == 3.0 && seen.get(1).age() == 1.0, "independent ages: " + seen);
    }

    private static void futureBursts() {
        BurstQueue q = new BurstQueue(3);
        q.add("later", 0, 0, 0, 100, 10);
        q.add("now", 0, 0, 0, 5, 10);
        require(names(visit(q, 5, 0.0)).equals(List.of("now")), "future burst must not be visited yet");
        require(q.size() == 2, "future burst must be kept");
        require(names(visit(q, 99, 0.5)).equals(List.of()), "nothing running at 99 (now expired, later not started)");
        require(q.size() == 1, "expired 'now' evicted, 'later' kept: " + q.size());
        List<Seen> seen = visit(q, 100, 0.0);
        require(names(seen).equals(List.of("later")) && seen.get(0).age() == 0.0, "later starts with age 0: " + seen);
    }

    private static void expiryBoundary() {
        BurstQueue q = new BurstQueue(1);
        q.add("a", 0, 0, 0, 10, 5); // runs ticks 10..14
        require(visit(q, 10, 0.0).get(0).age() == 0.0, "age 0 on the start tick");
        List<Seen> last = visit(q, 14, 0.5);
        require(last.size() == 1 && last.get(0).age() == 4.5, "still running on the last tick: " + last);
        require(last.get(0).age() < 5, "age must stay below the duration");
        require(q.size() == 1, "not evicted while running");
        require(visit(q, 15, 0.0).isEmpty(), "expired at start + duration");
        require(q.size() == 0, "evicted on that visit");
    }

    private static void expiryOnVisitOnly() {
        BurstQueue q = new BurstQueue(5);
        q.add("a", 0, 0, 0, 0, 2);   // expires at 2
        q.add("b", 0, 0, 0, 0, 10);
        q.add("c", 0, 0, 0, 0, 3);   // expires at 3
        q.add("d", 0, 0, 0, 0, 10);
        require(q.size() == 4, "expired bursts are not removed without a visit");
        require(names(visit(q, 3, 0.0)).equals(List.of("b", "d")), "survivors keep insertion order");
        require(q.size() == 2, "size after eviction: " + q.size());
        q.add("e", 0, 0, 0, 3, 10);
        require(names(visit(q, 4, 0.0)).equals(List.of("b", "d", "e")), "new burst appended after survivors");
    }

    private static void expiryFreesCapacity() {
        BurstQueue q = new BurstQueue(2);
        require(q.add("a", 0, 0, 0, 0, 1) && q.add("b", 0, 0, 0, 0, 1), "fill");
        require(!q.add("c", 0, 0, 0, 0, 1), "full even though both are expired: eviction happens only on visit");
        visit(q, 1, 0.0);
        require(q.size() == 0, "both evicted");
        require(q.add("c", 0, 0, 0, 1, 1) && q.add("d", 0, 0, 0, 1, 1), "capacity available again");
    }

    private static void overflowRejectsNewest() {
        BurstQueue q = new BurstQueue(2);
        require(q.add("first", 1, 0, 0, 0, 50), "add first");
        require(q.add("second", 2, 0, 0, 0, 50), "add second");
        require(!q.add("third", 3, 0, 0, 0, 50), "third must be rejected");
        require(q.size() == 2, "size unchanged after rejection");
        require(names(visit(q, 1, 0.0)).equals(List.of("first", "second")), "oldest bursts survive");
        require(!q.add("fourth", 4, 0, 0, 0, 50), "still full");
        BurstQueue one = new BurstQueue(1);
        require(one.add("only", 0, 0, 0, 0, 1) && !one.add("extra", 0, 0, 0, 0, 1), "capacity 1");
    }

    private static void reset() {
        BurstQueue q = new BurstQueue(2);
        q.add("a", 0, 0, 0, 0, 100);
        q.add("b", 0, 0, 0, 500, 100);
        q.clear();
        require(q.size() == 0, "size after clear");
        require(visit(q, 0, 0.0).isEmpty() && visit(q, 500, 0.0).isEmpty(), "nothing visited after clear, including future bursts");
        require(q.add("c", 9, 9, 9, 0, 5) && q.add("d", 8, 8, 8, 0, 5), "full capacity reusable after clear");
        require(!q.add("e", 0, 0, 0, 0, 5), "capacity still bounded after clear");
        q.clear();
        q.clear(); // clearing an empty queue is fine
        require(q.size() == 0, "double clear");
    }

    private static void invalidConstructor() {
        for (int bad : new int[] {0, -1, Integer.MIN_VALUE, BurstQueue.MAX_CAPACITY + 1, Integer.MAX_VALUE}) {
            expectThrows(IllegalArgumentException.class, "capacity " + bad, () -> new BurstQueue(bad));
        }
    }

    private static void invalidAdd() {
        BurstQueue q = new BurstQueue(2);
        q.add("keep", 0, 0, 0, 0, 5);
        expectThrows(NullPointerException.class, "null effect", () -> q.add(null, 0, 0, 0, 0, 1));
        expectThrows(IllegalArgumentException.class, "empty effect", () -> q.add("", 0, 0, 0, 0, 1));
        expectThrows(IllegalArgumentException.class, "blank effect", () -> q.add("  \t", 0, 0, 0, 0, 1));
        for (double bad : new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            expectThrows(IllegalArgumentException.class, "x=" + bad, () -> q.add("e", bad, 0, 0, 0, 1));
            expectThrows(IllegalArgumentException.class, "y=" + bad, () -> q.add("e", 0, bad, 0, 0, 1));
            expectThrows(IllegalArgumentException.class, "z=" + bad, () -> q.add("e", 0, 0, bad, 0, 1));
        }
        expectThrows(IllegalArgumentException.class, "negative start", () -> q.add("e", 0, 0, 0, -1, 1));
        expectThrows(IllegalArgumentException.class, "min start", () -> q.add("e", 0, 0, 0, Long.MIN_VALUE, 1));
        expectThrows(IllegalArgumentException.class, "zero duration", () -> q.add("e", 0, 0, 0, 0, 0));
        expectThrows(IllegalArgumentException.class, "negative duration", () -> q.add("e", 0, 0, 0, 0, -5));
        expectThrows(IllegalArgumentException.class, "min duration", () -> q.add("e", 0, 0, 0, 0, Integer.MIN_VALUE));
        require(q.size() == 1, "invalid adds must not change the queue: size " + q.size());
        // Validation wins over overflow: an invalid add to a full queue still throws.
        q.add("fill", 0, 0, 0, 0, 5);
        expectThrows(IllegalArgumentException.class, "invalid add to full queue", () -> q.add("e", 0, 0, 0, 0, 0));
        // Edge values that are valid.
        BurstQueue edge = new BurstQueue(3);
        require(edge.add("max", Double.MAX_VALUE, -Double.MAX_VALUE, -0.0, Long.MAX_VALUE, Integer.MAX_VALUE), "extreme valid values");
        require(edge.add("zero", 0, 0, 0, 0, 1), "start 0, duration 1");
    }

    private static void invalidVisit() {
        BurstQueue q = new BurstQueue(2);
        q.add("a", 0, 0, 0, 0, 1); // would be expired at tick 5
        BurstQueue.Visitor ok = (e, x, y, z, age) -> { };
        expectThrows(NullPointerException.class, "null visitor", () -> q.visit(5, 0.0, null));
        expectThrows(IllegalArgumentException.class, "negative tick", () -> q.visit(-1, 0.0, ok));
        expectThrows(IllegalArgumentException.class, "min tick", () -> q.visit(Long.MIN_VALUE, 0.0, ok));
        for (double bad : new double[] {-0.001, 1.0, 2.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            expectThrows(IllegalArgumentException.class, "partial " + bad, () -> q.visit(5, bad, ok));
        }
        require(q.size() == 1, "invalid visits must not evict: size " + q.size());
        q.visit(5, 0.0, ok);
        require(q.size() == 0, "a valid visit evicts");
        q.visit(0, 0.0, ok);
        q.visit(1, Math.nextDown(1.0), ok); // largest valid partial
        q.visit(2, -0.0, ok);               // negative zero is a valid partial of zero
    }

    private static void reentrancy() {
        BurstQueue q = new BurstQueue(3);
        q.add("a", 0, 0, 0, 0, 10);
        AtomicInteger calls = new AtomicInteger();
        q.visit(1, 0.0, (e, x, y, z, age) -> {
            calls.incrementAndGet();
            expectThrows(IllegalStateException.class, "add from visitor", () -> q.add("b", 0, 0, 0, 0, 1));
            expectThrows(IllegalStateException.class, "clear from visitor", q::clear);
            expectThrows(IllegalStateException.class, "visit from visitor", () -> q.visit(1, 0.0, (a, b, c, d, f) -> { }));
        });
        require(calls.get() == 1, "visitor called once");
        require(q.size() == 1, "queue untouched by rejected re-entrant calls");
        require(q.add("b", 0, 0, 0, 0, 10), "queue usable after the visit");
    }

    private static void visitorException() {
        BurstQueue q = new BurstQueue(3);
        q.add("expired", 0, 0, 0, 0, 1);
        q.add("boom", 0, 0, 0, 0, 10);
        q.add("after", 0, 0, 0, 0, 10);
        try {
            q.visit(5, 0.0, (e, x, y, z, age) -> {
                if (e.equals("boom")) {
                    throw new IllegalStateException("visitor failure");
                }
            });
            throw new AssertionError("visitor exception should propagate");
        } catch (IllegalStateException expected) {
            require("visitor failure".equals(expected.getMessage()), "wrong exception: " + expected);
        }
        require(q.size() == 2, "expired burst evicted, others kept: " + q.size());
        require(names(visit(q, 5, 0.0)).equals(List.of("boom", "after")), "queue works normally after a failed visit");
        require(q.add("more", 0, 0, 0, 5, 1), "add works after a failed visit (visiting flag reset)");
    }

    private static void extremes() {
        BurstQueue q = new BurstQueue(2);
        long start = Long.MAX_VALUE - 5;
        q.add("late", 0, 0, 0, start, Integer.MAX_VALUE);
        require(visit(q, 0, 0.0).isEmpty() && q.size() == 1, "far-future burst kept, not visited");
        List<Seen> seen = visit(q, Long.MAX_VALUE, 0.5);
        require(seen.size() == 1 && seen.get(0).age() == 5.5, "no overflow computing age near Long.MAX_VALUE: " + seen);
        q.add("long", 0, 0, 0, 0, Integer.MAX_VALUE);
        require(names(visit(q, Integer.MAX_VALUE - 1L, 0.0)).equals(List.of("long")),
            "'long' runs on its last tick; 'late' has not started");
        require(visit(q, Integer.MAX_VALUE, 0.0).isEmpty() && q.size() == 1,
            "'long' expires at start + duration without int overflow; 'late' is kept");
    }

    /** Compares against an obviously-correct list model over many random operations. */
    private static void randomised() {
        Random random = new Random(20240601L);
        int capacity = 8;
        BurstQueue q = new BurstQueue(capacity);
        List<long[]> model = new ArrayList<>(); // {id, start, duration}
        long tick = 0;
        long nextId = 0;
        for (int step = 0; step < 20_000; step++) {
            int op = random.nextInt(10);
            if (op < 5) {
                long start = tick + random.nextInt(8);
                int duration = 1 + random.nextInt(12);
                boolean added = q.add("e" + nextId, nextId, 0, 0, start, duration);
                require(added == (model.size() < capacity), "add result differs from model at step " + step);
                if (added) {
                    model.add(new long[] {nextId, start, duration});
                }
                nextId++;
            } else if (op < 9) {
                tick += random.nextInt(4);
                double partial = random.nextInt(4) / 4.0;
                final long now = tick;
                model.removeIf(m -> now - m[1] >= m[2]);
                List<Long> expected = new ArrayList<>();
                for (long[] m : model) {
                    if (m[1] <= now) {
                        expected.add(m[0]);
                    }
                }
                List<Long> actual = new ArrayList<>();
                q.visit(tick, partial, (e, x, y, z, age) -> {
                    actual.add((long) x);
                    require(e.equals("e" + (long) x), "effect/position mismatch");
                    require(age >= 0 && age < 12 + 1, "age out of range: " + age);
                });
                require(actual.equals(expected), "visit differs from model at step " + step + ": " + actual + " vs " + expected);
            } else {
                q.clear();
                model.clear();
            }
            require(q.size() == model.size(), "size differs from model at step " + step);
        }
    }

    private BurstQueueTest() {
    }
}
