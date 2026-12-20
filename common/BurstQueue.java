package dev.skybloom;

import java.util.Objects;

/**
 * A bounded queue of scheduled bursts for a client renderer.
 *
 * <p>Each entry names an effect, a world position, a start tick and a duration in ticks. Once per
 * frame the renderer calls {@link #visit} with the current game tick and the partial-tick
 * fraction; every burst that is running is passed to the visitor with its age in ticks.
 *
 * <ul>
 *   <li><b>Overlap:</b> any number of bursts may run at once, up to the capacity. They are
 *       visited in the order they were added.</li>
 *   <li><b>Lifetime:</b> a burst is running for ticks {@code start .. start + duration - 1}. It is
 *       expired once {@code tick >= start + duration}. A burst whose start lies in the future is
 *       kept but not visited.</li>
 *   <li><b>Eviction:</b> expired bursts are removed during {@link #visit}, and only then. Between
 *       visits they still occupy capacity.</li>
 *   <li><b>Overflow:</b> when the queue is full {@link #add} rejects the new burst and returns
 *       {@code false}; existing bursts are never displaced.</li>
 * </ul>
 *
 * <p>Storage is a set of preallocated parallel arrays, so {@code add} and {@code visit} do not
 * allocate. The queue assumes ticks do not run backwards: a burst evicted at tick {@code t} is
 * gone even if a later call passes an earlier tick.
 *
 * <p>This class is <b>not thread-safe</b>; use it from a single (client render) thread. The
 * visitor must not call back into the queue; doing so throws {@link IllegalStateException}.
 */
public final class BurstQueue {

    /** Receives each running burst during {@link BurstQueue#visit}. */
    @FunctionalInterface
    public interface Visitor {
        /**
         * @param effect the effect name given to {@code add}
         * @param x      world x
         * @param y      world y
         * @param z      world z
         * @param age    ticks since the start tick, including the partial tick; in
         *               {@code [0, duration)}
         */
        void accept(String effect, double x, double y, double z, double age);
    }

    /** Largest accepted capacity; keeps the preallocated arrays to a sane size. */
    public static final int MAX_CAPACITY = 1 << 16;

    private final String[] effects;
    private final double[] xs;
    private final double[] ys;
    private final double[] zs;
    private final long[] starts;
    private final int[] durations;
    private int size;
    private boolean visiting;

    /**
     * @param capacity maximum number of bursts held at once, {@code 1..MAX_CAPACITY}
     * @throws IllegalArgumentException if the capacity is out of range
     */
    public BurstQueue(int capacity) {
        if (capacity < 1 || capacity > MAX_CAPACITY) {
            throw new IllegalArgumentException("capacity must be in 1.." + MAX_CAPACITY + " but was " + capacity);
        }
        effects = new String[capacity];
        xs = new double[capacity];
        ys = new double[capacity];
        zs = new double[capacity];
        starts = new long[capacity];
        durations = new int[capacity];
    }

    /**
     * Schedules a burst.
     *
     * @param effect   effect name; not null and not blank
     * @param x        world x, finite
     * @param y        world y, finite
     * @param z        world z, finite
     * @param start    first tick the burst runs, {@code >= 0}
     * @param duration number of ticks the burst runs, {@code >= 1}
     * @return {@code true} if added; {@code false} if the queue is full (nothing changes)
     * @throws NullPointerException     if {@code effect} is null
     * @throws IllegalArgumentException if any other argument is invalid; the queue is unchanged
     * @throws IllegalStateException    if called from inside a visitor
     */
    public boolean add(String effect, double x, double y, double z, long start, int duration) {
        Objects.requireNonNull(effect, "effect");
        if (effect.isBlank()) {
            throw new IllegalArgumentException("effect must not be blank");
        }
        requireFinite("x", x);
        requireFinite("y", y);
        requireFinite("z", z);
        if (start < 0) {
            throw new IllegalArgumentException("start must be >= 0 but was " + start);
        }
        if (duration < 1) {
            throw new IllegalArgumentException("duration must be >= 1 but was " + duration);
        }
        requireNotVisiting();
        if (size == effects.length) {
            return false;
        }
        effects[size] = effect;
        xs[size] = x;
        ys[size] = y;
        zs[size] = z;
        starts[size] = start;
        durations[size] = duration;
        size++;
        return true;
    }

    /**
     * Removes every burst, running or not.
     *
     * @throws IllegalStateException if called from inside a visitor
     */
    public void clear() {
        requireNotVisiting();
        java.util.Arrays.fill(effects, 0, size, null);
        size = 0;
    }

    /** Number of bursts held, including expired ones not yet evicted by {@link #visit}. */
    public int size() {
        return size;
    }

    /**
     * Evicts expired bursts, then passes each running burst to {@code visitor} in insertion order.
     *
     * <p>If the visitor throws, the exception propagates and the queue stays consistent (eviction
     * has already happened; remaining bursts are simply not visited).
     *
     * @param tick    current game tick, {@code >= 0}
     * @param partial fraction of the current tick, finite, {@code 0 <= partial < 1}
     * @param visitor receives running bursts; not null
     * @throws NullPointerException     if {@code visitor} is null
     * @throws IllegalArgumentException if {@code tick} or {@code partial} is invalid; nothing is evicted
     * @throws IllegalStateException    if called from inside a visitor
     */
    public void visit(long tick, double partial, Visitor visitor) {
        Objects.requireNonNull(visitor, "visitor");
        if (tick < 0) {
            throw new IllegalArgumentException("tick must be >= 0 but was " + tick);
        }
        if (!(partial >= 0.0 && partial < 1.0)) {
            throw new IllegalArgumentException("partial must be in [0, 1) but was " + partial);
        }
        requireNotVisiting();

        // Compact in place, keeping insertion order. tick and start are both >= 0, so the
        // subtraction cannot overflow.
        int kept = 0;
        for (int i = 0; i < size; i++) {
            if (tick - starts[i] >= durations[i]) {
                continue; // expired
            }
            if (kept != i) {
                effects[kept] = effects[i];
                xs[kept] = xs[i];
                ys[kept] = ys[i];
                zs[kept] = zs[i];
                starts[kept] = starts[i];
                durations[kept] = durations[i];
            }
            kept++;
        }
        java.util.Arrays.fill(effects, kept, size, null);
        size = kept;

        visiting = true;
        try {
            for (int i = 0; i < size; i++) {
                if (starts[i] > tick) {
                    continue; // scheduled, not started yet
                }
                visitor.accept(effects[i], xs[i], ys[i], zs[i], (tick - starts[i]) + partial);
            }
        } finally {
            visiting = false;
        }
    }

    private static void requireFinite(String name, double value) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " must be finite but was " + value);
        }
    }

    private void requireNotVisiting() {
        if (visiting) {
            throw new IllegalStateException("the queue cannot be modified or re-entered from a visitor");
        }
    }
}
