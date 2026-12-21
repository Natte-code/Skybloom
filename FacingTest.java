import dev.skybloom.Facing;
import java.util.Arrays;

public final class FacingTest {
    private static void near(double actual, double expected, String what) {
        if (!(Math.abs(actual - expected) < 1e-9)) throw new AssertionError(what + ": " + actual + " != " + expected);
    }

    private static void vector(double[] b, int at, double x, double y, double z, String what) {
        near(b[at], x, what + " x");
        near(b[at + 1], y, what + " y");
        near(b[at + 2], z, what + " z");
    }

    private static double dot(double[] b, int i, int j) {
        return b[i] * b[j] + b[i + 1] * b[j + 1] + b[i + 2] * b[j + 2];
    }

    public static void main(String[] args) {
        // Level viewers at the four compass points: up stays up, right is the viewer's right.
        double[] south = Facing.basis(5, 9, 5, 5, 9, 25, 180);
        vector(south, 0, 1, 0, 0, "south right");
        vector(south, 3, 0, 1, 0, "south up");
        vector(south, 6, 0, 0, 1, "south normal");
        double[] east = Facing.basis(0, 0, 0, 30, 0, 0, 90);
        vector(east, 0, 0, 0, -1, "east right");
        vector(east, 3, 0, 1, 0, "east up");
        vector(Facing.basis(0, 0, 0, 0, 0, -30, 0), 0, -1, 0, 0, "north right");
        vector(Facing.basis(0, 0, 0, -30, 0, 0, -90), 0, 0, 0, 1, "west right");

        // Straight overhead, facing south and looking up: the top of the shape points behind you.
        double[] above = Facing.basis(0, 40, 0, 0, 0, 0, 0);
        vector(above, 0, -1, 0, 0, "overhead right");
        vector(above, 3, 0, 0, -1, "overhead up");
        vector(above, 6, 0, -1, 0, "overhead normal");

        // Always orthonormal, right-handed and turned at the viewer, from every direction.
        for (int pitch = -90; pitch <= 90; pitch += 3) {
            for (int angle = 0; angle < 360; angle += 7) {
                double p = Math.toRadians(pitch), a = Math.toRadians(angle);
                double x = 30 * Math.cos(p) * Math.sin(a), y = 30 * Math.sin(p), z = 30 * Math.cos(p) * Math.cos(a);
                double[] b = Facing.basis(100, 80, -50, 100 + x, 80 + y, -50 + z, angle * 1.7);
                String at = "pitch " + pitch + " angle " + angle;
                for (int i = 0; i < 9; i += 3) near(dot(b, i, i), 1, at + " unit");
                near(dot(b, 0, 3), 0, at);
                near(dot(b, 0, 6), 0, at);
                near(dot(b, 3, 6), 0, at);
                near((b[6] * x + b[7] * y + b[8] * z) / 30, 1, at + " faces the viewer");
                near(b[0] * (b[4] * b[8] - b[5] * b[7]) - b[1] * (b[3] * b[8] - b[5] * b[6])
                    + b[2] * (b[3] * b[7] - b[4] * b[6]), 1, at + " not mirrored");
                if (Math.abs(pitch) < 75 && !(b[4] > 0)) throw new AssertionError(at + " is upside down");
            }
        }

        double[] identity = {1, 0, 0, 0, 1, 0, 0, 0, 1};
        for (double bad : new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            if (!Arrays.equals(Facing.basis(bad, 0, 0, 1, 1, 1, 0), identity)) throw new AssertionError("bad burst");
            if (!Arrays.equals(Facing.basis(0, 0, 0, 1, bad, 1, 0), identity)) throw new AssertionError("bad eye");
            if (!Arrays.equals(Facing.basis(0, 0, 0, 1, 1, 1, bad), identity)) throw new AssertionError("bad yaw");
        }
        if (!Arrays.equals(Facing.basis(2, 3, 4, 2, 3, 4, 10), identity)) throw new AssertionError("same point");
        System.out.println("FacingTest: all tests passed");
    }
}
