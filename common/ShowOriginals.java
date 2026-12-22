package dev.skybloom;

import java.util.HashMap;
import java.util.Map;

/**
 * Saved shows that could only be read in part, for example because a newer version made them. Until
 * someone changes such a show it is saved as it was found, so that nothing is lost by looking at it.
 *
 * @param <D> the saved form
 */
public final class ShowOriginals<D> {
    private record Original<D>(D data, ShowPlan read) {}

    private final Map<String, Original<D>> originals = new HashMap<>();

    /** @param read what could be read of it */
    public void keep(String name, D data, ShowPlan read) {
        originals.put(name, new Original<>(data, read));
    }

    /** What to save instead of this show, or null if it was read whole or has changed since. */
    public D of(String name, ShowPlan now) {
        Original<D> original = originals.get(name);
        return original != null && original.read().equals(now) ? original.data() : null;
    }
}
