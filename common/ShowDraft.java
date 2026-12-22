package dev.skybloom;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * A show being edited. Every event has an id for as long as the show is loaded, so that two people
 * can change different events at once, and a change to something already deleted does nothing.
 */
public final class ShowDraft {
    public enum Kind { ADD, CHANGE, REMOVE }

    /** @param event how it is afterwards; null when removed */
    public record Change(Kind kind, int id, ShowPlan.Event event) {
        public Change {
            if ((kind == Kind.REMOVE) != (event == null)) throw new IllegalArgumentException("only a removed event is missing");
        }
    }

    private static final Random IDS = new Random();

    private final Map<Integer, ShowPlan.Event> events = new LinkedHashMap<>();
    private int bytes;
    private ShowPlan plan;

    public ShowDraft(ShowPlan plan) {
        for (ShowPlan.Event event : plan.events()) put(newId(), event);
    }

    /** One nothing here has. Random, so that editors far apart never pick the same. */
    public int newId() {
        int id;
        do id = IDS.nextInt(); while (events.containsKey(id));
        return id;
    }

    /** @return whether it was possible; if not, nothing changed */
    public boolean apply(Change change) {
        ShowPlan.Event old = events.get(change.id());
        if (!fits(change)) return false;
        if (change.kind() == Kind.REMOVE) {
            events.remove(change.id());
            bytes -= old.encodedSize();
            plan = null;
            return true;
        }
        if (old == null && events.size() >= ShowPlan.MAX_EVENTS
            || bytes - (old == null ? 0 : old.encodedSize()) + change.event().encodedSize() > ShowPlan.MAX_BYTES) return false;
        put(change.id(), change.event());
        return true;
    }

    /** Follows the server, which has already checked the change. With changes of our own it may be too much for a moment. */
    void follow(Change change) {
        if (change.event() != null) put(change.id(), change.event());
        else apply(change);
    }

    /** Whether the event is there, or not there, as the change needs. */
    boolean fits(Change change) {
        return (change.kind() == Kind.ADD) != events.containsKey(change.id());
    }

    private void put(int id, ShowPlan.Event event) {
        ShowPlan.Event old = events.put(id, event);
        bytes += event.encodedSize() - (old == null ? 0 : old.encodedSize());
        plan = null;
    }

    /** What would undo this change, seen from how things are now. */
    public Change inverse(Change change) {
        return switch (change.kind()) {
            case ADD -> new Change(Kind.REMOVE, change.id(), null);
            case CHANGE -> new Change(Kind.CHANGE, change.id(), events.get(change.id()));
            case REMOVE -> new Change(Kind.ADD, change.id(), events.get(change.id()));
        };
    }

    public ShowPlan.Event get(int id) {
        return events.get(id);
    }

    /** In time order; the place in this list, counted from one, is the number commands use. */
    public List<Integer> ids() {
        List<Integer> ids = new ArrayList<>(events.keySet());
        ids.sort(Comparator.comparingInt(id -> events.get(id).tick()));
        return ids;
    }

    public Map<Integer, ShowPlan.Event> events() {
        return Collections.unmodifiableMap(events);
    }

    /** The show as it is now; without the last ones added while there are too many, see {@link #follow}. */
    public ShowPlan plan() {
        if (plan != null) return plan;
        List<ShowPlan.Event> all = new ArrayList<>(events.values());
        for (int size = bytes; all.size() > ShowPlan.MAX_EVENTS || size > ShowPlan.MAX_BYTES; ) size -= all.removeLast().encodedSize();
        return plan = new ShowPlan(all);
    }

    /** The whole show as changes to an empty one. */
    public List<Change> all() {
        return ids().stream().map(id -> new Change(Kind.ADD, id, events.get(id))).toList();
    }
}
