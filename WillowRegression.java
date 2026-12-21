import dev.skybloom.Willow;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Standalone regression suite for the Willow burst.
 *
 * <p>Build and run from the repository root:
 * <pre>
 *   javac --release 21 -d out common/Willow.java common/Ring.java Generate.java WillowRegression.java
 *   java -cp out Generate out/pack
 *   java -ea -cp out WillowRegression out/pack
 * </pre>
 *
 * <p>The suite does not rely on the {@code assert} keyword, so it reports every failure
 * (not just the first) whether or not {@code -ea} is given. The process exits with status 1
 * if any test fails.
 *
 * <h2>Floating-point tolerances</h2>
 * Every tolerance is a named constant below with its justification. In short: quantities that
 * must be identical (determinism, symmetry of the height term) are compared bit-for-bit or
 * with {@code ==}; quantities that pass through {@code sin}/{@code cos}/{@code exp} are
 * compared with bounds that sit about two orders of magnitude above the worst rounding error
 * we can derive, and many orders of magnitude below the smallest change a real formula edit
 * would cause.
 */
public final class WillowRegression {

    // ---- Independent description of the intended curve (used by the reference model) ----
    private static final int RADIUS_BASE = 6;
    private static final int HEIGHT_BASE = 5;
    private static final double REACH_TIME_CONSTANT = 12.0;
    private static final double GRAVITY_TERM = 0.0065;

    // ---- Tolerances ----

    /**
     * Absolute tolerance for coordinates compared with the reference model or with exact
     * geometric identities. Coordinates are at most about 8 in magnitude, so one ulp is
     * ~1.8e-15. Error sources: the angle product {@code branch * TAU / 24} (up to ~1 ulp of
     * 2*pi, 8.9e-16 rad, times radius 8 = 7e-15), sin/cos (1 ulp each, Math vs StrictMath may
     * differ by 1 ulp), and {@code 1 - exp(-t/12)} versus {@code -expm1(-t/12)} (condition
     * number ~12 at t=1, so ~1e-15 relative). Their sum stays below ~5e-14. 1e-12 gives a
     * ~20x margin, while any edit to a constant in the formula moves points by >=1e-4.
     */
    private static final double COORD_TOL = 1e-12;

    /**
     * Relative tolerance for the horizontal radius {@code hypot(x, z)}. The radius is
     * recomputed from two rounded products, adding about 3 ulp (6.7e-16) to the ~1.3e-15 from
     * the reach term at tick 1. 1e-14 is a ~5x margin and still far below any real change.
     */
    private static final double RADIUS_REL_TOL = 1e-14;

    /**
     * Largest allowed magnitude of a coordinate that is mathematically zero on an axis
     * (for example x of branch 6 at 90 degrees). cos(pi/2) in double is 6.1e-17, so with
     * radius <= 8 the residue is <= ~1e-15; sin(pi) similarly. 1e-13 is a ~100x margin.
     * This is why the suite never asserts {@code x == 0.0} for axis branches.
     */
    private static final double AXIS_RESIDUE_TOL = 1e-13;

    /**
     * Tolerance for the golden snapshot values. They were captured from the implementation, so
     * the only legitimate difference is platform libm variation (a few ulp, ~1e-15). 1e-9
     * tolerates that and still catches any formula change.
     */
    private static final double GOLDEN_TOL = 1e-9;

    /**
     * Generated commands print coordinates with {@code %.3f}, which rounds to the nearest
     * 0.001, so the parsed value can differ from the exact value by at most 0.0005. The extra
     * 1e-9 absorbs the representation error of the exact double.
     */
    private static final double GENERATED_COORD_TOL = 5e-4 + 1e-9;

    /**
     * A coordinate whose fractional milli-unit is within this distance of .5 could round to a
     * different 3-decimal string on a platform whose Math.sin/cos/exp differ by an ulp
     * (~1e-15). Requiring 1e-9 (in blocks) keeps the generated datapack identical across
     * platforms. Smallest margin currently present is ~1.7e-6 blocks.
     */
    private static final double ROUNDING_TIE_MARGIN = 1e-9;

    /** Branches whose tips must stay at least this far apart at tick 12 (blocks). */
    private static final double MIN_SEPARATION_AT_12 = 1.0;

    /** Hard upper bound on horizontal reach, matching the existing Tests.java. */
    private static final double MAX_RADIUS = 8.0;

    // ---- Golden snapshot: {branch, tick, x, y, z} captured from the implementation ----
    private static final double[][] GOLDEN = {
        {0, 12, 3.792723352971346, 2.2246027941427884, 0.0},
        {1, 12, 4.274071011705476, 2.856723352971346, 1.1452338759797538},
        {5, 20, 1.6794755354635205, 2.266746382974629, 6.267888028418804},
        {7, 1, -0.1448581977937613, 0.6331446829654137, 0.5406181540591792},
        {13, 30, -6.206464643171393, -0.3425099917433929, -1.663017188990091},
        {11, 46, -7.5602058487849515, -5.9270989657559445, 2.0257510517949804},
        {23, 46, 7.560205848784951, -5.9270989657559445, -2.025751051794985},
        {18, 8, 0.0, 2.990080166771856, -2.919497285804448},
    };

    // ------------------------------------------------------------------------------------
    // Minimal test harness
    // ------------------------------------------------------------------------------------

    private interface Body {
        void run() throws Exception;
    }

    private static final List<String> FAILED = new ArrayList<>();
    private static int executed;

    private static void test(String name, Body body) {
        executed++;
        try {
            body.run();
            System.out.println("PASS  " + name);
        } catch (Throwable t) {
            FAILED.add(name);
            System.out.println("FAIL  " + name + "\n      " + t.getMessage().replace("\n", "\n      "));
            if (!(t instanceof AssertionError)) {
                t.printStackTrace(System.out);
            }
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void requireNear(String what, double actual, double expected, double tolerance) {
        double diff = Math.abs(actual - expected);
        // "!(diff <= tolerance)" also rejects NaN.
        if (!(diff <= tolerance)) {
            throw new AssertionError(what + ": expected " + expected + " but was " + actual
                + " (|diff| = " + diff + ", tolerance " + tolerance + ")");
        }
    }

    private static boolean sameBits(double a, double b) {
        return Double.doubleToRawLongBits(a) == Double.doubleToRawLongBits(b);
    }

    private static String where(int branch, int tick) {
        return "branch " + branch + ", tick " + tick;
    }

    // ------------------------------------------------------------------------------------
    // Reference model: written independently of Willow.java (StrictMath + expm1, no shared code)
    // ------------------------------------------------------------------------------------

    private static double[] reference(int branch, int tick) {
        double angle = 2.0 * StrictMath.PI * branch / Willow.BRANCHES;
        double reach = -StrictMath.expm1(-tick / REACH_TIME_CONSTANT);
        double radius = (RADIUS_BASE + branch % 3) * reach;
        double height = (HEIGHT_BASE + branch % 4) * reach - GRAVITY_TERM * tick * (double) tick;
        return new double[] {radius * StrictMath.cos(angle), height, radius * StrictMath.sin(angle)};
    }

    private static double horizontalRadius(Willow p) {
        return Math.hypot(p.x(), p.z());
    }

    /** Continuous time of the apex: root of h/12 * exp(-t/12) = 2 * 0.0065 * t (bisection). */
    private static double analyticApex(int branch) {
        double h = HEIGHT_BASE + branch % 4;
        double lo = 0;
        double hi = Willow.TICKS * 2.0;
        for (int i = 0; i < 200; i++) {
            double mid = 0.5 * (lo + hi);
            double slope = h / REACH_TIME_CONSTANT * StrictMath.exp(-mid / REACH_TIME_CONSTANT)
                - 2 * GRAVITY_TERM * mid;
            if (slope > 0) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return 0.5 * (lo + hi);
    }

    private static int discreteApex(int branch) {
        int apex = 0;
        double best = Double.NEGATIVE_INFINITY;
        for (int t = 0; t <= Willow.TICKS; t++) {
            double y = Willow.tip(branch, t).y();
            if (y > best) {
                best = y;
                apex = t;
            }
        }
        return apex;
    }

    // ------------------------------------------------------------------------------------
    // Tests
    // ------------------------------------------------------------------------------------

    private static Path pack;

    public static void main(String[] args) {
        if (args.length != 1) throw new IllegalArgumentException("Expected generated pack directory");
        pack = Path.of(args[0]);
        test("00 constants: 24 branches, 46 ticks", () -> {
            require(Willow.BRANCHES == 24, "BRANCHES changed: " + Willow.BRANCHES);
            require(Willow.TICKS == 46, "TICKS changed: " + Willow.TICKS);
        });
        test("01 all branches start at the same origin", WillowRegression::allBranchesShareOrigin);
        test("02 all branches rise before falling", WillowRegression::branchesRiseFirst);
        test("03 all branches turn downward after the apex", WillowRegression::branchesTurnDownAfterApex);
        test("04 all branches remain distinct at tick 12", WillowRegression::branchesDistinctAtTick12);
        test("05 repeated calls are deterministic", WillowRegression::deterministicPositions);
        test("06 46-frame sequence matches the existing generator", WillowRegression::matchesGenerator);
        test("07 coordinates remain finite", WillowRegression::coordinatesFinite);
        test("08 radial expansion and symmetry", WillowRegression::radialExpansionAndSymmetry);
        test("09 numerical precision", WillowRegression::numericalPrecision);
        test("10 golden snapshot", WillowRegression::goldenSnapshot);

        System.out.println();
        if (FAILED.isEmpty()) {
            System.out.println("All " + executed + " tests passed.");
        } else {
            System.out.println(FAILED.size() + " of " + executed + " tests FAILED: " + FAILED);
            System.exit(1);
        }
    }

    /** 1. Every branch is at the burst origin at tick 0. */
    private static void allBranchesShareOrigin() {
        for (int b = 0; b < Willow.BRANCHES; b++) {
            Willow p = Willow.tip(b, 0);
            // Compared with == on purpose: x or z can be -0.0 (0 * negative sine), which equals
            // 0.0 numerically but not under the record's equals(). Reach is exactly 0 at tick 0
            // so no tolerance is needed.
            require(p.x() == 0.0 && p.y() == 0.0 && p.z() == 0.0,
                "branch " + b + " does not start at the origin: " + p);
        }
    }

    /** 2. Height strictly increases from tick 0 up to the apex. */
    private static void branchesRiseFirst() {
        for (int b = 0; b < Willow.BRANCHES; b++) {
            int apex = discreteApex(b);
            require(apex >= 2, "branch " + b + " apex at tick " + apex + " (never rises meaningfully)");
            require(Willow.tip(b, 1).y() > 0, "branch " + b + " is not above the origin at tick 1");
            for (int t = 1; t <= apex; t++) {
                double before = Willow.tip(b, t - 1).y();
                double after = Willow.tip(b, t).y();
                require(after > before, "branch " + b + " does not rise between ticks " + (t - 1)
                    + " and " + t + " (" + before + " -> " + after + "), apex tick " + apex);
            }
        }
    }

    /** 3. After the apex, height strictly decreases to the end and finishes below the origin. */
    private static void branchesTurnDownAfterApex() {
        for (int b = 0; b < Willow.BRANCHES; b++) {
            int apex = discreteApex(b);
            require(apex < Willow.TICKS - 1, "branch " + b + " apex at tick " + apex + " leaves no falling phase");
            for (int t = apex + 1; t <= Willow.TICKS; t++) {
                double before = Willow.tip(b, t - 1).y();
                double after = Willow.tip(b, t).y();
                require(after < before, "branch " + b + " does not fall between ticks " + (t - 1)
                    + " and " + t + " (" + before + " -> " + after + "), apex tick " + apex);
            }
            require(Willow.tip(b, Willow.TICKS).y() < 0,
                "branch " + b + " ends above the origin: y=" + Willow.tip(b, Willow.TICKS).y());
            // Cross-check against calculus: the height is concave, so the integer apex must be
            // within one tick of the continuous apex (root of the derivative).
            double exact = analyticApex(b);
            require(Math.abs(apex - exact) <= 1.0, "branch " + b + " apex tick " + apex
                + " is not within 1 tick of analytic apex " + exact);
        }
    }

    /** 4. No two tips coincide or crowd each other at tick 12. */
    private static void branchesDistinctAtTick12() {
        double minimum = Double.POSITIVE_INFINITY;
        for (int i = 0; i < Willow.BRANCHES; i++) {
            Willow a = Willow.tip(i, 12);
            for (int j = i + 1; j < Willow.BRANCHES; j++) {
                Willow c = Willow.tip(j, 12);
                double distance = Math.sqrt(sq(a.x() - c.x()) + sq(a.y() - c.y()) + sq(a.z() - c.z()));
                require(distance > 0, "branches " + i + " and " + j + " coincide at tick 12: " + a);
                require(distance >= MIN_SEPARATION_AT_12, "branches " + i + " and " + j
                    + " are only " + distance + " apart at tick 12 (minimum " + MIN_SEPARATION_AT_12 + ")");
                minimum = Math.min(minimum, distance);
            }
        }
        System.out.println("      minimum tip separation at tick 12: " + minimum);
    }

    /** 5. Same inputs always give bit-identical outputs, regardless of call order or threads. */
    private static void deterministicPositions() {
        double[][][] first = snapshotAll();
        // Forward repeats, enough to push the method through the JIT (interpreter -> C1 -> C2).
        for (int round = 0; round < 20_000; round++) {
            int b = round % Willow.BRANCHES;
            int t = (round / Willow.BRANCHES) % (Willow.TICKS + 1);
            Willow p = Willow.tip(b, t);
            double[] expected = first[b][t];
            require(sameBits(p.x(), expected[0]) && sameBits(p.y(), expected[1]) && sameBits(p.z(), expected[2]),
                "non-deterministic result for " + where(b, t) + " on repeat " + round);
        }
        // Reverse order, then concurrent evaluation, against the first snapshot.
        for (int b = Willow.BRANCHES - 1; b >= 0; b--) {
            for (int t = Willow.TICKS; t >= 0; t--) {
                Willow p = Willow.tip(b, t);
                double[] expected = first[b][t];
                require(sameBits(p.x(), expected[0]) && sameBits(p.y(), expected[1]) && sameBits(p.z(), expected[2]),
                    "order-dependent result for " + where(b, t));
            }
        }
        long mismatches = IntStream.range(0, Willow.BRANCHES * (Willow.TICKS + 1)).parallel().filter(k -> {
            int b = k / (Willow.TICKS + 1);
            int t = k % (Willow.TICKS + 1);
            Willow p = Willow.tip(b, t);
            double[] expected = first[b][t];
            return !(sameBits(p.x(), expected[0]) && sameBits(p.y(), expected[1]) && sameBits(p.z(), expected[2]));
        }).count();
        require(mismatches == 0, mismatches + " positions differed when evaluated concurrently");
    }

    private static double[][][] snapshotAll() {
        double[][][] all = new double[Willow.BRANCHES][Willow.TICKS + 1][];
        for (int b = 0; b < Willow.BRANCHES; b++) {
            for (int t = 0; t <= Willow.TICKS; t++) {
                Willow p = Willow.tip(b, t);
                all[b][t] = new double[] {p.x(), p.y(), p.z()};
            }
        }
        return all;
    }

    /**
     * 6. Read the actual build output and compare every generated frame
     * (46 frames x 24 particles) with Willow.tip. Also checks the step function schedules
     * every frame exactly once and ends the effect after the last one.
     */
    private static void matchesGenerator() throws Exception {
        Path output = pack;
        Path frames = output.resolve("data/skybloom/function/frame");
        try (Stream<Path> files = Files.list(frames)) {
            require(files.count() == Willow.TICKS,
                "expected exactly " + Willow.TICKS + " frame files in " + frames);
        }

        Pattern line = Pattern.compile("^particle minecraft:dust\\{color:\\[1\\.0f,(\\d+\\.\\d+)f,(\\d+\\.\\d+)f\\],"
            + "scale:(\\d+\\.\\d+)f\\} ~(-?\\d+\\.\\d+) ~(-?\\d+\\.\\d+) ~(-?\\d+\\.\\d+) 0 0 0 0 1 force @a\\[distance=\\.\\.80,tag=!skybloom\\.client\\]$");
        double previousScale = Double.POSITIVE_INFINITY;
        for (int t = 1; t <= Willow.TICKS; t++) {
            List<String> lines = Files.readAllLines(frames.resolve(t + ".mcfunction"));
            require(lines.size() == Willow.BRANCHES, "frame " + t + " has " + lines.size()
                + " commands, expected " + Willow.BRANCHES);
            double scale = Double.NaN;
            for (int b = 0; b < Willow.BRANCHES; b++) {
                Matcher m = line.matcher(lines.get(b));
                require(m.matches(), "frame " + t + " line " + (b + 1)
                    + " does not match the expected particle command format: " + lines.get(b));
                Willow p = Willow.tip(b, t);
                requireNear("frame " + t + " branch " + b + " x", Double.parseDouble(m.group(4)), p.x(), GENERATED_COORD_TOL);
                requireNear("frame " + t + " branch " + b + " y", Double.parseDouble(m.group(5)), p.y(), GENERATED_COORD_TOL);
                requireNear("frame " + t + " branch " + b + " z", Double.parseDouble(m.group(6)), p.z(), GENERATED_COORD_TOL);
                double green = Double.parseDouble(m.group(1));
                double blue = Double.parseDouble(m.group(2));
                scale = Double.parseDouble(m.group(3));
                require(green >= 0 && green <= 1 && blue >= 0 && blue <= 1,
                    "frame " + t + " colour channel outside [0,1]: " + lines.get(b));
                require(scale > 0, "frame " + t + " has non-positive particle scale: " + lines.get(b));
            }
            require(scale <= previousScale, "particle scale grows at frame " + t
                + " (" + previousScale + " -> " + scale + "); the burst should fade");
            previousScale = scale;
        }

        String step = Files.readString(output.resolve("data/skybloom/function/step.mcfunction"));
        for (int t = 1; t <= Willow.TICKS; t++) {
            String expected = "execute if score @s sb.willow matches " + t + " run function skybloom:frame/" + t + "\n";
            require(step.contains(expected), "step function does not schedule frame " + t);
            require(step.indexOf(expected) == step.lastIndexOf(expected), "step function schedules frame " + t + " twice");
        }
        require(step.contains("matches " + Willow.TICKS + ".. run kill @s"),
            "step function does not remove the marker after tick " + Willow.TICKS);
    }

    /** 7. Every coordinate is finite across the whole effect and far beyond it. */
    private static void coordinatesFinite() {
        int[] extraTicks = {47, 100, 1_000, 100_000, 1_000_000, Integer.MAX_VALUE};
        for (int b = 0; b < Willow.BRANCHES; b++) {
            for (int t = 0; t <= Willow.TICKS; t++) {
                assertFinite(Willow.tip(b, t), b, t);
            }
            for (int t : extraTicks) {
                assertFinite(Willow.tip(b, t), b, t);
            }
        }
    }

    private static void assertFinite(Willow p, int branch, int tick) {
        require(Double.isFinite(p.x()) && Double.isFinite(p.y()) && Double.isFinite(p.z()),
            "non-finite coordinate at " + where(branch, tick) + ": " + p);
    }

    /** 8. Horizontal radius grows monotonically toward a limit; angles are evenly spaced; the crown is point-symmetric. */
    private static void radialExpansionAndSymmetry() {
        for (int b = 0; b < Willow.BRANCHES; b++) {
            double limit = RADIUS_BASE + b % 3;
            double previous = 0;
            for (int t = 1; t <= Willow.TICKS; t++) {
                Willow p = Willow.tip(b, t);
                double radius = horizontalRadius(p);
                require(radius > previous, "radius does not strictly expand for branch " + b + " at tick " + t
                    + " (" + previous + " -> " + radius + ")");
                require(radius < limit, "radius " + radius + " reaches the asymptote " + limit + " at " + where(b, t));
                require(radius <= MAX_RADIUS, "radius " + radius + " exceeds " + MAX_RADIUS + " at " + where(b, t));
                // Radius must equal limit * (1 - exp(-t/12)).
                double expected = limit * -StrictMath.expm1(-t / REACH_TIME_CONSTANT);
                require(Math.abs(radius - expected) <= RADIUS_REL_TOL * expected, "radius mismatch at " + where(b, t)
                    + ": expected " + expected + " but was " + radius);
                // Azimuth must be evenly spaced: branch * 15 degrees.
                double azimuth = Math.atan2(p.z(), p.x());
                double wanted = 2.0 * Math.PI * b / Willow.BRANCHES;
                double delta = Math.IEEEremainder(azimuth - wanted, 2.0 * Math.PI);
                requireNear("azimuth at " + where(b, t), delta, 0.0, COORD_TOL);
                previous = radius;
            }
        }

        // Point symmetry: branch b and b + 12 share a profile (period of b%3 and b%4 is 12) and
        // sit 180 degrees apart, so x and z mirror exactly and y is identical.
        int half = Willow.BRANCHES / 2;
        for (int b = 0; b < half; b++) {
            for (int t = 0; t <= Willow.TICKS; t++) {
                Willow p = Willow.tip(b, t);
                Willow q = Willow.tip(b + half, t);
                require(p.y() == q.y(), "opposite branches " + b + " and " + (b + half) + " differ in height at tick " + t
                    + " (" + p.y() + " vs " + q.y() + "); y must not depend on the angle");
                requireNear("x mirror of branch " + b + " at tick " + t, q.x(), -p.x(), COORD_TOL);
                requireNear("z mirror of branch " + b + " at tick " + t, q.z(), -p.z(), COORD_TOL);
            }
        }

        // Centroid of the whole crown stays on the vertical axis at every tick.
        for (int t = 0; t <= Willow.TICKS; t++) {
            double sx = 0;
            double sz = 0;
            for (int b = 0; b < Willow.BRANCHES; b++) {
                sx += Willow.tip(b, t).x();
                sz += Willow.tip(b, t).z();
            }
            requireNear("crown centroid x at tick " + t, sx / Willow.BRANCHES, 0.0, COORD_TOL);
            requireNear("crown centroid z at tick " + t, sz / Willow.BRANCHES, 0.0, COORD_TOL);
        }
    }

    /** 9. Floating-point hazards: reference model agreement, axis residue, rounding ties, extreme ticks. */
    private static void numericalPrecision() {
        for (int b = 0; b < Willow.BRANCHES; b++) {
            for (int t = 0; t <= Willow.TICKS; t++) {
                Willow p = Willow.tip(b, t);
                double[] ref = reference(b, t);
                String at = where(b, t);
                // Agreement with an independently written model using StrictMath and expm1 (no
                // 1 - exp(-x) cancellation) also bounds Math-vs-StrictMath platform drift.
                requireNear("x at " + at, p.x(), ref[0], COORD_TOL);
                requireNear("y at " + at, p.y(), ref[1], COORD_TOL);
                requireNear("z at " + at, p.z(), ref[2], COORD_TOL);
            }
        }

        // Axis branches (0, 6, 12, 18 = 0, 90, 180, 270 degrees): the off-axis coordinate is
        // only approximately zero because pi is not representable. Document and bound it.
        for (int b = 0; b < Willow.BRANCHES; b += Willow.BRANCHES / 4) {
            boolean alongX = b % (Willow.BRANCHES / 2) == 0;
            for (int t = 0; t <= Willow.TICKS; t++) {
                Willow p = Willow.tip(b, t);
                double residue = alongX ? p.z() : p.x();
                require(Math.abs(residue) <= AXIS_RESIDUE_TOL, "off-axis residue " + residue + " too large at " + where(b, t));
            }
        }

        // Generated commands round to 3 decimals; no value may sit so close to a rounding tie
        // that a 1-ulp platform difference could flip the generated text.
        double closest = Double.POSITIVE_INFINITY;
        for (int b = 0; b < Willow.BRANCHES; b++) {
            for (int t = 1; t <= Willow.TICKS; t++) {
                Willow p = Willow.tip(b, t);
                for (double v : new double[] {p.x(), p.y(), p.z()}) {
                    double milli = Math.abs(v) * 1000.0;
                    double distanceToTie = Math.abs(milli - Math.floor(milli) - 0.5) / 1000.0;
                    closest = Math.min(closest, distanceToTie);
                    require(distanceToTie > ROUNDING_TIE_MARGIN, "coordinate " + v + " at " + where(b, t)
                        + " is within " + distanceToTie + " blocks of a 3-decimal rounding tie");
                }
            }
        }
        System.out.println("      closest approach to a 3-decimal rounding tie: " + closest + " blocks");

        // Large ticks: the quadratic term must not overflow int arithmetic (tick * tick would at 46341).
        for (int t : new int[] {46_341, 100_000, Integer.MAX_VALUE}) {
            Willow p = Willow.tip(0, t);
            require(p.y() < 0, "height should be hugely negative at tick " + t + " but is " + p.y()
                + " (possible integer overflow of tick * tick)");
            double expected = reference(0, t)[1];
            require(Math.abs(p.y() - expected) <= 1e-9 * Math.abs(expected),
                "height at tick " + t + " deviates from reference: " + p.y() + " vs " + expected);
        }
    }

    /** 10. Hard-coded values guard against accidental edits to the curve. */
    private static void goldenSnapshot() {
        for (double[] g : GOLDEN) {
            int b = (int) g[0];
            int t = (int) g[1];
            Willow p = Willow.tip(b, t);
            requireNear("golden x at " + where(b, t), p.x(), g[2], GOLDEN_TOL);
            requireNear("golden y at " + where(b, t), p.y(), g[3], GOLDEN_TOL);
            requireNear("golden z at " + where(b, t), p.z(), g[4], GOLDEN_TOL);
        }
    }

    private static double sq(double v) {
        return v * v;
    }

    private WillowRegression() {
    }
}
