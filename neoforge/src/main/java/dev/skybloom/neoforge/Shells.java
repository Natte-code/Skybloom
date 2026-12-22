package dev.skybloom.neoforge;

import dev.skybloom.ShellEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.function.Supplier;

/** Fires shots from cakes and mortars. They are only seen and heard: no entities, damage or block changes. */
public final class Shells {
    private Shells() {}

    /** @param shot makes the shot; one that is out of range throws and is skipped */
    public static void fire(ServerLevel level, Supplier<ShellEvent> shot) {
        long tick = level.getServer().getTickCount();
        ShellEvent event;
        try {
            event = shot.get();
            if (!Skybloom.LIMITS.world(level.dimension(), event.fromX(), event.fromZ(), tick)) return;
            event = blocked(level, event);
        } catch (IllegalArgumentException outOfRange) {
            return;
        }
        send(level, event, tick);
    }

    /** A shot of a show. Like its other bursts it opens where it was planned, whatever stands in between. */
    static void show(ServerLevel level, ShellEvent event) {
        long tick = level.getServer().getTickCount();
        if (Skybloom.LIMITS.world(level.dimension(), event.fromX(), event.fromZ(), tick)) send(level, event, tick);
    }

    private static void send(ServerLevel level, ShellEvent event, long tick) {
        ShellPayload payload = new ShellPayload(event.encode());
        double range = event.caliber().range * event.caliber().range;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(event.fromX(), event.fromY(), event.fromZ()) > range
                    && player.distanceToSqr(event.x(), event.y(), event.z()) > range
                    || !NetworkRegistry.hasChannel(player.connection, ShellPayload.TYPE.id())
                    || !Skybloom.LIMITS.player(player.getUUID(), payload.data().length, tick)) {
                continue;
            }
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    /** The same shot, bursting early if something solid is in its way. */
    @SuppressWarnings("deprecation")
    private static ShellEvent blocked(ServerLevel level, ShellEvent event) {
        // At the edge of the loaded world a raycast would load or even generate chunks.
        if (!level.hasChunksAt(Mth.floor(Math.min(event.fromX(), event.x())), Mth.floor(Math.min(event.fromZ(), event.z())),
                Mth.floor(Math.max(event.fromX(), event.x())), Mth.floor(Math.max(event.fromZ(), event.z())))) {
            return event;
        }
        HitResult hit = level.clip(new ClipContext(new Vec3(event.fromX(), event.fromY(), event.fromZ()),
                new Vec3(event.x(), event.y(), event.z()), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        if (hit.getType() == HitResult.Type.MISS) return event;
        Vec3 at = hit.getLocation();
        return event.stoppedAt(at.x, at.y, at.z);
    }
}
