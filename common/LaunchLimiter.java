package dev.skybloom;

/**
 * Allows at most {@code maxPerWindow} launches in any span of {@code windowTicks} game ticks.
 * Driven by game ticks, not wall-clock time, so it behaves the same at any TPS and in tests.
 * One instance per limited source (for example per player or per dimension).
 *
 * <p>If the supplied tick moves backwards (world reload) the history is discarded.
 * Not thread-safe; use it from the thread that handles the launches.
 */
public final class LaunchLimiter {
    private final long[] recent;
    private final int windowTicks;
    private int head;
    private int count;

    /**
     * @param maxPerWindow launches allowed per window, {@code >= 1}
     * @param windowTicks  window length in ticks, {@code >= 1}
     */
    public LaunchLimiter(int maxPerWindow, int windowTicks) {
        if (maxPerWindow < 1 || windowTicks < 1) {
            throw new IllegalArgumentException("maxPerWindow and windowTicks must be >= 1");
        }
        this.recent = new long[maxPerWindow];
        this.windowTicks = windowTicks;
    }

    /** @return {@code true} and records the launch if allowed; {@code false} if over the limit */
    public boolean tryAcquire(long tick) {
        if (tick < 0) {
            throw new IllegalArgumentException("tick must be >= 0 but was " + tick);
        }
        if (count > 0 && tick < recent[(head + count - 1) % recent.length]) {
            head = 0;
            count = 0; // clock went backwards: start over
        }
        while (count > 0 && tick - recent[head] >= windowTicks) {
            head = (head + 1) % recent.length;
            count--;
        }
        if (count == recent.length) {
            return false;
        }
        recent[(head + count) % recent.length] = tick;
        count++;
        return true;
    }
}
