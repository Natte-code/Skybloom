package dev.skybloom.fabric;

import dev.skybloom.LaunchEvent;
import dev.skybloom.LaunchLimiter;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

/**
 * {@code /skybloom launch <effect>} validates one launch,
 * applies a server-wide rate limit and sends the encoded event to nearby players whose client
 * registered the payload. The burst is placed 12 blocks above the command source and starts
 * one tick later on the world clock, so every receiving client starts it on the same tick.
 */
public final class Skybloom implements ModInitializer {
    private static final double SEND_RADIUS = 160;
    private static final int START_DELAY = 1;

    private final LaunchLimiter limiter = new LaunchLimiter(8, 20);

    @Override public void onInitialize() {
        System.getLogger("Skybloom").log(System.Logger.Level.INFO, "Skybloom | First Light");
        PayloadTypeRegistry.playS2C().register(LaunchPayload.ID, LaunchPayload.CODEC);
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> {
            var launch = CommandManager.literal("launch");
            String[] names = {"willow", "ring", "palm", "peony"};
            for (int id = 0; id < names.length; id++) {
                int effect = id;
                launch.then(CommandManager.literal(names[id]).executes(ctx -> launch(ctx.getSource(), effect)));
            }
            dispatcher.register(CommandManager.literal("skybloom")
                .requires(source -> source.hasPermissionLevel(2))
                .then(launch));
        });
    }

    private int launch(ServerCommandSource source, int effect) {
        if (!limiter.tryAcquire(source.getServer().getTicks())) {
            source.sendError(Text.literal("Skybloom: too many launches, try again in a second"));
            return 0;
        }
        ServerWorld world = source.getWorld();
        Vec3d at = source.getPosition().add(0, 12, 0);
        LaunchEvent event;
        try {
            event = new LaunchEvent(effect, at.x, at.y, at.z, world.getTime() + START_DELAY, 0);
        } catch (IllegalArgumentException e) {
            source.sendError(Text.literal("Skybloom: " + e.getMessage()));
            return 0;
        }
        LaunchPayload payload = new LaunchPayload(event.encode());
        int sent = 0;
        for (ServerPlayerEntity player : PlayerLookup.around(world, at, SEND_RADIUS)) {
            if (ServerPlayNetworking.canSend(player, LaunchPayload.ID)) {
                ServerPlayNetworking.send(player, payload);
                sent++;
            }
        }
        int count = sent;
        source.sendFeedback(() -> Text.literal("Skybloom: launched for " + count + " player(s)"), false);
        return count;
    }
}
