package dev.skybloom;

import java.util.HashMap;
import java.util.Map;

/**
 * How many bursts a server passes on, whoever fires them. One world cannot keep the server busy
 * working out shots, one place cannot use up what the rest of its world may fire, and no player is
 * sent more than a connection and a sky have room for: what is
 * over the limits is not seen, but nothing breaks and nothing is owed later. The largest show the
 * mod can play stays far below them. Not thread safe; use the server thread.
 */
public final class SendLimits {
    static final int WINDOW_TICKS = 20;
    static final int WORLD_BURSTS = 1000, AREA_BURSTS = 500, PLAYER_BURSTS = 400, PLAYER_BYTES = 128 * 1024;

    /** Blocks along each side of an area; about as far as anyone sees a burst, or keeps the world running around them. */
    static final int AREA = 512;
    /** Areas remembered before those where nothing happens any more are forgotten. */
    private static final int MANY_AREAS = 64;

    private record Area(Object world, long x, long z) {}

    private static final class Used {
        long since;
        int bursts, bytes;

        Used(long tick) {
            since = tick;
        }

        /** Also for a tick from before: that is another server. */
        boolean over(long tick) {
            return tick - since >= WINDOW_TICKS || tick < since;
        }

        void at(long tick) {
            if (over(tick)) {
                since = tick;
                bursts = bytes = 0;
            }
        }
    }

    private final Map<Area, Used> areas = new HashMap<>();
    private final Map<Object, Used> worlds = new HashMap<>(), players = new HashMap<>();

    /** Whether this place in this world may fire one more, which is counted. */
    public boolean world(Object world, double x, double z, long tick) {
        Used used = worlds.computeIfAbsent(world, key -> new Used(tick));
        used.at(tick);
        if (used.bursts >= WORLD_BURSTS) return false;
        long areaX = (long) Math.floor(x / AREA), areaZ = (long) Math.floor(z / AREA);
        // With the areas around it, or a place where four of them meet could fire four times as much.
        int near = 0;
        for (long dx = -1; dx <= 1; dx++) {
            for (long dz = -1; dz <= 1; dz++) {
                Used there = areas.get(new Area(world, areaX + dx, areaZ + dz));
                if (there != null && !there.over(tick)) near += there.bursts;
            }
        }
        if (near >= AREA_BURSTS) return false;
        if (areas.size() >= MANY_AREAS) areas.values().removeIf(there -> there.over(tick));
        Used here = areas.computeIfAbsent(new Area(world, areaX, areaZ), key -> new Used(tick));
        here.at(tick);
        here.bursts++;
        used.bursts++;
        return true;
    }

    /** Whether this player may be sent one more burst of this many bytes, which is counted. */
    public boolean player(Object player, int bytes, long tick) {
        Used used = players.computeIfAbsent(player, key -> new Used(tick));
        used.at(tick);
        if (used.bursts >= PLAYER_BURSTS || used.bytes + bytes > PLAYER_BYTES) return false;
        used.bursts++;
        used.bytes += bytes;
        return true;
    }

    /** For a player who has left. */
    public void forget(Object player) {
        players.remove(player);
    }

    public void clear() {
        areas.clear();
        worlds.clear();
        players.clear();
    }

    int remembered() {
        return areas.size() + worlds.size() + players.size();
    }
}
