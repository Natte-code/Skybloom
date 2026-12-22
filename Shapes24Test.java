/*
 * Based on Skybloom by Natte-code (@Natte-code): https://github.com/Natte-code/Skybloom
 * Licensed under Skybloom License 1.0; see LICENSE.
 */

import dev.skybloom.Butterfly;
import dev.skybloom.Brocade;
import dev.skybloom.Chrysanthemum;
import dev.skybloom.Crown;
import dev.skybloom.Echo;
import dev.skybloom.Jellyfish;
import dev.skybloom.Vortex;
import dev.skybloom.Waterfall;

import java.util.ArrayList;
import java.util.List;

/** Standalone contract and silhouette tests for the eight new forms. */
public final class Shapes24Test {
    private static final double MAX_RADIUS = 12.0;
    private static final List<String> FAILED = new ArrayList<>();
    private static int executed;

    private interface Figure {
        String name();
        int tips();
        int ticks();
        double[] at(int index, int tick);
    }

    private static final Figure[] FIGURES = {
        new Figure() {
            public String name() { return "Brocade"; }
            public int tips() { return Brocade.TIPS; }
            public int ticks() { return Brocade.TICKS; }
            public double[] at(int i, int t) { Brocade p = Brocade.tip(i, t); return new double[] {p.x(), p.y(), p.z()}; }
        },
        new Figure() {
            public String name() { return "Jellyfish"; }
            public int tips() { return Jellyfish.TIPS; }
            public int ticks() { return Jellyfish.TICKS; }
            public double[] at(int i, int t) { Jellyfish p = Jellyfish.tip(i, t); return new double[] {p.x(), p.y(), p.z()}; }
        },
        new Figure() {
            public String name() { return "Waterfall"; }
            public int tips() { return Waterfall.TIPS; }
            public int ticks() { return Waterfall.TICKS; }
            public double[] at(int i, int t) { Waterfall p = Waterfall.tip(i, t); return new double[] {p.x(), p.y(), p.z()}; }
        },
        new Figure() {
            public String name() { return "Chrysanthemum"; }
            public int tips() { return Chrysanthemum.TIPS; }
            public int ticks() { return Chrysanthemum.TICKS; }
            public double[] at(int i, int t) { Chrysanthemum p = Chrysanthemum.tip(i, t); return new double[] {p.x(), p.y(), p.z()}; }
        },
        new Figure() {
            public String name() { return "Echo"; }
            public int tips() { return Echo.TIPS; }
            public int ticks() { return Echo.TICKS; }
            public double[] at(int i, int t) { Echo p = Echo.tip(i, t); return new double[] {p.x(), p.y(), p.z()}; }
        },
        new Figure() {
            public String name() { return "Butterfly"; }
            public int tips() { return Butterfly.TIPS; }
            public int ticks() { return Butterfly.TICKS; }
            public double[] at(int i, int t) { Butterfly p = Butterfly.tip(i, t); return new double[] {p.x(), p.y(), p.z()}; }
        },
        new Figure() {
            public String name() { return "Crown"; }
            public int tips() { return Crown.TIPS; }
            public int ticks() { return Crown.TICKS; }
            public double[] at(int i, int t) { Crown p = Crown.tip(i, t); return new double[] {p.x(), p.y(), p.z()}; }
        },
        new Figure() {
            public String name() { return "Vortex"; }
            public int tips() { return Vortex.TIPS; }
            public int ticks() { return Vortex.TICKS; }
            public double[] at(int i, int t) { Vortex p = Vortex.tip(i, t); return new double[] {p.x(), p.y(), p.z()}; }
        }
    };

    private interface Body {
        void run() throws Exception;
    }

    public static void main(String[] args) {
        for (Figure figure : FIGURES) {
            test(figure.name() + ": constants", () -> constants(figure));
            test(figure.name() + ": finite coordinates, radius and positive zero", () -> bounds(figure));
            test(figure.name() + ": exact positive-zero origin", () -> origin(figure));
            test(figure.name() + ": invalid indices and ticks", () -> invalidInputs(figure));
            test(figure.name() + ": deterministic positions", () -> deterministic(figure));
        }
        test("Brocade: rays form strands that droop late", Shapes24Test::brocadeSilhouette);
        test("Jellyfish: raised bell above six hanging tentacles", Shapes24Test::jellyfishSilhouette);
        test("Waterfall: stable width and descending curtain", Shapes24Test::waterfallSilhouette);
        test("Chrysanthemum: dense, nearly spherical shell", Shapes24Test::chrysanthemumSilhouette);
        test("Echo: delayed, smaller, offset afterimage", Shapes24Test::echoSilhouette);
        test("Butterfly: mirrored upper and lower wings around a body", Shapes24Test::butterflySilhouette);
        test("Crown: five peaks over a broad base", Shapes24Test::crownSilhouette);
        test("Vortex: rotating arms taper from high centre to low rim", Shapes24Test::vortexSilhouette);

        System.out.println();
        if (FAILED.isEmpty()) {
            System.out.println("All " + executed + " tests passed.");
        } else {
            System.out.println(FAILED.size() + " of " + executed + " tests FAILED: " + FAILED);
            System.exit(1);
        }
    }

    private static void test(String name, Body body) {
        executed++;
        try {
            body.run();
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
        double largest = 0.0;
        for (int index = 0; index < figure.tips(); index++) {
            for (int tick = 0; tick <= figure.ticks(); tick++) {
                double[] point = figure.at(index, tick);
                for (int axis = 0; axis < 3; axis++) {
                    require(Double.isFinite(point[axis]),
                        figure.name() + " non-finite coordinate at tip " + index + ", tick " + tick);
                    if (point[axis] == 0.0) {
                        require(Double.doubleToRawLongBits(point[axis]) == Double.doubleToRawLongBits(0.0),
                            figure.name() + " returned -0.0 at tip " + index + ", tick " + tick);
                    }
                }
                double radius = length(point);
                largest = StrictMath.max(largest, radius);
                require(radius <= MAX_RADIUS,
                    figure.name() + " exceeds radius 12 at tip " + index + ", tick " + tick + ": " + radius);
            }
        }
        System.out.println("      maximum sampled radius: " + largest);
    }

    private static void origin(Figure figure) {
        for (int index = 0; index < figure.tips(); index++) {
            double[] point = figure.at(index, 0);
            require(sameBits(point, new double[] {0.0, 0.0, 0.0}),
                figure.name() + " tip " + index + " does not start at exact +0.0");
        }
    }

    private static void invalidInputs(Figure figure) {
        expectIllegal(figure, -1, 0, -1);
        expectIllegal(figure, figure.tips(), 0, figure.tips());
        expectIllegal(figure, Integer.MIN_VALUE, 0, Integer.MIN_VALUE);
        expectIllegal(figure, Integer.MAX_VALUE, 0, Integer.MAX_VALUE);
        expectIllegal(figure, 0, -1, -1);
        expectIllegal(figure, 0, figure.ticks() + 1, figure.ticks() + 1);
        expectIllegal(figure, 0, Integer.MIN_VALUE, Integer.MIN_VALUE);
        expectIllegal(figure, 0, Integer.MAX_VALUE, Integer.MAX_VALUE);
    }

    private static void expectIllegal(Figure figure, int index, int tick, int badValue) {
        try {
            figure.at(index, tick);
        } catch (IllegalArgumentException expected) {
            require(expected.getMessage() != null && expected.getMessage().contains(Integer.toString(badValue)),
                figure.name() + " exception omitted invalid value " + badValue);
            return;
        }
        throw new AssertionError(figure.name() + ".tip(" + index + ", " + tick + ") should throw");
    }

    private static void deterministic(Figure figure) {
        for (int index = 0; index < figure.tips(); index++) {
            for (int tick = 0; tick <= figure.ticks(); tick++) {
                require(sameBits(figure.at(index, tick), figure.at(index, tick)),
                    figure.name() + " changed bits at tip " + index + ", tick " + tick);
            }
        }
    }

    private static boolean sameBits(double[] first, double[] second) {
        for (int axis = 0; axis < 3; axis++) {
            if (Double.doubleToRawLongBits(first[axis]) != Double.doubleToRawLongBits(second[axis])) {
                return false;
            }
        }
        return true;
    }

    private static double length(double[] point) {
        return StrictMath.sqrt(point[0] * point[0] + point[1] * point[1] + point[2] * point[2]);
    }

    private static void brocadeSilhouette() {
        double heldMeanY = meanY(Brocade.TIPS, 14, (i, t) -> Brocade.tip(i, t).y());
        double lateMeanY = meanY(Brocade.TIPS, Brocade.TICKS, (i, t) -> Brocade.tip(i, t).y());
        require(lateMeanY < heldMeanY - 0.5,
            "outer strands should droop after the shell has opened: " + heldMeanY + " -> " + lateMeanY);

        for (int ray = 0; ray < Brocade.TIPS / 4; ray++) {
            double previous = 0.0;
            for (int sample = 0; sample < 4; sample++) {
                Brocade point = Brocade.tip(ray * 4 + sample, 14);
                double radius = length(new double[] {point.x(), point.y(), point.z()});
                require(radius > previous, "brocade ray " + ray + " samples should move outward");
                previous = radius;
            }
        }
    }

    private static void jellyfishSilhouette() {
        double bellMeanY = 0.0;
        for (int i = 0; i < 12; i++) {
            bellMeanY += Jellyfish.tip(i, Jellyfish.TICKS).y() / 12.0;
        }
        double tentacleMeanY = meanY(Jellyfish.TIPS - 12, Jellyfish.TICKS,
            (i, t) -> Jellyfish.tip(i + 12, t).y());
        double lowest = Double.POSITIVE_INFINITY;
        for (int i = 12; i < Jellyfish.TIPS; i++) {
            lowest = StrictMath.min(lowest, Jellyfish.tip(i, Jellyfish.TICKS).y());
        }
        require(bellMeanY > 2.0, "bell should sit above the origin: " + bellMeanY);
        require(tentacleMeanY < -3.0, "tentacles should hang below the bell: " + tentacleMeanY);
        require(lowest < -7.0, "tentacle tips should extend down: " + lowest);
    }

    private static void waterfallSilhouette() {
        Waterfall spread = Waterfall.tip(0, 14);
        Waterfall end = Waterfall.tip(0, Waterfall.TICKS);
        require(Double.doubleToRawLongBits(spread.x()) == Double.doubleToRawLongBits(end.x()),
            "waterfall width should stop spreading after tick 14");
        require(end.y() < Waterfall.tip(0, 20).y() - 2.4,
            "waterfall stream should descend after spreading");
        require(StrictMath.abs(end.z()) < 0.46, "waterfall should remain a thin curtain in depth");
    }

    private static void chrysanthemumSilhouette() {
        double minimum = Double.POSITIVE_INFINITY;
        double maximum = 0.0;
        double highest = Double.NEGATIVE_INFINITY;
        double lowest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < Chrysanthemum.TIPS; i++) {
            Chrysanthemum point = Chrysanthemum.tip(i, Chrysanthemum.TICKS);
            double radius = length(new double[] {point.x(), point.y(), point.z()});
            minimum = StrictMath.min(minimum, radius);
            maximum = StrictMath.max(maximum, radius);
            highest = StrictMath.max(highest, point.y());
            lowest = StrictMath.min(lowest, point.y());
        }
        require(minimum > 8.0 && maximum < 8.9, "chrysanthemum should form a full outer shell");
        require(maximum - minimum < 0.8, "chrysanthemum shell should stay nearly spherical");
        require(highest > 7.5 && lowest < -7.5, "shell should reach both vertical poles");
    }

    private static void echoSilhouette() {
        Echo delayedAtEight = Echo.tip(24, 8);
        require(sameBits(
                new double[] {delayedAtEight.x(), delayedAtEight.y(), delayedAtEight.z()},
                new double[] {0.0, 0.0, 0.0}),
            "echo shell should still be at the origin on its delay tick");
        Echo delayedAtNine = Echo.tip(24, 9);
        require(length(new double[] {delayedAtNine.x(), delayedAtNine.y(), delayedAtNine.z()}) > 0.0,
            "echo shell should begin after its delay");

        double firstCenterX = meanCoordinate(0, 24, i -> Echo.tip(i, Echo.TICKS).x());
        double echoCenterX = meanCoordinate(24, 24, i -> Echo.tip(i, Echo.TICKS).x());
        double firstRadius = meanCenteredRadius(0, 24, Echo.TICKS, firstCenterX,
            meanCoordinate(0, 24, i -> Echo.tip(i, Echo.TICKS).y()));
        double echoCenterY = meanCoordinate(24, 24, i -> Echo.tip(i, Echo.TICKS).y());
        double echoRadius = meanCenteredRadius(24, 24, Echo.TICKS, echoCenterX, echoCenterY);
        require(echoCenterX - firstCenterX > 2.0, "afterimage should be visibly offset");
        require(firstRadius - echoRadius > 1.5, "afterimage shell should be smaller");
    }

    private static void butterflySilhouette() {
        for (int i = 1; i < 20; i++) {
            Butterfly left = Butterfly.tip(i, Butterfly.TICKS);
            Butterfly right = Butterfly.tip(40 - i, Butterfly.TICKS);
            near(left.x(), -right.x(), "butterfly mirrored x at outline sample " + i);
            near(left.y(), right.y(), "butterfly mirrored y at outline sample " + i);
        }
        Butterfly upperWing = Butterfly.tip(5, Butterfly.TICKS);
        Butterfly lowerWing = Butterfly.tip(15, Butterfly.TICKS);
        require(Butterfly.tip(0, Butterfly.TICKS).y() < upperWing.y(),
            "top notch should separate the two upper wings");
        require(upperWing.x() > 4.5 && lowerWing.x() > 4.5,
            "upper and lower wings should extend outward");
        require(upperWing.y() > 0.0 && lowerWing.y() < 0.0,
            "outline should contain upper and lower wings");
        for (int i = 40; i < Butterfly.TIPS; i++) {
            Butterfly body = Butterfly.tip(i, Butterfly.TICKS);
            near(body.x(), 0.0, "body should lie on the centre line");
        }
        near(Butterfly.tip(40, Butterfly.TICKS).y(), -Butterfly.tip(47, Butterfly.TICKS).y(),
            "body should be vertically centred");
    }

    private static void crownSilhouette() {
        int[] peakIndices = {8, 16, 24, 32, 40};
        for (int i = 0; i < peakIndices.length; i++) {
            double peakY = Crown.tip(peakIndices[i], Crown.TICKS).y();
            require(peakY > 2.9, "crown peak " + i + " should rise above the band");
        }
        for (int valley : new int[] {12, 20, 28, 36}) {
            require(Crown.tip(valley, Crown.TICKS).y() < 0.21,
                "crown valleys should fall between the teeth");
        }
        double baseWidth = Crown.tip(4, Crown.TICKS).x() - Crown.tip(0, Crown.TICKS).x();
        require(baseWidth > 9.5, "crown should have a broad base: " + baseWidth);
        near(Crown.tip(8, Crown.TICKS).x(), -Crown.tip(40, Crown.TICKS).x(),
            "outer crown peaks should mirror");
    }

    private static void vortexSilhouette() {
        for (int arm = 0; arm < 3; arm++) {
            Vortex inner = Vortex.tip(arm * 16, Vortex.TICKS);
            Vortex outer = Vortex.tip(arm * 16 + 15, Vortex.TICKS);
            require(horizontal(inner) < horizontal(outer), "vortex arms should widen toward their rims");
            require(inner.y() > outer.y(), "vortex arms should descend toward their rims");
        }
        Vortex early = Vortex.tip(15, 10);
        Vortex late = Vortex.tip(15, 30);
        double earlyAngle = StrictMath.atan2(early.z(), early.x());
        double lateAngle = StrictMath.atan2(late.z(), late.x());
        double turn = StrictMath.abs(StrictMath.IEEEremainder(lateAngle - earlyAngle, 2.0 * StrictMath.PI));
        require(turn > 1.3, "vortex should visibly rotate over time: " + turn);
    }

    private interface Coordinate {
        double get(int index, int tick);
    }

    private interface Scalar {
        double get(int index);
    }

    private static double meanY(int count, int tick, Coordinate coordinate) {
        double sum = 0.0;
        for (int i = 0; i < count; i++) {
            sum += coordinate.get(i, tick) / count;
        }
        return sum;
    }

    private static double meanCoordinate(int firstIndex, int count, Scalar coordinate) {
        double sum = 0.0;
        for (int i = 0; i < count; i++) {
            sum += coordinate.get(firstIndex + i) / count;
        }
        return sum;
    }

    private static double meanCenteredRadius(
        int firstIndex, int count, int tick, double centerX, double centerY
    ) {
        double sum = 0.0;
        for (int i = 0; i < count; i++) {
            Echo point = Echo.tip(firstIndex + i, tick);
            double dx = point.x() - centerX;
            double dy = point.y() - centerY;
            double dz = point.z();
            sum += StrictMath.sqrt(dx * dx + dy * dy + dz * dz) / count;
        }
        return sum;
    }

    private static double horizontal(Vortex point) {
        return StrictMath.hypot(point.x(), point.z());
    }

    private static void near(double actual, double expected, String message) {
        require(StrictMath.abs(actual - expected) <= 1e-10,
            message + ": expected " + expected + ", got " + actual);
    }

    private Shapes24Test() {
    }
}
