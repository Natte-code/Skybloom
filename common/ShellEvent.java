package dev.skybloom;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * One shot from a cake or a mortar: where it leaves, where it bursts and when. The server sends
 * this once, as the shot is fired; the client works out the tail, the burst and the sounds.
 *
 * <p>Wire format, big-endian, at most {@value #MAX_ENCODED_SIZE} bytes: version (1), caliber (1),
 * rise (1), launch tick (8), start x, y, z (3 x 8), burst x, y, z (3 x 8), star. {@link #decode}
 * rejects anything else.
 *
 * @param launchTick game tick it leaves the tube
 * @param rise       ticks until it bursts, {@code 1..}{@value #MAX_RISE}
 */
public record ShellEvent(Caliber caliber, Star star, double fromX, double fromY, double fromZ,
                         double x, double y, double z, long launchTick, int rise) {
    public static final int VERSION = 1;
    public static final int MAX_RISE = 100;
    /** Furthest a shot may fly, so a bad packet cannot draw a tail across the world. */
    static final double MAX_FLIGHT = 256;
    public static final int MAX_ENCODED_SIZE = 3 + Long.BYTES + 6 * Double.BYTES + Star.MAX_ENCODED_SIZE;

    /** @throws IllegalArgumentException if a value is out of range or the shape cannot be drawn */
    public ShellEvent {
        if (caliber == null) throw new NullPointerException("caliber");
        if (rise < 1 || rise > MAX_RISE) throw new IllegalArgumentException("rise must be 1.." + MAX_RISE + " but was " + rise);
        // Same limits as every other burst.
        new LaunchEvent(star.shape(), fromX, fromY, fromZ, launchTick, 0, star);
        new LaunchEvent(star.shape(), x, y, z, launchTick, 0, star);
        double dx = x - fromX, dy = y - fromY, dz = z - fromZ;
        if (dx * dx + dy * dy + dz * dz > MAX_FLIGHT * MAX_FLIGHT) throw new IllegalArgumentException("flies too far");
    }

    /**
     * A shot from a tube.
     *
     * @param yaw    the way the box faces, in Minecraft degrees
     * @param tilt   degrees from straight up, positive to the right of someone looking along yaw
     * @param height blocks it flies
     */
    public static ShellEvent fire(Caliber caliber, Star star, double x, double y, double z, double yaw, double tilt,
                                  double height, long now, int rise) {
        double turn = Math.toRadians(yaw), lean = Math.toRadians(tilt);
        double side = Math.sin(lean) * height;
        return new ShellEvent(caliber, star, x, y, z, x - Math.cos(turn) * side, y + Math.cos(lean) * height,
            z - Math.sin(turn) * side, now, rise);
    }

    /** Everything in a mortar's shell, leaning like {@link #fire}. What would leave the world is left out. */
    public static List<ShellEvent> salvo(Caliber caliber, Rocket shell, double x, double y, double z, double yaw, double tilt, long now) {
        List<ShellEvent> shots = new ArrayList<>();
        for (int stage = 0; stage < shell.stages().size(); stage++) {
            for (Star star : shell.stages().get(stage)) {
                try {
                    shots.add(fire(caliber, star, x, y, z, yaw, tilt, caliber.height + 6 * stage, now, caliber.rise + stage * Rocket.STAGE_GAP_TICKS));
                } catch (IllegalArgumentException outsideTheWorld) {
                    // The others still fly.
                }
            }
        }
        return shots;
    }

    /** The same shot bursting early, where something was in its way. */
    public ShellEvent stoppedAt(double hitX, double hitY, double hitZ) {
        double whole = distance(x, y, z), part = distance(hitX, hitY, hitZ);
        // It slows down on the way up, see progress(), so half the way takes less than half the time.
        double share = whole == 0 ? 1 : 1 - Math.sqrt(Math.max(0, 1 - part / whole));
        return new ShellEvent(caliber, star, fromX, fromY, fromZ, hitX, hitY, hitZ, launchTick,
            Math.max(1, (int) Math.round(rise * Math.min(1, share))));
    }

    private double distance(double toX, double toY, double toZ) {
        double dx = toX - fromX, dy = toY - fromY, dz = toZ - fromZ;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public long burstTick() {
        return launchTick + rise;
    }

    /** Share of the way covered this many ticks after launch: fast at first, still at the top. */
    static double progress(double ticks, int rise) {
        double left = 1 - Math.max(0, Math.min(1, ticks / rise));
        return 1 - left * left;
    }

    public byte[] encode() {
        ByteBuffer out = ByteBuffer.allocate(3 + Long.BYTES + 6 * Double.BYTES + star.encodedSize());
        out.put((byte) VERSION).put((byte) caliber.ordinal()).put((byte) rise).putLong(launchTick)
            .putDouble(fromX).putDouble(fromY).putDouble(fromZ).putDouble(x).putDouble(y).putDouble(z);
        star.encode(out);
        return out.array();
    }

    /** @throws IllegalArgumentException for anything {@link #encode} would not have written */
    public static ShellEvent decode(byte[] data) {
        if (data.length > MAX_ENCODED_SIZE) throw new IllegalArgumentException("too long: " + data.length);
        ByteBuffer in = ByteBuffer.wrap(data);
        try {
            int version = in.get() & 0xFF;
            if (version != VERSION) throw new IllegalArgumentException("unsupported version " + version);
            int caliber = in.get() & 0xFF;
            if (caliber >= Caliber.values().length) throw new IllegalArgumentException("unknown caliber " + caliber);
            int rise = in.get() & 0xFF;
            long tick = in.getLong();
            double fromX = in.getDouble(), fromY = in.getDouble(), fromZ = in.getDouble();
            double x = in.getDouble(), y = in.getDouble(), z = in.getDouble();
            Star star = Star.decode(in);
            if (in.hasRemaining()) throw new IllegalArgumentException(in.remaining() + " trailing bytes");
            return new ShellEvent(Caliber.values()[caliber], star, fromX, fromY, fromZ, x, y, z, tick, rise);
        } catch (BufferUnderflowException e) {
            throw new IllegalArgumentException("truncated shell", e);
        }
    }
}
