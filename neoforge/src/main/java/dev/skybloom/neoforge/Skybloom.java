package dev.skybloom.neoforge;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.skybloom.LaunchEvent;
import dev.skybloom.LaunchLimiter;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.HandlerThread;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

@Mod("skybloom")
public final class Skybloom {
    private static final double SEND_RADIUS = 160.0;
    private static final String[] EFFECTS = {"willow", "ring", "palm", "peony"};

    private final LaunchLimiter limiter = new LaunchLimiter(8, 20);

    public Skybloom(IEventBus modEventBus) {
        modEventBus.addListener(this::registerPayloadHandlers);
        NeoForge.EVENT_BUS.addListener(this::registerCommands);
        System.getLogger("Skybloom").log(System.Logger.Level.INFO, "Skybloom | First Light");
    }

    private void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        if (FMLEnvironment.dist != Dist.DEDICATED_SERVER) {
            return;
        }
        event.registrar("1")
                .optional()
                .executesOn(HandlerThread.MAIN)
                .playToClient(LaunchPayload.TYPE, LaunchPayload.CODEC, (payload, context) -> {});
    }

    private void registerCommands(RegisterCommandsEvent event) {
        var launch = Commands.literal("launch");
        for (int id = 0; id < EFFECTS.length; id++) {
            int effect = id;
            launch.then(Commands.literal(EFFECTS[id])
                    .executes(context -> launch(context.getSource(), effect)));
        }
        event.getDispatcher().register(Commands.literal("skybloom")
                .requires(source -> source.hasPermission(2))
                .then(launch));
    }

    private int launch(net.minecraft.commands.CommandSourceStack source, int effect) {
        if (!limiter.tryAcquire(source.getServer().getTickCount())) {
            source.sendFailure(Component.literal("Skybloom: too many launches, try again in a second"));
            return 0;
        }

        Vec3 origin = source.getPosition().add(0, 12, 0);
        LaunchEvent launch;
        try {
            launch = new LaunchEvent(
                    effect,
                    origin.x,
                    origin.y,
                    origin.z,
                    Math.max(0L, source.getLevel().getGameTime()) + 1,
                    0);
        } catch (IllegalArgumentException exception) {
            source.sendFailure(Component.literal("Skybloom: " + exception.getMessage()));
            return 0;
        }

        LaunchPayload payload = new LaunchPayload(launch.encode());
        double radiusSquared = SEND_RADIUS * SEND_RADIUS;
        int sent = 0;
        for (ServerPlayer player : source.getServer().getPlayerList().getPlayers()) {
            if (player.serverLevel() != source.getLevel()
                    || player.distanceToSqr(origin.x, origin.y, origin.z) > radiusSquared
                    || !NetworkRegistry.hasChannel(player.connection, LaunchPayload.TYPE.id())) {
                continue;
            }
            PacketDistributor.sendToPlayer(player, payload);
            sent++;
        }

        int playerCount = sent;
        source.sendSuccess(
                () -> Component.literal("Skybloom: launched for " + playerCount + " player(s)"),
                false);
        return sent;
    }
}
