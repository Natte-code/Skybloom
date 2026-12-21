package dev.skybloom;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Launches waiting for their start tick on one client. Not thread safe; use the client thread. */
public final class LaunchSchedule {
    private final int capacity;
    private final List<LaunchEvent> waiting = new ArrayList<>();

    public LaunchSchedule(int capacity) {
        if (capacity < 1) throw new IllegalArgumentException("capacity must be >= 1");
        this.capacity = capacity;
    }

    /** False, and the event is dropped, if it is badly timed or too many are waiting already. */
    public boolean add(LaunchEvent event, long now) {
        if (!event.isSchedulable(now) || waiting.size() >= capacity) return false;
        waiting.add(event);
        return true;
    }

    /** Removes and returns the events that start at or before this tick, earliest first. */
    public List<LaunchEvent> poll(long now) {
        List<LaunchEvent> due = new ArrayList<>();
        waiting.removeIf(event -> event.startTick() <= now && due.add(event));
        due.sort(Comparator.comparingLong(LaunchEvent::startTick));
        return due;
    }

    public void clear() {
        waiting.clear();
    }
}
