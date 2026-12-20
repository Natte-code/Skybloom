import dev.skybloom.Palm;
import dev.skybloom.Peony;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Standalone tests for the Palm and Peony geometries (no dependencies, no JUnit).
 *
 * <pre>
 *   javac --release 21 -d out common/Palm.java common/Peony.java GeometryTest.java
 *   java -cp out GeometryTest
 * </pre>
 * Checks are explicit (no {@code assert}), so they run with or without {@code -ea}.
 * The process exits with status 1 if any test fails.
 *
 * <p>Tolerances: exact identities (origin, determinism) are compared bit-for-bit. Geometric
 * relations that pass through sin/cos/exp use 1e-12 absolute: coordinates are below 10, so one
 * ulp is under 2e-15 and the accumulated rounding is well below 1e-13, while a real formula
 * change moves points by far more than 1e-6.
 */
public final class GeometryTest {
    private static final double TOL = 1e-12;
    private static final double MAX_RADIUS = 10.0;

    /** Uniform access to either geometry. */
    private interface Geometry {
        String name();
        int tips();
        int ticks();
        double[] at(int index, int tick);
    }

    private static final Geometry PALM = new Geometry() {
        public String name() { return "Palm"; }
        public int tips() { return Palm.TIPS; }
        public int ticks() { return Palm.TICKS; }
        public double[] at(int i, int t) { Palm p = Palm.tip(i, t); return new double[] {p.x(), p.y(), p.z()}; }
    };

    private static final Geometry PEONY = new Geometry() {
        public String name() { return "Peony"; }
        public int tips() { return Peony.TIPS; }
        public int ticks() { return Peony.TICKS; }
        public double[] at(int i, int t) { Peony p = Peony.tip(i, t); return new double[] {p.x(), p.y(), p.z()}; }
    };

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

    private static boolean sameBits(double[] a, double[] b) {
        for (int i = 0; i < 3; i++) {
            if (Double.doubleToRawLongBits(a[i]) != Double.doubleToRawLongBits(b[i])) {
                return false;
            }
        }
        return true;
    }

    private static double dist(double[] a, double[] b) {
        return Math.sqrt(sq(a[0] - b[0]) + sq(a[1] - b[1]) + sq(a[2] - b[2]));
    }

    private static double sq(double v) {
        return v * v;
    }

    private static double horizontal(double[] p) {
        return Math.hypot(p[0], p[2]);
    }

    public static void main(String[] args) {
        for (Geometry g : new Geometry[] {PALM, PEONY}) {
            test(g.name() + ": constants", () -> constants(g));
            test(g.name() + ": origin at tick 0 is exactly (0, 0, 0)", () -> origin(g));
            test(g.name() + ": coordinates are finite", () -> finite(g));
            test(g.name() + ": deterministic (bit-identical, any order, any thread)", () -> deterministic(g));
            test(g.name() + ": invalid inputs are rejected", () -> invalidInputs(g));
            test(g.name() + ": radius stays under " + MAX_RADIUS + " blocks", () -> bounds(g));
            test(g.name() + ": tips are distinct after tick 0", () -> distinct(g));
        }
        test("Palm: fronds evenly spaced in azimuth", GeometryTest::palmAzimuth);
        test("Palm: arching, drag and gravity", GeometryTest::palmPhysics);
        test("Palm: odd fronds are shorter", GeometryTest::palmLayering);
        test("Peony: tips evenly distributed over a sphere", GeometryTest::peonyEvenness);
        test("Peony: shell expands, then drifts down under gravity", GeometryTest::peonyPhysics);

        System.out.println();
        if (FAILED.isEmpty()) {
            System.out.println("All " + executed + " tests passed.");
        } else {
            System.out.println(FAILED.size() + " of " + executed + " tests FAILED: " + FAILED);
            System.exit(1);
        }
    }

    private static void constants(Geometry g) {
        int tips = g == PALM ? 12 : 64;
        int ticks = g == PALM ? 44 : 36;
        require(g.tips() == tips, g.name() + ".TIPS is " + g.tips() + ", expected " + tips);
        require(g.ticks() == ticks, g.name() + ".TICKS is " + g.ticks() + ", expected " + ticks);
    }

    private static void origin(Geometry g) {
        for (int i = 0; i < g.tips(); i++) {
            double[] p = g.at(i, 0);
            require(sameBits(p, new double[] {0.0, 0.0, 0.0}),
                g.name() + " tip " + i + " at tick 0 is not exactly +0.0 on every axis: "
                    + p[0] + ", " + p[1] + ", " + p[2]);
        }
    }

    private static void finite(Geometry g) {
        for (int i = 0; i < g.tips(); i++) {
            for (int t = 0; t <= g.ticks(); t++) {
                for (double v : g.at(i, t)) {
                    require(Double.isFinite(v), g.name() + " non-finite value at tip " + i + ", tick " + t);
                }
            }
        }
    }

    private static void deterministic(Geometry g) {
        double[][][] first = new double[g.tips()][g.ticks() + 1][];
        for (int i = 0; i < g.tips(); i++) {
            for (int t = 0; t <= g.ticks(); t++) {
                first[i][t] = g.at(i, t);
            }
        }
        for (int round = 0; round < 20_000; round++) {
            int i = round % g.tips();
            int t = (round / g.tips()) % (g.ticks() + 1);
            require(sameBits(first[i][t], g.at(i, t)), g.name() + " differs on repeat for tip " + i + ", tick " + t);
        }
        for (int i = g.tips() - 1; i >= 0; i--) {
            for (int t = g.ticks(); t >= 0; t--) {
                require(sameBits(first[i][t], g.at(i, t)), g.name() + " is order-dependent at tip " + i + ", tick " + t);
            }
        }
        long bad = IntStream.range(0, g.tips() * (g.ticks() + 1)).parallel()
            .filter(k -> !sameBits(first[k / (g.ticks() + 1)][k % (g.ticks() + 1)],
                g.at(k / (g.ticks() + 1), k % (g.ticks() + 1)))).count();
        require(bad == 0, g.name() + ": " + bad + " positions differed under concurrent evaluation");
    }

    private static void invalidInputs(Geometry g) {
        int[][] bad = {
            {-1, 0}, {g.tips(), 0}, {Integer.MIN_VALUE, 0}, {Integer.MAX_VALUE, 0},
            {0, -1}, {0, g.ticks() + 1}, {0, Integer.MIN_VALUE}, {0, Integer.MAX_VALUE},
            {-1, -1}, {g.tips(), g.ticks() + 1},
        };
        for (int[] args : bad) {
            try {
                g.at(args[0], args[1]);
            } catch (IllegalArgumentException expected) {
                continue;
            }
            throw new AssertionError(g.name() + ".tip(" + args[0] + ", " + args[1] + ") should throw IllegalArgumentException");
        }
        // Boundary values must be accepted.
        g.at(0, 0);
        g.at(g.tips() - 1, g.ticks());
    }

    private static void bounds(Geometry g) {
        double max = 0;
        for (int i = 0; i < g.tips(); i++) {
            for (int t = 0; t <= g.ticks(); t++) {
                double[] p = g.at(i, t);
                double r = Math.sqrt(sq(p[0]) + sq(p[1]) + sq(p[2]));
                max = Math.max(max, r);
                require(r < MAX_RADIUS, g.name() + " tip " + i + " at tick " + t + " is " + r + " blocks from the origin");
            }
        }
        System.out.println("      largest distance from origin: " + max);
    }

    private static void distinct(Geometry g) {
        double minimum = Double.POSITIVE_INFINITY;
        for (int t = 1; t <= g.ticks(); t++) {
            double minAtTick = Double.POSITIVE_INFINITY;
            for (int i = 0; i < g.tips(); i++) {
                for (int j = i + 1; j < g.tips(); j++) {
                    minAtTick = Math.min(minAtTick, dist(g.at(i, t), g.at(j, t)));
                }
            }
            require(minAtTick > 0, g.name() + " has coincident tips at tick " + t);
            // Growth from the shared origin: separation must not shrink once the burst is under way.
            if (t >= g.ticks() / 2) {
                require(minAtTick > 0.5, g.name() + " tips are crowded at tick " + t + " (closest pair " + minAtTick + ")");
            }
            if (t == g.ticks()) {
                minimum = minAtTick;
            }
        }
        System.out.println("      closest pair at final tick: " + minimum);
    }

    private static void palmAzimuth() {
        for (int i = 0; i < Palm.TIPS; i++) {
            for (int t = 1; t <= Palm.TICKS; t++) {
                double[] p = PALM.at(i, t);
                double azimuth = Math.atan2(p[2], p[0]);
                double wanted = 2.0 * Math.PI * i / Palm.TIPS;
                double delta = Math.IEEEremainder(azimuth - wanted, 2.0 * Math.PI);
                require(Math.abs(delta) <= TOL, "frond " + i + " azimuth off by " + delta + " at tick " + t);
            }
        }
    }

    private static void palmPhysics() {
        for (int i = 0; i < Palm.TIPS; i++) {
            int apex = 0;
            for (int t = 1; t <= Palm.TICKS; t++) {
                if (PALM.at(i, t)[1] > PALM.at(i, apex)[1]) {
                    apex = t;
                }
            }
            require(apex > 1 && apex < Palm.TICKS - 1, "frond " + i + " has no arch: apex at tick " + apex);
            for (int t = 1; t <= Palm.TICKS; t++) {
                double[] before = PALM.at(i, t - 1);
                double[] now = PALM.at(i, t);
                if (t <= apex) {
                    require(now[1] > before[1], "frond " + i + " should rise at tick " + t);
                } else {
                    require(now[1] < before[1], "frond " + i + " should fall at tick " + t);
                }
                require(horizontal(now) > horizontal(before), "frond " + i + " should keep moving outward at tick " + t);
                if (t >= 2) {
                    double[] older = PALM.at(i, t - 2);
                    double stepNow = horizontal(now) - horizontal(before);
                    double stepBefore = horizontal(before) - horizontal(older);
                    require(stepNow < stepBefore, "frond " + i + " outward speed does not decay (drag) at tick " + t);
                    double accel = (now[1] - before[1]) - (before[1] - older[1]);
                    require(accel < 0, "frond " + i + " vertical acceleration is not downward at tick " + t);
                }
            }
            require(PALM.at(i, Palm.TICKS)[1] < PALM.at(i, apex)[1], "frond " + i + " does not droop after its apex");
        }
    }

    private static void palmLayering() {
        for (int i = 0; i + 1 < Palm.TIPS; i += 2) {
            require(horizontal(PALM.at(i + 1, Palm.TICKS)) < horizontal(PALM.at(i, Palm.TICKS)),
                "frond " + (i + 1) + " should be shorter than frond " + i);
        }
    }

    private static double[] centroid(int tick) {
        double[] c = new double[3];
        for (int i = 0; i < Peony.TIPS; i++) {
            double[] p = PEONY.at(i, tick);
            for (int a = 0; a < 3; a++) {
                c[a] += p[a] / Peony.TIPS;
            }
        }
        return c;
    }

    private static void peonyEvenness() {
        double[] c = centroid(Peony.TICKS);
        // Nearest-neighbour distances should be nearly uniform on an even spherical layout.
        double minNn = Double.POSITIVE_INFINITY;
        double maxNn = 0;
        for (int i = 0; i < Peony.TIPS; i++) {
            double nn = Double.POSITIVE_INFINITY;
            for (int j = 0; j < Peony.TIPS; j++) {
                if (i != j) {
                    nn = Math.min(nn, dist(PEONY.at(i, Peony.TICKS), PEONY.at(j, Peony.TICKS)));
                }
            }
            minNn = Math.min(minNn, nn);
            maxNn = Math.max(maxNn, nn);
        }
        System.out.println("      nearest-neighbour distance: min " + minNn + ", max " + maxNn);
        require(maxNn / minNn < 1.35, "tips are unevenly spread: nearest-neighbour ratio " + maxNn / minNn);

        // Distances from the centroid must be nearly equal (a sphere), and the layout balanced.
        double minR = Double.POSITIVE_INFINITY;
        double maxR = 0;
        for (int i = 0; i < Peony.TIPS; i++) {
            double[] p = PEONY.at(i, Peony.TICKS);
            double r = dist(p, c);
            minR = Math.min(minR, r);
            maxR = Math.max(maxR, r);
        }
        require(maxR / minR < 1.02, "shell is not spherical: radii " + minR + " .. " + maxR);
        require(Math.abs(c[0]) < 0.02 * maxR && Math.abs(c[2]) < 0.02 * maxR,
            "tips are not balanced around the vertical axis: centroid x,z = " + c[0] + ", " + c[2]);
        // Both poles and the equator are populated: directions cover the full sphere.
        double top = Double.NEGATIVE_INFINITY;
        double bottom = Double.POSITIVE_INFINITY;
        for (int i = 0; i < Peony.TIPS; i++) {
            top = Math.max(top, PEONY.at(i, Peony.TICKS)[1] - c[1]);
            bottom = Math.min(bottom, PEONY.at(i, Peony.TICKS)[1] - c[1]);
        }
        require(top > 0.98 * maxR && bottom < -0.98 * maxR, "tips do not reach both poles: " + bottom + " .. " + top);
    }

    private static void peonyPhysics() {
        double previousSpan = 0;
        double previousCentroidY = 0;
        double previousSink = 0;
        for (int t = 1; t <= Peony.TICKS; t++) {
            double span = 0;
            for (int i = 0; i < Peony.TIPS; i++) {
                for (int j = i + 1; j < Peony.TIPS; j++) {
                    span = Math.max(span, dist(PEONY.at(i, t), PEONY.at(j, t)));
                }
            }
            require(span > previousSpan, "burst diameter does not grow at tick " + t);
            double cy = centroid(t)[1];
            require(cy < previousCentroidY, "burst centre does not sink at tick " + t);
            double sink = previousCentroidY - cy;
            if (t >= 2) {
                require(sink > previousSink, "sinking speed should grow under gravity at tick " + t);
            }
            previousSpan = span;
            previousCentroidY = cy;
            previousSink = sink;
        }
        // Drag: the diameter's per-tick growth decays.
        double[] spans = new double[Peony.TICKS + 1];
        for (int t = 0; t <= Peony.TICKS; t++) {
            for (int i = 0; i < Peony.TIPS; i++) {
                for (int j = i + 1; j < Peony.TIPS; j++) {
                    spans[t] = Math.max(spans[t], dist(PEONY.at(i, t), PEONY.at(j, t)));
                }
            }
        }
        for (int t = 2; t <= Peony.TICKS; t++) {
            require(spans[t] - spans[t - 1] < spans[t - 1] - spans[t - 2], "expansion speed does not decay (drag) at tick " + t);
        }
    }

    private GeometryTest() {
    }
}
