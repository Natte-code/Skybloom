package dev.skybloom;

import java.util.ArrayList;
import java.util.List;

/**
 * Shapes drawn in lines: a cube, a spruce, a moon, a bolt of lightning and a dragon. Each is a list
 * of points at even distances that start in the middle and open together.
 */
public final class Figures {
    public record Point(double x, double y, double z) {}

    public static final int TICKS = 40;
    private static final double OPEN = -StrictMath.expm1(-TICKS / 8.0);

    public static final List<Point> CUBE = cube(), SPRUCE = spruce(), MOON = moon(), LIGHTNING = lightning(), DRAGON = dragon();

    private Figures() {}

    /** Where one point of a figure is after some ticks, 0 to {@value #TICKS}. */
    public static Point at(List<Point> figure, int index, int tick) {
        if (index < 0 || index >= figure.size()) throw new IllegalArgumentException("no point " + index);
        if (tick < 0 || tick > TICKS) throw new IllegalArgumentException("no tick " + tick);
        Point p = figure.get(index);
        double open = -StrictMath.expm1(-tick / 8.0) / OPEN;
        return new Point(p.x * open + 0.0, p.y * open + 0.0, p.z * open + 0.0);
    }

    /** Only the twelve edges, turned so that one sees it is a cube and not a square. */
    private static List<Point> cube() {
        List<Point> points = new ArrayList<>();
        double half = 4.6, yaw = 0.55, pitch = 0.42;
        List<Point> turned = new ArrayList<>();
        int parts = 6;
        for (int corner = 0; corner < 8; corner++) {
            double[] from = new double[3];
            for (int axis = 0; axis < 3; axis++) from[axis] = (corner >> axis & 1) == 0 ? -half : half;
            points.add(new Point(from[0], from[1], from[2]));
            for (int axis = 0; axis < 3; axis++) {
                if (from[axis] > 0) continue;
                for (int i = 1; i < parts; i++) {
                    double[] p = from.clone();
                    p[axis] += 2 * half * i / parts;
                    points.add(new Point(p[0], p[1], p[2]));
                }
            }
        }
        for (Point p : points) {
            double x = p.x * StrictMath.cos(yaw) - p.z * StrictMath.sin(yaw), z = p.x * StrictMath.sin(yaw) + p.z * StrictMath.cos(yaw);
            turned.add(new Point(x, p.y * StrictMath.cos(pitch) - z * StrictMath.sin(pitch), p.y * StrictMath.sin(pitch) + z * StrictMath.cos(pitch)));
        }
        return List.copyOf(turned);
    }

    /** Three tiers of branches, each wider than the one above, on a short trunk. */
    private static List<Point> spruce() {
        List<Point> points = new ArrayList<>();
        for (int side = -1; side <= 1; side += 2) {
            line(points, 0.9, side, 0, 8, 2.9, 3.6, 1.2, 3.6, 4.2, -0.6, 2, -0.6, 5.5, -5, 0.8, -5, 0.8, -7.6);
        }
        line(points, 0.8, 1, -0.4, -7.6, 0.4, -7.6);
        return List.copyOf(points);
    }

    /** A crescent of three rows, so that it glows as an area. */
    private static List<Point> moon() {
        List<Point> points = new ArrayList<>();
        double outer = 7.5, inner = 6.2, away = 3.6, tilt = 0.35;
        // Where the two circles cross are the horns.
        double cross = (outer * outer - inner * inner + away * away) / (2 * away);
        double out = StrictMath.acos(cross / outer), in = StrictMath.acos((cross - away) / inner);
        for (int row = 0; row < 3; row++) {
            int count = 32 - 6 * row;
            for (int i = 0; i < count; i++) {
                double along = (i + 0.5 * row / 2) / (count - 1 + 0.5 * row);
                double a = out + (StrictMath.TAU - 2 * out) * along, b = in + (StrictMath.TAU - 2 * in) * along;
                double x = outer * StrictMath.cos(a) * (2 - row) / 2 + (away + inner * StrictMath.cos(b)) * row / 2;
                double y = outer * StrictMath.sin(a) * (2 - row) / 2 + inner * StrictMath.sin(b) * row / 2;
                points.add(new Point(x * StrictMath.cos(tilt) - y * StrictMath.sin(tilt), x * StrictMath.sin(tilt) + y * StrictMath.cos(tilt), 0));
            }
        }
        return List.copyOf(points);
    }

    /** The outline of a thick bolt. */
    private static List<Point> lightning() {
        List<Point> points = new ArrayList<>();
        line(points, 0.65, 1, -0.6, 8, 3.4, 8, 1.1, 2, 4.2, 2, -2.8, -8, -0.6, -1.2, -3.8, -1.2, -0.6, 8);
        return List.copyOf(points);
    }

    /** Spread wings with fingers, a horned head and a tail that ends in a barb. */
    private static List<Point> dragon() {
        List<Point> points = new ArrayList<>();
        for (int side = -1; side <= 1; side += 2) {
            line(points, 1.05, side, 0.6, 1, 4.2, 4.9, 9.8, 4.1, 7.8, 1.4, 7.2, -1.6, 5, 0, 3.6, -2.7, 2, -0.9, 0.5, -1.8);
            line(points, 1.2, side, 4.4, 3.9, 5, 1);
            line(points, 0.95, side, 0, 4.4, 1.5, 5.4, 0.6, 7.9, 0, 8.3);
            line(points, 0.9, side, 1.9, 6, 2.9, 7.2);
            line(points, 0.9, side, 1.2, -7.9, 0, -9.4);
        }
        line(points, 0.9, 1, 0, 1, 0, 3.7);
        line(points, 0.9, 1, 0, -2, 0.7, -3.8, -0.5, -5.8, 0, -7.4);
        return List.copyOf(points);
    }

    /** Points about {@code step} apart along a line through these corners, or through their mirror image. */
    private static void line(List<Point> points, double step, int side, double... corners) {
        int last = corners.length - 2;
        for (int i = 0; i < last; i += 2) {
            double x = corners[i], y = corners[i + 1], dx = corners[i + 2] - x, dy = corners[i + 3] - y;
            int count = (int) Math.max(1, Math.round(StrictMath.sqrt(dx * dx + dy * dy) / step));
            for (int k = 0; k < count; k++) points.add(new Point(side * (x + dx * k / count), y + dy * k / count, 0));
        }
        // A closed line already has its last corner.
        if (corners[0] != corners[last] || corners[1] != corners[last + 1]) points.add(new Point(side * corners[last], corners[last + 1], 0));
    }
}
