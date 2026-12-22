package dev.skybloom;

import java.util.List;

/**
 * One firing of a Launch Rack. It only says which tubes are due: the rockets stay in the rack until
 * their own tick, so a rack that is saved, unloaded or broken halfway still has every rocket it has
 * not fired. {@link #save} between any two ticks and {@link #load} continues exactly there.
 */
public final class RackRun {
    private static final int MAX_WAIT = 20;
    private final int gap;
    private final int[] steps;
    private int next;
    private int wait;

    private RackRun(int wait, int gap, int[] steps) {
        this.wait = wait;
        this.gap = gap;
        this.steps = steps;
    }

    /**
     * Lights the rack.
     *
     * @return null if nothing happens. That is only so for {@link Rack.Mode#SIGNAL} when the signal
     *         chooses no loaded tube. In every other mode an empty rack burns its fuse and is done, so
     *         one empty rack does not stop a chain.
     */
    public static RackRun start(Rack.Settings settings, int loaded, int signal, long seed) {
        List<Integer> steps = Rack.steps(settings.mode(), loaded, signal, seed);
        if (steps.isEmpty() && settings.mode() == Rack.Mode.SIGNAL) return null;
        return new RackRun(settings.fuse().gap, settings.fuse().gap, steps.stream().mapToInt(Integer::intValue).toArray());
    }

    /** One game tick. Returns the tubes to fire now, usually none. */
    public int tick() {
        if (done() || --wait > 0) return 0;
        wait = gap;
        int due = next < steps.length ? steps[next] : 0;
        next++;
        return due;
    }

    /** Whether the last tube has fired. The next rack in a chain is lit at that moment, so the beat goes on. */
    public boolean done() {
        return next >= Math.max(1, steps.length);
    }

    /** Rockets still to come if no tube is emptied. */
    public int shots() {
        int shots = 0;
        for (int i = next; i < steps.length; i++) shots += Integer.bitCount(steps[i]);
        return shots;
    }

    /** Ticks left, ticks between shots, then the sets of tubes still to fire. */
    public int[] save() {
        int left = Math.max(0, steps.length - next);
        int[] data = new int[2 + left];
        data[0] = wait;
        data[1] = gap;
        System.arraycopy(steps, steps.length - left, data, 2, left);
        return data;
    }

    /** Null for anything {@link #save} cannot have written for a run that was not done. */
    public static RackRun load(int[] data) {
        if (data.length < 2 || data.length > 2 + Rack.TUBES) return null;
        for (int i = 0; i < data.length; i++) {
            if (data[i] < 1 || data[i] > (i < 2 ? MAX_WAIT : Rack.ALL)) return null;
        }
        return new RackRun(data[0], data[1], java.util.Arrays.copyOfRange(data, 2, data.length));
    }
}
