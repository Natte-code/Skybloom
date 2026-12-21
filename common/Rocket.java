package dev.skybloom;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * The firework a rocket item carries. Vanilla crafting and the Pyrotechnic Table both produce
 * this same data, so the item, the network and the renderer have one model.
 *
 * <p>A rocket flies for {@link #flight} and then fires its stages in order: all stars in a stage
 * burst together, and each next stage fires {@value #STAGE_GAP_TICKS} game ticks after the one
 * before. A rocket with no stars ({@code stages} empty) is a plain rocket, like vanilla's.
 *
 * <p>The record validates itself and holds only immutable copies, so an instance is always
 * well-formed. {@link #decode} turns untrusted bytes into an instance or throws
 * {@link IllegalArgumentException}; callers should catch that and drop the data.
 *
 * <p>Wire format, big-endian, at most {@value #MAX_ENCODED_SIZE} bytes: version (1), flight (1),
 * stage count (1), then per stage: star count (1) followed by each {@link Star} in its own
 * format. Every count is unsigned. The format is canonical: one rocket has exactly one byte form.
 *
 * <p>Nulls: a null list or element throws {@link NullPointerException}. Every other invalid value
 * throws {@link IllegalArgumentException}.
 *
 * @param flight flight duration in gunpowder, {@code 1..}{@value #MAX_FLIGHT}
 * @param stages 0 to {@value #MAX_STAGES} stages, each with 1 to {@value #MAX_STARS_PER_STAGE} stars
 */
public record Rocket(int flight, List<List<Star>> stages) {
    public static final int VERSION = 1;
    public static final int MIN_FLIGHT = 1;
    public static final int MAX_FLIGHT = 3;
    public static final int MAX_STAGES = 3;
    public static final int MAX_STARS_PER_STAGE = 3;
    /** Game ticks between one stage bursting and the next. */
    public static final int STAGE_GAP_TICKS = 10;
    public static final int MAX_ENCODED_SIZE =
        1 + 1 + 1 + MAX_STAGES * (1 + MAX_STARS_PER_STAGE * Star.MAX_ENCODED_SIZE);

    public Rocket {
        if (flight < MIN_FLIGHT || flight > MAX_FLIGHT) {
            throw new IllegalArgumentException("flight must be " + MIN_FLIGHT + ".." + MAX_FLIGHT + " but was " + flight);
        }
        if (stages == null) {
            throw new NullPointerException("stages");
        }
        List<List<Star>> outer = List.copyOf(stages); // NullPointerException on a null stage
        if (outer.size() > MAX_STAGES) {
            throw new IllegalArgumentException("at most " + MAX_STAGES + " stages but got " + outer.size());
        }
        List<List<Star>> copy = new ArrayList<>(outer.size());
        for (List<Star> stage : outer) {
            List<Star> stars = List.copyOf(stage); // NullPointerException on a null star
            if (stars.isEmpty() || stars.size() > MAX_STARS_PER_STAGE) {
                throw new IllegalArgumentException("a stage needs 1.." + MAX_STARS_PER_STAGE + " stars but got " + stars.size());
            }
            copy.add(stars);
        }
        stages = List.copyOf(copy);
    }

    /**
     * What a crafting-table recipe makes: up to {@value #MAX_STARS_PER_STAGE} stars bursting
     * together in one stage, or a plain rocket when {@code stars} is empty.
     *
     * @throws NullPointerException     if {@code stars} or an element is null
     * @throws IllegalArgumentException if there are too many stars or {@code flight} is invalid
     */
    public static Rocket single(int flight, List<Star> stars) {
        List<Star> copy = List.copyOf(stars);
        return new Rocket(flight, copy.isEmpty() ? List.of() : List.of(copy));
    }

    /**
     * Damage to someone right where it bursts: a vanilla rocket's with one star. Fixed, so that more
     * stars and stages only ever look better, and dealt once per rocket.
     */
    public float damage() {
        return stages.isEmpty() ? 0 : 7;
    }

    /** Number of stars over all stages. */
    public int totalStars() {
        int n = 0;
        for (List<Star> stage : stages) n += stage.size();
        return n;
    }

    public byte[] encode() {
        int size = 3;
        for (List<Star> stage : stages) {
            size++;
            for (Star s : stage) size += s.encodedSize();
        }
        ByteBuffer out = ByteBuffer.allocate(size);
        out.put((byte) VERSION).put((byte) flight).put((byte) stages.size());
        for (List<Star> stage : stages) {
            out.put((byte) stage.size());
            for (Star s : stage) s.encode(out);
        }
        return out.array();
    }

    /**
     * @throws NullPointerException     if {@code data} is null
     * @throws IllegalArgumentException if the data is too long, truncated, has trailing bytes, an
     *                                  unsupported version or any invalid field
     */
    public static Rocket decode(byte[] data) {
        if (data.length > MAX_ENCODED_SIZE) {
            throw new IllegalArgumentException("at most " + MAX_ENCODED_SIZE + " bytes but got " + data.length);
        }
        ByteBuffer in = ByteBuffer.wrap(data);
        try {
            int version = in.get() & 0xFF;
            if (version != VERSION) {
                throw new IllegalArgumentException("unsupported version " + version);
            }
            int flight = in.get() & 0xFF;
            int stageCount = in.get() & 0xFF;
            if (stageCount > MAX_STAGES) {
                throw new IllegalArgumentException("at most " + MAX_STAGES + " stages but got " + stageCount);
            }
            List<List<Star>> stages = new ArrayList<>(stageCount);
            for (int i = 0; i < stageCount; i++) {
                int starCount = in.get() & 0xFF;
                if (starCount == 0 || starCount > MAX_STARS_PER_STAGE) {
                    throw new IllegalArgumentException("a stage needs 1.." + MAX_STARS_PER_STAGE + " stars but got " + starCount);
                }
                List<Star> stars = new ArrayList<>(starCount);
                for (int j = 0; j < starCount; j++) {
                    stars.add(Star.decode(in));
                }
                stages.add(stars);
            }
            if (in.hasRemaining()) {
                throw new IllegalArgumentException(in.remaining() + " trailing bytes");
            }
            return new Rocket(flight, stages);
        } catch (BufferUnderflowException e) {
            throw new IllegalArgumentException("truncated rocket", e);
        }
    }
}
