package dev.skybloom;

/**
 * Where a show stands in a world, and which way its audience looks.
 *
 * @param dimension the world's id, for example {@code minecraft:overworld}
 * @param yaw       in Minecraft degrees: 0 is south, 90 is west
 */
public record ShowPlace(String dimension, double x, double y, double z, double yaw) {
    public ShowPlace {
        if (dimension.isEmpty() || dimension.length() > 256) throw new IllegalArgumentException("dimension");
        if (!(Math.abs(x) <= LaunchEvent.MAX_HORIZONTAL && Math.abs(y) <= LaunchEvent.MAX_VERTICAL && Math.abs(z) <= LaunchEvent.MAX_HORIZONTAL)) {
            throw new IllegalArgumentException("outside the world");
        }
        if (!Double.isFinite(yaw)) throw new IllegalArgumentException("yaw");
        yaw = ((yaw % 360) + 360) % 360;
    }

    /** Facing straight along the blocks, which is easier to build a show around. */
    public ShowPlace squared() {
        return new ShowPlace(dimension, x, y, z, Math.round(yaw / 90) * 90);
    }

    public ShowPlace at(double newX, double newY, double newZ) {
        return new ShowPlace(dimension, newX, newY, newZ, yaw);
    }

    /** World coordinates of a place in the show. */
    public double[] world(double right, double up, double forward) {
        double[] turned = turn(right, forward);
        return new double[] {x + turned[0], y + up, z + turned[1]};
    }

    /** A direction or velocity in the world. */
    public double[] direction(double right, double up, double forward) {
        double[] turned = turn(right, forward);
        return new double[] {turned[0], up, turned[1]};
    }

    /** The opposite of {@link #world}: right, up and forward. */
    public double[] local(double worldX, double worldY, double worldZ) {
        double angle = Math.toRadians(yaw), sin = Math.sin(angle), cos = Math.cos(angle);
        double dx = worldX - x, dz = worldZ - z;
        return new double[] {-dx * cos - dz * sin, worldY - y, -dx * sin + dz * cos};
    }

    private double[] turn(double right, double forward) {
        double angle = Math.toRadians(yaw), sin = Math.sin(angle), cos = Math.cos(angle);
        return new double[] {-right * cos - forward * sin, -right * sin + forward * cos};
    }
}
