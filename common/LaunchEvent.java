package dev.skybloom;

import java.nio.ByteBuffer;

/**
 * A single request to start one burst on a client.
 *
 * <p>The record validates itself, so an instance is always well-formed. {@link #decode} turns
 * untrusted bytes into an instance or throws {@link IllegalArgumentException}; callers on a
 * network thread should catch that and drop the packet. {@link #isSchedulable} checks timing
 * against the receiver's own game clock, which cannot be known from the bytes alone.
 *
 * <p>Wire format, big-endian, exactly {@value #ENCODED_SIZE} bytes: version (1), effect id (1),
 * x, y, z (3 x 8, IEEE 754), start tick (8), seed (4).
 *
 * @param effect    stable effect id, see {@link #WILLOW} and siblings
 * @param x         world x, finite, within {@value #MAX_HORIZONTAL}
 * @param y         world y, finite, within {@value #MAX_VERTICAL}
 * @param z         world z, finite, within {@value #MAX_HORIZONTAL}
 * @param startTick absolute game tick the burst starts on, {@code >= 0}
 * @param seed      reserved for shapes that use randomness; the current shapes ignore it
 */
public record LaunchEvent(int effect, double x, double y, double z, long startTick, int seed) {
    public static final int VERSION = 1;
    public static final int ENCODED_SIZE = 1 + 1 + 3 * Double.BYTES + Long.BYTES + Integer.BYTES;

    /** Stable ids. They are part of the wire format and never change meaning. */
    public static final int WILLOW = 0;
    public static final int RING = 1;
    public static final int PALM = 2;
    public static final int PEONY = 3;

    public static final double MAX_HORIZONTAL = 30_000_000.0;
    public static final double MAX_VERTICAL = 4096.0;
    /** Furthest a launch may be scheduled ahead of the receiver's clock. */
    public static final int MAX_DELAY_TICKS = 200;

    public LaunchEvent {
        shapeOf(effect);
        requireRange("x", x, MAX_HORIZONTAL);
        requireRange("y", y, MAX_VERTICAL);
        requireRange("z", z, MAX_HORIZONTAL);
        if (startTick < 0) {
            throw new IllegalArgumentException("startTick must be >= 0 but was " + startTick);
        }
    }

    /** The trajectory this event plays. */
    public ParticleEngine shape() {
        return shapeOf(effect);
    }

    /**
     * Whether the event may be queued now: it must not be in the past and must not be more than
     * {@link #MAX_DELAY_TICKS} ahead.
     *
     * @param now the receiver's current game tick, {@code >= 0}
     */
    public boolean isSchedulable(long now) {
        if (now < 0) {
            throw new IllegalArgumentException("now must be >= 0 but was " + now);
        }
        // Both values are >= 0, so the subtraction cannot overflow.
        return startTick >= now && startTick - now <= MAX_DELAY_TICKS;
    }

    public byte[] encode() {
        return ByteBuffer.allocate(ENCODED_SIZE)
            .put((byte) VERSION).put((byte) effect)
            .putDouble(x).putDouble(y).putDouble(z)
            .putLong(startTick).putInt(seed)
            .array();
    }

    /**
     * @throws NullPointerException     if {@code data} is null
     * @throws IllegalArgumentException if the length, version or any field is invalid
     */
    public static LaunchEvent decode(byte[] data) {
        if (data.length != ENCODED_SIZE) {
            throw new IllegalArgumentException("expected " + ENCODED_SIZE + " bytes but got " + data.length);
        }
        ByteBuffer in = ByteBuffer.wrap(data);
        int version = in.get() & 0xFF;
        if (version != VERSION) {
            throw new IllegalArgumentException("unsupported version " + version);
        }
        int effect = in.get() & 0xFF;
        return new LaunchEvent(effect, in.getDouble(), in.getDouble(), in.getDouble(), in.getLong(), in.getInt());
    }

    private static ParticleEngine shapeOf(int effect) {
        return switch (effect) {
            case WILLOW -> ParticleEngine.WILLOW;
            case RING -> ParticleEngine.RING;
            case PALM -> ParticleEngine.PALM;
            case PEONY -> ParticleEngine.PEONY;
            default -> throw new IllegalArgumentException("unknown effect id " + effect);
        };
    }

    private static void requireRange(String name, double value, double limit) {
        if (!(Math.abs(value) <= limit)) { // also rejects NaN
            throw new IllegalArgumentException(name + " must be finite and within +-" + limit + " but was " + value);
        }
    }
}
