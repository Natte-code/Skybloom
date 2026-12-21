import dev.skybloom.Facing;
import java.util.Arrays;

public final class FacingTest {
    private static void near(double actual, double expected) {
        if (!(StrictMath.abs(actual - expected) <= 1e-12)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }

    private static void direction(double dx, double dz, double expectedYaw) {
        double yaw = Facing.yawTowards(12, -9, 12 + dx, -9 + dz);
        near(yaw, expectedYaw);
        double[] out = new double[3];
        Facing.rotate(yaw, 0, 0, 1, out);
        double length = StrictMath.hypot(dx, dz);
        near(out[0], dx / length);
        near(out[1], 0);
        near(out[2], dz / length);
        Facing.rotate(yaw, 1, 0, 0, out);
        near(out[0], dz / length);
        near(out[2], -dx / length);
    }

    public static void main(String[] args) {
        direction(0, 1, 0);
        direction(1, 0, StrictMath.PI / 2);
        direction(0, -1, StrictMath.PI);
        direction(-1, 0, -StrictMath.PI / 2);
        direction(3, -4, StrictMath.PI - StrictMath.atan(0.75));
        near(Facing.yawTowards(2, 3, 2, 3), 0);
        double m = Double.MAX_VALUE;
        near(Facing.yawTowards(-m, 0, m, m), StrictMath.atan(2));
        for (double bad : new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            near(Facing.yawTowards(bad, 2, 3, 4), 0);
            near(Facing.yawTowards(1, bad, 3, 4), 0);
            near(Facing.yawTowards(1, 2, bad, 4), 0);
            near(Facing.yawTowards(1, 2, 3, bad), 0);
        }
        double[] a = new double[3], b = new double[3];
        for (int i = -64; i <= 64; i++) {
            double yaw = Facing.yawTowards(3, 7, i, 2);
            double repeat = Facing.yawTowards(3, 7, i, 2);
            Facing.rotate(yaw, 3, -2, 5, a);
            Facing.rotate(repeat, 3, -2, 5, b);
            near(a[1], -2);
            near(a[0]*a[0] + a[1]*a[1] + a[2]*a[2], 38);
            if (Double.doubleToLongBits(yaw) != Double.doubleToLongBits(repeat)
                    || !Arrays.equals(a, b)) throw new AssertionError("Non-deterministic at " + i);
        }
        System.out.println("FacingTest: all tests passed");
    }
}
