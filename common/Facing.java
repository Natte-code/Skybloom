package dev.skybloom;

/**
 * Local +z faces the viewer, +y is up. Compute yaw once at launch and reuse it
 * for each local tip before adding the burst centre. East (+x) needs +pi/2,
 * north (-z) needs a half turn. These are radians, not Minecraft yaw degrees.
 */
public final class Facing {
    private Facing() {}

    /** Returns zero for coincident horizontal positions or non-finite coordinates. */
    public static double yawTowards(double fromX, double fromZ, double toX, double toZ) {
        if (!Double.isFinite(fromX) || !Double.isFinite(fromZ)
                || !Double.isFinite(toX) || !Double.isFinite(toZ)
                || (fromX == toX && fromZ == toZ)) return 0;
        double dx = toX - fromX, dz = toZ - fromZ;
        // Opposite finite extremes can overflow on subtraction.
        if (!Double.isFinite(dx) || !Double.isFinite(dz)) {
            dx = toX * 0.5 - fromX * 0.5;
            dz = toZ * 0.5 - fromZ * 0.5;
        }
        return StrictMath.atan2(dx, dz);
    }

    /** Rotates about +y into caller-owned scratch space out[0..2] in x,y,z order. */
    public static void rotate(double yaw, double x, double y, double z, double[] out) {
        double sin = StrictMath.sin(yaw), cos = StrictMath.cos(yaw);
        out[0] = x * cos + z * sin;
        out[1] = y;
        out[2] = z * cos - x * sin;
    }
}
