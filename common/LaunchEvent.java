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
 * <p>Wire format, big-endian. Version 1, exactly {@value #ENCODED_SIZE} bytes: version (1),
 * effect id (1), x, y, z (3 x 8, IEEE 754), start tick (8), seed (4). Version 2, at most
 * {@value #MAX_ENCODED_SIZE} bytes: the same fields with version byte 2, then a star presence
 * byte that must be 1, then the star in {@link Star#encode} form, with nothing after it.
 *
 * <p>{@link #encode} writes version 1 when there is no star, so clients that only understand
 * version 1 keep working for every legacy burst, and version 2 only when a star is attached.
 * The encoding is canonical: {@link #decode} rejects a version 2 frame whose presence byte is 0,
 * because that event is written as version 1, so every accepted frame re-encodes to the same
 * bytes.
 *
 * @param effect    stable effect id, see {@link Shapes}; must be {@link Shapes#isDrawable drawable}
 * @param x         world x, finite, within {@value #MAX_HORIZONTAL}
 * @param y         world y, finite, within {@value #MAX_VERTICAL}
 * @param z         world z, finite, within {@value #MAX_HORIZONTAL}
 * @param startTick absolute game tick the burst starts on, {@code >= 0}
 * @param seed      reserved for shapes that use randomness; the current shapes ignore it
 * @param star      colors and modifiers of the burst, or null for the shape's legacy colors; when
 *                  present its {@link Star#shape() shape} must equal {@code effect}
 */
public record LaunchEvent(int effect, double x, double y, double z, long startTick, int seed, Star star) {
    /** Newest wire version this class writes. Version 1 is still written and read. */
    public static final int VERSION = 2;
    /** Version byte of a frame without a star. */
    public static final int VERSION_LEGACY = 1;
    /** Size of a version 1 frame, and of the fixed part of a version 2 frame. */
    public static final int ENCODED_SIZE = 1 + 1 + 3 * Double.BYTES + Long.BYTES + Integer.BYTES;
    /** Largest frame of any version: a version 2 frame with the largest star. */
    public static final int MAX_ENCODED_SIZE = ENCODED_SIZE + 1 + Star.MAX_ENCODED_SIZE;

    /** Stable ids, kept for existing callers; {@link Shapes} lists all of them. */
    public static final int WILLOW = Shapes.WILLOW;
    public static final int RING = Shapes.RING;
    public static final int PALM = Shapes.PALM;
    public static final int PEONY = Shapes.PEONY;

    public static final double MAX_HORIZONTAL = 30_000_000.0;
    public static final double MAX_VERTICAL = 4096.0;
    /**
     * A client's clock runs at 20 ticks a second and is set right once every 20 ticks of the server.
     * If the server only manages 7 ticks a second it is up to 37 ticks ahead by then, and
     * everything the server sends seems that late.
     */
    public static final int MAX_LATE_TICKS = 40;
    /** Furthest a launch may be scheduled ahead of the receiver's clock. */
    public static final int MAX_DELAY_TICKS = 200;

    public LaunchEvent {
        if (!Shapes.isWord(effect) || star == null) Shapes.engine(effect); // known and drawable
        requireRange("x", x, MAX_HORIZONTAL);
        requireRange("y", y, MAX_VERTICAL);
        requireRange("z", z, MAX_HORIZONTAL);
        if (startTick < 0) {
            throw new IllegalArgumentException("startTick must be >= 0 but was " + startTick);
        }
        if (star != null && star.shape() != effect) {
            throw new IllegalArgumentException("star shape " + star.shape() + " does not match effect " + effect);
        }
    }

    /** An event with the shape's legacy colors (no star). */
    public LaunchEvent(int effect, double x, double y, double z, long startTick, int seed) {
        this(effect, x, y, z, startTick, seed, null);
    }

    /** The trajectory this event plays. */
    public ParticleEngine shape() {
        return Shapes.engine(effect);
    }

    /**
     * Whether the event may be queued now: at most {@link #MAX_LATE_TICKS} ticks late or
     * {@link #MAX_DELAY_TICKS} ahead.
     *
     * @param now the receiver's current game tick, {@code >= 0}
     */
    public boolean isSchedulable(long now) {
        if (now < 0) {
            throw new IllegalArgumentException("now must be >= 0 but was " + now);
        }
        // Both values are >= 0, so the subtraction cannot overflow.
        long offset = startTick - now;
        return offset >= -MAX_LATE_TICKS && offset <= MAX_DELAY_TICKS;
    }

    /** Number of bytes {@link #encode} writes. */
    public int encodedSize() {
        return star == null ? ENCODED_SIZE : ENCODED_SIZE + 1 + star.encodedSize();
    }

    /** Version 1 bytes without a star, version 2 bytes with one; see the class comment. */
    public byte[] encode() {
        ByteBuffer out = ByteBuffer.allocate(encodedSize())
            .put((byte) (star == null ? VERSION_LEGACY : VERSION)).put((byte) effect)
            .putDouble(x).putDouble(y).putDouble(z)
            .putLong(startTick).putInt(seed);
        if (star != null) {
            out.put((byte) 1);
            star.encode(out);
        }
        return out.array();
    }

    /**
     * Reads a version 1 or version 2 frame.
     *
     * @throws NullPointerException     if {@code data} is null
     * @throws IllegalArgumentException if the length, version or any field is invalid, the frame
     *                                  is truncated or has trailing bytes, or the star's shape
     *                                  differs from the effect
     */
    public static LaunchEvent decode(byte[] data) {
        if (data.length < ENCODED_SIZE || data.length > MAX_ENCODED_SIZE) {
            throw new IllegalArgumentException("expected " + ENCODED_SIZE + ".." + MAX_ENCODED_SIZE
                + " bytes but got " + data.length);
        }
        ByteBuffer in = ByteBuffer.wrap(data);
        int version = in.get() & 0xFF;
        if (version == VERSION_LEGACY) {
            if (data.length != ENCODED_SIZE) {
                throw new IllegalArgumentException("version 1 needs " + ENCODED_SIZE + " bytes but got " + data.length);
            }
        } else if (version != VERSION) {
            throw new IllegalArgumentException("unsupported version " + version);
        } else if (data.length == ENCODED_SIZE) {
            throw new IllegalArgumentException("version 2 frame has no star presence byte");
        }
        int effect = in.get() & 0xFF;
        double x = in.getDouble();
        double y = in.getDouble();
        double z = in.getDouble();
        long startTick = in.getLong();
        int seed = in.getInt();
        Star star = null;
        if (version == VERSION) {
            int present = in.get() & 0xFF;
            if (present != 1) {
                // 0 is not canonical (such an event is sent as version 1); anything else is junk.
                throw new IllegalArgumentException("version 2 star presence must be 1 but was " + present);
            }
            star = Star.decode(in);
            if (in.hasRemaining()) {
                throw new IllegalArgumentException(in.remaining() + " trailing bytes after the star");
            }
        }
        return new LaunchEvent(effect, x, y, z, startTick, seed, star);
    }

    private static void requireRange(String name, double value, double limit) {
        if (!(Math.abs(value) <= limit)) { // also rejects NaN
            throw new IllegalArgumentException(name + " must be finite and within +-" + limit + " but was " + value);
        }
    }
}
