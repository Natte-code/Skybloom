package dev.skybloom.fabric;

import dev.skybloom.ShellEvent;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.ShapeContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.function.Supplier;

/** Fires shots from cakes and mortars. They are only seen and heard: no damage, blocks or entities. */
public final class Shells {
    private Shells() {}

    /** @param shot may throw {@link IllegalArgumentException}, for example at the edge of the world; then nothing is fired */
    public static void fire(ServerWorld world, Supplier<ShellEvent> shot) {
        long tick = world.getServer().getTicks();
        ShellEvent event;
        try {
            event = shot.get();
            if (!Skybloom.LIMITS.world(world.getRegistryKey(), event.fromX(), event.fromZ(), tick)) return;
            event = stopped(world, event);
        } catch (IllegalArgumentException e) {
            return;
        }
        send(world, event, tick);
    }

    /** A shot of a show. Like its other bursts it opens where it was planned, whatever stands in between. */
    static void show(ServerWorld world, ShellEvent event) {
        long tick = world.getServer().getTicks();
        if (Skybloom.LIMITS.world(world.getRegistryKey(), event.fromX(), event.fromZ(), tick)) send(world, event, tick);
    }

    private static void send(ServerWorld world, ShellEvent event, long tick) {
        ShellPayload payload = new ShellPayload(event.encode());
        double range = event.caliber().range * event.caliber().range;
        for (ServerPlayerEntity player : world.getPlayers()) {
            if ((player.squaredDistanceTo(event.fromX(), event.fromY(), event.fromZ()) <= range
                    || player.squaredDistanceTo(event.x(), event.y(), event.z()) <= range)
                    && ServerPlayNetworking.canSend(player, ShellPayload.ID)
                    && Skybloom.LIMITS.player(player.getUuid(), payload.data().length, tick)) {
                ServerPlayNetworking.send(player, payload);
            }
        }
    }

    /** Bursts against a roof instead of behind it. */
    @SuppressWarnings("deprecation")
    private static ShellEvent stopped(ServerWorld world, ShellEvent event) {
        // A leaning shot may pass outside the loaded chunks, and looking there would load them.
        if (!world.isRegionLoaded(MathHelper.floor(Math.min(event.fromX(), event.x())), MathHelper.floor(Math.min(event.fromZ(), event.z())),
                MathHelper.floor(Math.max(event.fromX(), event.x())), MathHelper.floor(Math.max(event.fromZ(), event.z())))) return event;
        BlockHitResult hit = world.raycast(new RaycastContext(new Vec3d(event.fromX(), event.fromY(), event.fromZ()),
            new Vec3d(event.x(), event.y(), event.z()), RaycastContext.ShapeType.COLLIDER,
            RaycastContext.FluidHandling.NONE, ShapeContext.absent()));
        if (hit.getType() == HitResult.Type.MISS) return event;
        Vec3d at = hit.getPos();
        return event.stoppedAt(at.x, at.y, at.z);
    }
}
