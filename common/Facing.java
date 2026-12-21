package dev.skybloom;

/**
 * Turns flat shapes (a heart, a star) towards whoever is watching, so they never show up as a
 * thin line. Local +x is the viewer's right, +y is up and +z points at the viewer.
 *
 * <p>Yaw alone is not enough: a rocket usually bursts almost straight above the player who fired
 * it, where a shape that only turns about the vertical axis is seen exactly edge-on. The basis
 * therefore tilts as well. It is computed once per burst, so a shape does not follow the player
 * around while it is in the sky.
 */
public final class Facing {
    /** Below this share of horizontal distance the viewer is treated as standing underneath. */
    private static final double OVERHEAD = 0.25;

    private Facing() {}

    /**
     * An orthonormal basis as {@code {right xyz, up xyz, towards-viewer xyz}}.
     *
     * @param viewerYaw the viewer's Minecraft yaw in degrees (0 = south, 90 = west). It decides
     *                  which way is up when the burst is overhead or below, where the direction
     *                  between the two points says nothing about it.
     * @return the identity basis if the points coincide or anything is not finite
     */
    public static double[] basis(double burstX, double burstY, double burstZ,
                                 double eyeX, double eyeY, double eyeZ, double viewerYaw) {
        double nx = eyeX - burstX, ny = eyeY - burstY, nz = eyeZ - burstZ;
        double length = StrictMath.sqrt(nx * nx + ny * ny + nz * nz);
        if (!Double.isFinite(length) || length < 1e-9 || !Double.isFinite(viewerYaw)) {
            return new double[] {1, 0, 0, 0, 1, 0, 0, 0, 1};
        }
        nx /= length;
        ny /= length;
        nz /= length;
        double rx = nz, ry = 0, rz = -nx; // horizontal, to the right of someone looking back along n
        double horizontal = StrictMath.sqrt(rx * rx + rz * rz);
        if (horizontal < OVERHEAD) {
            double yaw = StrictMath.toRadians(viewerYaw);
            rx = -StrictMath.cos(yaw);
            rz = -StrictMath.sin(yaw);
            double along = rx * nx + rz * nz; // make it perpendicular to n
            rx -= along * nx;
            ry = -along * ny;
            rz -= along * nz;
            horizontal = StrictMath.sqrt(rx * rx + ry * ry + rz * rz);
        }
        rx /= horizontal;
        ry /= horizontal;
        rz /= horizontal;
        return new double[] {
            rx, ry, rz,
            ny * rz - nz * ry, nz * rx - nx * rz, nx * ry - ny * rx,
            nx, ny, nz};
    }
}
