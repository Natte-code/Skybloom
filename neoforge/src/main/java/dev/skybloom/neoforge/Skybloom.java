package dev.skybloom.neoforge;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.skybloom.LaunchEvent;
import dev.skybloom.LaunchLimiter;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.HandlerThread;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Mod("skybloom")
public final class Skybloom {
    private static final double SEND_RADIUS = 160.0;
    private static final String[] EFFECTS = {"willow", "ring", "palm", "peony"};

    private static final String CLIENT_TAG = "skybloom.client";
    private static final String BURST_TAG = "skybloom.burst";

    private final LaunchLimiter limiter = new LaunchLimiter(8, 20);
    private final Set<UUID> forwarded = new HashSet<>();
    private final Set<UUID> active = new HashSet<>();

    public Skybloom(IEventBus modEventBus) {
        modEventBus.addListener(this::registerPayloadHandlers);
        NeoForge.EVENT_BUS.addListener(this::registerCommands);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> refreshTag(event.getEntity()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, event -> refreshTag(event.getEntity()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, event -> event.getEntity().removeTag(CLIENT_TAG));
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> endTick(event.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> {
            forwarded.clear();
            active.clear();
        });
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

        int playerCount = send(source.getLevel(), origin, launch);
        source.sendSuccess(
                () -> Component.literal("Skybloom: launched for " + playerCount + " player(s)"),
                false);
        return playerCount;
    }

    /** Sends one launch to players in this level within range whose client has the channel. */
    private static int send(ServerLevel level, Vec3 origin, LaunchEvent launch) {
        LaunchPayload payload = new LaunchPayload(launch.encode());
        double radiusSquared = SEND_RADIUS * SEND_RADIUS;
        int sent = 0;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(origin.x, origin.y, origin.z) > radiusSquared || !hasClient(player)) {
                continue;
            }
            PacketDistributor.sendToPlayer(player, payload);
            sent++;
        }
        return sent;
    }

    private static boolean hasClient(ServerPlayer player) {
        return NetworkRegistry.hasChannel(player.connection, LaunchPayload.TYPE.id());
    }

    /** The data pack sends its particles only to players without this tag (decision B). */
    private static void refreshTag(net.minecraft.world.entity.player.Player player) {
        if (player instanceof ServerPlayer serverPlayer && hasClient(serverPlayer)) {
            player.addTag(CLIENT_TAG);
        } else {
            player.removeTag(CLIENT_TAG);
        }
    }

    private void endTick(MinecraftServer server) {
        // The data pack clears the tag on /reload, and channels can be negotiated after login.
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            refreshTag(player);
        }

        // Forward each burst the data pack starts once, so modded clients draw it themselves.
        active.clear();
        for (ServerLevel level : server.getAllLevels()) {
            for (var marker : level.getEntities(EntityType.MARKER, entity -> entity.getTags().contains(BURST_TAG))) {
                UUID id = marker.getUUID();
                active.add(id);
                if (forwarded.contains(id)) continue;
                int effect = effectOf(marker.getTags());
                if (effect < 0) continue;
                Vec3 at = marker.position();
                LaunchEvent launch;
                try {
                    launch = new LaunchEvent(effect, at.x, at.y, at.z, Math.max(0L, level.getGameTime()) + 1, 0);
                } catch (IllegalArgumentException outOfRange) {
                    continue;
                }
                send(level, at, launch);
                forwarded.add(id);
            }
        }
        // Prune after every level is scanned, so one level cannot reset another's markers.
        forwarded.retainAll(active);
    }

    private static int effectOf(Set<String> tags) {
        if (tags.contains("skybloom.willow")) return LaunchEvent.WILLOW;
        if (tags.contains("skybloom.ring")) return LaunchEvent.RING;
        if (tags.contains("skybloom.palm")) return LaunchEvent.PALM;
        if (tags.contains("skybloom.peony")) return LaunchEvent.PEONY;
        return -1;
    }
}
