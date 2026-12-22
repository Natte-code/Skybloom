package dev.skybloom;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Someone lit a cake, a mortar or a launch rack. Told once per fuse, on the server thread, the moment it is lit.
 * This is where rewards for redstone launches belong: who is responsible is known, never guessed
 * from who stands nearby.
 *
 * @param kind   what was lit
 * @param cause  how
 * @param player who lit it by hand or with a projectile; for {@link Cause#REDSTONE} whoever placed
 *               the block. Null if nobody is known, for example for a block placed by a command.
 *               The player may be offline.
 * @param shots  bursts that will follow
 * @param tick   server ticks since start, for time windows; never the world's own clock
 */
public record Ignition(Kind kind, Cause cause, UUID player, int shots, long tick) {
    public enum Kind { CAKE, MORTAR, RACK }

    public enum Cause { HAND, PROJECTILE, REDSTONE }

    private static final List<Consumer<Ignition>> LISTENERS = new CopyOnWriteArrayList<>();

    /** Call once while the mod starts. */
    public static void listen(Consumer<Ignition> listener) {
        LISTENERS.add(listener);
    }

    public void tell() {
        for (Consumer<Ignition> listener : LISTENERS) listener.accept(this);
    }
}
