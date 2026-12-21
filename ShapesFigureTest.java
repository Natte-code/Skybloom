import dev.skybloom.Dandelion;
import dev.skybloom.Flower;
import dev.skybloom.Heart;
import dev.skybloom.Rain;
import dev.skybloom.Snowflake;
import dev.skybloom.StarShape;

import java.util.ArrayList;
import java.util.List;

/** Standalone conformance and silhouette tests for the six new figures. */
public final class ShapesFigureTest {
    private static final double TOL = 1e-10;
    private static final double MAX_RADIUS = 12.0;

    private interface Figure {
        String name();
        int tips();
        int ticks();
        double[] at(int index, int tick);
    }

    private static final Figure[] FIGURES = {
        new Figure() {
            public String name() { return "Star"; }
            public int tips() { return StarShape.TIPS; }
            public int ticks() { return StarShape.TICKS; }
            public double[] at(int i, int t) { StarShape p = StarShape.tip(i, t); return new double[] {p.x(), p.y(), p.z()}; }
        },
        new Figure() {
            public String name() { return "Flower"; }
            public int tips() { return Flower.TIPS; }
            public int ticks() { return Flower.TICKS; }
            public double[] at(int i, int t) { Flower p = Flower.tip(i, t); return new double[] {p.x(), p.y(), p.z()}; }
        },
        new Figure() {
            public String name() { return "Rain"; }
            public int tips() { return Rain.TIPS; }
            public int ticks() { return Rain.TICKS; }
            public double[] at(int i, int t) { Rain p = Rain.tip(i, t); return new double[] {p.x(), p.y(), p.z()}; }
        },
        new Figure() {
            public String name() { return "Snowflake"; }
            public int tips() { return Snowflake.TIPS; }
            public int ticks() { return Snowflake.TICKS; }
            public double[] at(int i, int t) { Snowflake p = Snowflake.tip(i, t); return new double[] {p.x(), p.y(), p.z()}; }
        },
        new Figure() {
            public String name() { return "Dandelion"; }
            public int tips() { return Dandelion.TIPS; }
            public int ticks() { return Dandelion.TICKS; }
            public double[] at(int i, int t) { Dandelion p = Dandelion.tip(i, t); return new double[] {p.x(), p.y(), p.z()}; }
        },
        new Figure() {
            public String name() { return "Heart"; }
            public int tips() { return Heart.TIPS; }
            public int ticks() { return Heart.TICKS; }
            public double[] at(int i, int t) { Heart p = Heart.tip(i, t); return new double[] {p.x(), p.y(), p.z()}; }
        }
    };

    @FunctionalInterface
    private interface Check {
        void run() throws Exception;
    }

    private static final List<String> FAILED = new ArrayList<>();
    private static int executed;

    public static void main(String[] args) {
        for (Figure figure : FIGURES) {
            test(figure.name() + ": constants", () -> constants(figure));
            test(figure.name() + ": finite coordinates and radius", () -> bounds(figure));
            test(figure.name() + ": origin is within 0.5 and positive zero", () -> origin(figure));
            test(figure.name() + ": invalid indices and ticks", () -> invalidInputs(figure));
            test(figure.name() + ": deterministic bit-identical positions", () -> deterministic(figure));
        }
        test("Star: fivefold outline with alternating outer and inner radii", ShapesFigureTest::starSilhouette);
        test("Flower: eight radial petals", ShapesFigureTest::flowerSilhouette);
        test("Rain: fixed spread followed by vertical fall", ShapesFigureTest::rainSilhouette);
        test("Snowflake: sixfold arms and mirrored side branches", ShapesFigureTest::snowflakeSilhouette);
        test("Dandelion: clustered tufts hold then drift upward", ShapesFigureTest::dandelionSilhouette);
        test("Heart: mirror symmetry, cleft and pointed bottom", ShapesFigureTest::heartSilhouette);

        System.out.println();
        if (FAILED.isEmpty()) {
            System.out.println("All " + executed + " tests passed.");
        } else {
            System.out.println(FAILED.size() + " of " + executed + " tests FAILED: " + FAILED);
            System.exit(1);
        }
    }

    private static void test(String name, Check check) {
        executed++;
        try {
            check.run();
            System.out.println("PASS  " + name);
        } catch (Throwable failure) {
            FAILED.add(name);
            System.out.println("FAIL  " + name + "\n      " + failure);
            if (!(failure instanceof AssertionError)) {
                failure.printStackTrace(System.out);
            }
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void constants(Figure figure) {
        require(figure.tips() >= 8 && figure.tips() <= 64,
            figure.name() + ".TIPS outside 8..64: " + figure.tips());
        require(figure.ticks() >= 20 && figure.ticks() <= 60,
            figure.name() + ".TICKS outside 20..60: " + figure.ticks());
        System.out.println("      TIPS=" + figure.tips() + ", TICKS=" + figure.ticks());
    }

    private static void bounds(Figure figure) {
        double largest = 0;
        for (int i = 0; i < figure.tips(); i++) {
            for (int tick = 0; tick <= figure.ticks(); tick++) {
                double[] p = figure.at(i, tick);
                for (int axis = 0; axis < 3; axis++) {
                    require(Double.isFinite(p[axis]),
                        figure.name() + " non-finite coordinate at tip " + i + ", tick " + tick);
                    if (p[axis] == 0.0) {
                        require(Double.doubleToRawLongBits(p[axis]) == Double.doubleToRawLongBits(0.0),
                            figure.name() + " returned -0.0 at tip " + i + ", tick " + tick);
                    }
                }
                double radius = length(p);
                largest = StrictMath.max(largest, radius);
                require(radius <= MAX_RADIUS,
                    figure.name() + " exceeds radius 12 at tip " + i + ", tick " + tick + ": " + radius);
            }
        }
        System.out.println("      maximum sampled radius: " + largest);
    }

    private static void origin(Figure figure) {
        for (int i = 0; i < figure.tips(); i++) {
            double[] p = figure.at(i, 0);
            require(length(p) <= 0.5, figure.name() + " tip " + i + " starts more than 0.5 blocks from origin");
            for (double coordinate : p) {
                require(Double.doubleToRawLongBits(coordinate) == Double.doubleToRawLongBits(0.0),
                    figure.name() + " tip " + i + " does not start at exact +0.0");
            }
        }
    }

    private static void invalidInputs(Figure figure) {
        expectIllegal(figure.name() + " negative index", -1, () -> figure.at(-1, 0));
        expectIllegal(figure.name() + " index at TIPS", figure.tips(), () -> figure.at(figure.tips(), 0));
        expectIllegal(figure.name() + " negative tick", -1, () -> figure.at(0, -1));
        expectIllegal(figure.name() + " tick after TICKS", figure.ticks() + 1,
            () -> figure.at(0, figure.ticks() + 1));
    }

    private static void expectIllegal(String name, int badValue, Check operation) {
        try {
            operation.run();
        } catch (IllegalArgumentException expected) {
            require(expected.getMessage() != null && expected.getMessage().contains(Integer.toString(badValue)),
                name + " exception did not include bad value " + badValue);
            return;
        } catch (Exception unexpected) {
            throw new AssertionError(name + " threw the wrong exception", unexpected);
        }
        throw new AssertionError(name + " did not throw IllegalArgumentException");
    }

    private static void deterministic(Figure figure) {
        for (int i = 0; i < figure.tips(); i++) {
            for (int tick = 0; tick <= figure.ticks(); tick++) {
                require(sameBits(figure.at(i, tick), figure.at(i, tick)),
                    figure.name() + " changed bits at tip " + i + ", tick " + tick);
            }
        }
    }

    private static boolean sameBits(double[] a, double[] b) {
        for (int axis = 0; axis < 3; axis++) {
            if (Double.doubleToRawLongBits(a[axis]) != Double.doubleToRawLongBits(b[axis])) {
                return false;
            }
        }
        return true;
    }

    private static double length(double[] p) {
        return StrictMath.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
    }

    private static void near(double actual, double expected, String message) {
        require(StrictMath.abs(actual - expected) <= TOL,
            message + ": expected " + expected + ", got " + actual);
    }

    private static void starSilhouette() {
        require(length(point(StarShape.tip(0, StarShape.TICKS).x(), StarShape.tip(0, StarShape.TICKS).y(),
            StarShape.tip(0, StarShape.TICKS).z()))
                > 2.0 * length(point(StarShape.tip(4, StarShape.TICKS).x(), StarShape.tip(4, StarShape.TICKS).y(),
                    StarShape.tip(4, StarShape.TICKS).z())),
            "outer star vertex should be more than twice the inner radius");
        double angle = 2.0 * StrictMath.PI / 5.0;
        for (int i = 0; i < StarShape.TIPS; i++) {
            StarShape a = StarShape.tip(i, StarShape.TICKS);
            StarShape b = StarShape.tip((i + StarShape.TIPS / 5) % StarShape.TIPS, StarShape.TICKS);
            near(b.x(), a.x() * StrictMath.cos(angle) - a.y() * StrictMath.sin(angle),
                "fivefold star x symmetry at tip " + i);
            near(b.y(), a.x() * StrictMath.sin(angle) + a.y() * StrictMath.cos(angle),
                "fivefold star y symmetry at tip " + i);
        }
    }

    private static void flowerSilhouette() {
        Flower peak = Flower.tip(0, Flower.TICKS);
        Flower valley = Flower.tip(3, Flower.TICKS);
        require(length(point(peak.x(), peak.y(), peak.z()))
                > 4.0 * length(point(valley.x(), valley.y(), valley.z())),
            "petal tips should extend well beyond the valleys");
        double angle = StrictMath.PI / 4.0;
        for (int i = 0; i < Flower.TIPS; i++) {
            Flower a = Flower.tip(i, Flower.TICKS);
            Flower b = Flower.tip((i + Flower.TIPS / 8) % Flower.TIPS, Flower.TICKS);
            near(b.x(), a.x() * StrictMath.cos(angle) - a.y() * StrictMath.sin(angle),
                "eightfold flower x symmetry at tip " + i);
            near(b.y(), a.x() * StrictMath.sin(angle) + a.y() * StrictMath.cos(angle),
                "eightfold flower y symmetry at tip " + i);
        }
    }

    private static void rainSilhouette() {
        for (int i = 0; i < Rain.TIPS; i++) {
            Rain spread = Rain.tip(i, 10);
            Rain end = Rain.tip(i, Rain.TICKS);
            require(Double.doubleToRawLongBits(spread.x()) == Double.doubleToRawLongBits(end.x()),
                "rain x should stop spreading at tip " + i);
            require(Double.doubleToRawLongBits(spread.z()) == Double.doubleToRawLongBits(end.z()),
                "rain z should stop spreading at tip " + i);
            near(end.y(), spread.y() - 0.3 * (Rain.TICKS - 10),
                "rain should fall at a fixed rate for tip " + i);
        }
    }

    private static void snowflakeSilhouette() {
        double armAngle = 2.0 * StrictMath.PI / 6.0;
        Snowflake base = Snowflake.tip(0, Snowflake.TICKS);
        for (int arm = 0; arm < 6; arm++) {
            Snowflake tip = Snowflake.tip(arm * (Snowflake.TIPS / 6), Snowflake.TICKS);
            double angle = arm * armAngle;
            near(tip.x(), base.x() * StrictMath.cos(angle) - base.y() * StrictMath.sin(angle),
                "sixfold snowflake x symmetry on arm " + arm);
            near(tip.y(), base.x() * StrictMath.sin(angle) + base.y() * StrictMath.cos(angle),
                "sixfold snowflake y symmetry on arm " + arm);
        }
        Snowflake left = Snowflake.tip(4, Snowflake.TICKS);
        Snowflake right = Snowflake.tip(5, Snowflake.TICKS);
        near(left.x(), right.x(), "snowflake side branches share their forward reach");
        near(left.y(), -right.y(), "snowflake side branches mirror around the arm");
    }

    private static void dandelionSilhouette() {
        int membersPerTuft = 3;
        int rayCount = Dandelion.TIPS / membersPerTuft;
        int firstHoldTick = 20;
        int lastHoldTick = 39;

        for (int ray = 0; ray < rayCount; ray++) {
            Dandelion[] cluster = new Dandelion[membersPerTuft];
            for (int member = 0; member < membersPerTuft; member++) {
                int index = ray * membersPerTuft + member;
                cluster[member] = Dandelion.tip(index, firstHoldTick);
                Dandelion later = Dandelion.tip(index, lastHoldTick);
                require(sameBits(
                        point(cluster[member].x(), cluster[member].y(), cluster[member].z()),
                        point(later.x(), later.y(), later.z())),
                    "ray " + ray + " should hold its shape through tick " + lastHoldTick);
            }

            for (int a = 0; a < membersPerTuft; a++) {
                for (int b = a + 1; b < membersPerTuft; b++) {
                    double dx = cluster[a].x() - cluster[b].x();
                    double dy = cluster[a].y() - cluster[b].y();
                    double dz = cluster[a].z() - cluster[b].z();
                    double separation = StrictMath.sqrt(dx * dx + dy * dy + dz * dz);
                    require(separation <= 0.6,
                        "ray " + ray + " tuft members separate by " + separation + " at tick " + firstHoldTick);
                }
            }
        }

        double heldAverageY = 0.0;
        double lateAverageY = 0.0;
        for (int i = 0; i < Dandelion.TIPS; i++) {
            heldAverageY += Dandelion.tip(i, lastHoldTick).y() / Dandelion.TIPS;
            lateAverageY += Dandelion.tip(i, Dandelion.TICKS).y() / Dandelion.TIPS;
        }
        System.out.println("      mean tuft height: " + heldAverageY + " -> " + lateAverageY);
        require(lateAverageY > heldAverageY + 0.5,
            "tufts should drift upward near the end of the burst");
    }

    private static void heartSilhouette() {
        for (int i = 0; i < Heart.TIPS; i++) {
            Heart a = Heart.tip(i, Heart.TICKS);
            Heart mirror = Heart.tip((Heart.TIPS - i) % Heart.TIPS, Heart.TICKS);
            near(mirror.x(), -a.x(), "heart mirror x symmetry at tip " + i);
            near(mirror.y(), a.y(), "heart mirror y symmetry at tip " + i);
        }
        require(Heart.tip(0, Heart.TICKS).y() > Heart.tip(Heart.TIPS / 2, Heart.TICKS).y(),
            "heart cleft should be above its pointed bottom");
    }

    private static double[] point(double x, double y, double z) {
        return new double[] {x, y, z};
    }

    private ShapesFigureTest() {
    }
}
