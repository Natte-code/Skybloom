package dev.skybloom;

import java.util.HashMap;
import java.util.Map;

/**
 * How many bursts a server passes on, whoever fires them. One world cannot keep the server busy
 * working out shots, and no player is sent more than a connection and a sky have room for: what is
 * over the limits is not seen, but nothing breaks and nothing is owed later. The largest show the
 * mod can play stays far below them. Not thread safe; use the server thread.
 */
public final class SendLimits {
    static final int WINDOW_TICKS = 20;
    static final int WORLD_BURSTS = 1000, PLAYER_BURSTS = 400, PLAYER_BYTES = 128 * 1024;

    private static final class Used {
        long since;
        int bursts, bytes;

        Used(long tick) {
            since = tick;
        }

        void at(long tick) {
            // Also a tick from before: that is another server.
            if (tick - since >= WINDOW_TICKS || tick < since) {
                since = tick;
                bursts = bytes = 0;
            }
        }
    }

    private final Map<Object, Used> worlds = new HashMap<>(), players = new HashMap<>();

    /** Whether this world may fire one more, which is counted. */
    public boolean world(Object world, long tick) {
        Used used = worlds.computeIfAbsent(world, key -> new Used(tick));
        used.at(tick);
        return used.bursts < WORLD_BURSTS && ++used.bursts > 0;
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
        worlds.clear();
        players.clear();
    }

    int remembered() {
        return worlds.size() + players.size();
    }
}
