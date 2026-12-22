package dev.skybloom.neoforge;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.skybloom.Boost;
import dev.skybloom.DrawingEdit;
import dev.skybloom.Letters;
import dev.skybloom.Patterns;
import dev.skybloom.Star;
import dev.skybloom.LaunchEvent;
import dev.skybloom.LaunchAwards;
import dev.skybloom.Ignition;
import java.time.Instant;
import java.time.ZoneId;
import dev.skybloom.LaunchLimiter;
import dev.skybloom.Rocket;
import dev.skybloom.SendLimits;
import dev.skybloom.Shapes;
import dev.skybloom.Show;
import dev.skybloom.Showcase;
import dev.skybloom.Volley;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.HandlerThread;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Mod("skybloom")
public final class Skybloom {
    private static final double SEND_RADIUS = 160.0;
    private static final double BLAST_RADIUS = 5.0;

    private static final String CLIENT_TAG = "skybloom.client";
    private static final String BURST_TAG = "skybloom.burst";

    private MinecraftServer activeServer;
    private final LaunchAwards awards = new LaunchAwards();
    private static final int MAX_SHOWS = 4;
    private record Performance(ServerLevel level, Show show) {}

    private final List<Performance> shows = new ArrayList<>();
    private record Blast(ServerLevel level, FireworkRocketEntity firework, float damage) {}
    /** Rockets that burst this tick and still have to hurt whoever is too close. */
    private final List<Blast> blasts = new ArrayList<>();
    static final SendLimits LIMITS = new SendLimits();
    private final LaunchLimiter limiter = new LaunchLimiter(8, 20);
    private final Set<UUID> forwarded = new HashSet<>();
    private final Set<UUID> active = new HashSet<>();

    public Skybloom(IEventBus modEventBus) {
        SkybloomItems.register(modEventBus);
        SkybloomCakes.register(modEventBus);
        SkybloomRack.register(modEventBus);
        TableMenu.register(modEventBus);
        DesignRecipe.register(modEventBus);
        PatternSources.register();
        SkybloomVillagers.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.server.ServerStartedEvent.class,
                event -> activeServer = event.getServer());
        Ignition.listen(lit -> LaunchAwards.ignition(lit, (owner, key) -> {
            if (activeServer == null) return;
            var player = activeServer.getPlayerList().getPlayer(owner);
            if (player != null) grant(activeServer, player, key);
        }));
        modEventBus.addListener(this::registerPayloadHandlers);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class, event -> {
            if (!(event.getLevel() instanceof ServerLevel level) || event.loadedFromDisk()
                    || !(event.getEntity() instanceof FireworkRocketEntity rocket) || rocket.tickCount != 0
                    || !(rocket.getOwner() instanceof ServerPlayer player)) return;
            Rocket design = rocket.getItem().get(SkybloomItems.ROCKET_DESIGN.get());
            if (design == null) return;
            var server = level.getServer();
            awards.launch(player.getUUID(), design, server.getTickCount(), Instant.now(), ZoneId.systemDefault(), key -> grant(server, player, key));
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class,
                event -> awards.disconnect(event.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener(EntityLeaveLevelEvent.class, event -> burst(event.getEntity()));
        NeoForge.EVENT_BUS.addListener(this::registerCommands);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> refreshTag(event.getEntity()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, event -> refreshTag(event.getEntity()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, event -> {
            LIMITS.forget(event.getEntity().getUUID());
            event.getEntity().removeTag(CLIENT_TAG);
            // Fired before the player is saved, so what lies in the table is saved with them.
            if (event.getEntity().containerMenu instanceof TableMenu table) table.giveBack(event.getEntity());
        });
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> endTick(event.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> {
            forwarded.clear();
            active.clear();
            shows.clear();
            blasts.clear();
            activeServer = null;
            awards.clear();
            LIMITS.clear();
        });
        System.getLogger("Skybloom").log(System.Logger.Level.INFO, "Skybloom | First Light");
    }

    private static void grant(MinecraftServer server, ServerPlayer player, String key) {
        var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("skybloom", key);
        var entry = server.getAdvancements().get(id);
        if (entry != null) player.getAdvancements().award(entry, "earned");
    }

    private void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().executesOn(HandlerThread.MAIN)
                .playToServer(DrawingPayload.TYPE, DrawingPayload.CODEC, (payload, context) -> {
                    try {
                        SkybloomItems.draw(context.player(), DrawingEdit.decode(payload.data()));
                    } catch (IllegalArgumentException broken) {
                        // Not from our screen; the pattern stays as it is.
                    }
                });
        if (FMLEnvironment.dist != Dist.DEDICATED_SERVER) {
            return;
        }
        event.registrar("1")
                .optional()
                .executesOn(HandlerThread.MAIN)
                .playToClient(LaunchPayload.TYPE, LaunchPayload.CODEC, (payload, context) -> {})
                .playToClient(ShellPayload.TYPE, ShellPayload.CODEC, (payload, context) -> {});
    }

    private void registerCommands(RegisterCommandsEvent event) {
        var launch = Commands.literal("launch");
        for (int id = 0; id < Shapes.COUNT; id++) {
            int effect = id;
            launch.then(Commands.literal(Shapes.key(id))
                    .executes(context -> launch(context.getSource(), effect,
                            // The first four keep the data pack's own colors; the rest have none, so show a design.
                            effect <= Shapes.PEONY ? null : Showcase.star(effect))));
        }
        launch.then(Commands.literal(Patterns.DRAWING.key())
                .executes(context -> launch(context.getSource(), Shapes.DRAWING, Showcase.star(Shapes.DRAWING))));
        for (Patterns.Pattern words : Patterns.WORDS) {
            launch.then(Commands.literal(words.key()).then(Commands.argument("text", StringArgumentType.greedyString())
                    .executes(context -> launchText(context.getSource(), words.id(), StringArgumentType.getString(context, "text")))));
        }
        event.getDispatcher().register(Commands.literal("skybloom")
                .requires(source -> source.hasPermission(2))
                .then(launch)
                .then(Commands.literal("show").executes(context -> show(context.getSource()))));
    }

    /**
     * A rocket that has flown its time (or hit something) is discarded by vanilla, which is when
     * its stars burst. One that only leaves with its chunk is saved and carries on later.
     */
    private void burst(Entity entity) {
        if (!(entity instanceof FireworkRocketEntity firework) || !(entity.level() instanceof ServerLevel level)
                || entity.getRemovalReason() != Entity.RemovalReason.DISCARDED) {
            return;
        }
        Rocket rocket = firework.getItem().get(SkybloomItems.ROCKET_DESIGN.get());
        if (rocket == null) return;
        boolean boosting = ((BoostingRocket) firework).skybloom$boosting();
        if (rocket.damage() > 0 && !boosting) blasts.add(new Blast(level, firework, rocket.damage()));
        Vec3 velocity = entity.getDeltaMovement();
        double[] away = Boost.burst(entity.getX(), entity.getY(), entity.getZ(), velocity.x, velocity.y, velocity.z);
        Vec3 at = boosting ? new Vec3(away[0], away[1], away[2]) : entity.position();
        for (LaunchEvent launch : Volley.of(rocket, at.x, at.y, at.z, velocity.x, velocity.y, velocity.z,
                Math.max(0L, level.getGameTime()) + 1)) {
            send(level, at, launch);
        }
        if (LaunchAwards.swedishBonus(rocket, Instant.now(), ZoneId.systemDefault())) {
            for (var bonus : Volley.of(LaunchAwards.swedishStar(), at.x, at.y, at.z, 0, 0, 0, Math.max(0L, level.getGameTime()) + 1)) {
                send(level, at, bonus);
            }
        }
    }

    /** Vanilla's firework damage: up to five blocks away, less with distance, none behind walls. */
    private static void hurt(Blast blast) {
        ServerLevel level = blast.level();
        FireworkRocketEntity firework = blast.firework();
        Vec3 at = firework.position();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, firework.getBoundingBox().inflate(BLAST_RADIUS))) {
            double distance = Math.sqrt(target.distanceToSqr(at));
            if (distance > BLAST_RADIUS || !reaches(level, firework, at, target)) continue;
            target.hurt(level.damageSources().fireworks(firework, firework.getOwner()),
                    blast.damage() * (float) Math.sqrt((BLAST_RADIUS - distance) / BLAST_RADIUS));
        }
    }

    /** Whether nothing solid is between the burst and the feet or the middle of the target. */
    private static boolean reaches(ServerLevel level, FireworkRocketEntity firework, Vec3 at, LivingEntity target) {
        for (double height : new double[] {0, 0.5}) {
            Vec3 to = new Vec3(target.getX(), target.getY(height), target.getZ());
            if (level.clip(new ClipContext(at, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, firework)).getType()
                    == HitResult.Type.MISS) return true;
        }
        return false;
    }

    private int show(net.minecraft.commands.CommandSourceStack source) {
        if (shows.size() >= MAX_SHOWS) {
            source.sendFailure(Component.literal("Skybloom: too many shows are running"));
            return 0;
        }
        Vec3 at = source.getPosition();
        shows.add(new Performance(source.getLevel(),
                new Show(at.x, at.y, at.z, source.getRotation().y, source.getLevel().getGameTime() + 20)));
        source.sendSuccess(() -> Component.literal("Skybloom: enjoy the show"), false);
        return 1;
    }

    private int launchText(net.minecraft.commands.CommandSourceStack source, int shape, String text) {
        if (Letters.clean(text).isEmpty()) {
            source.sendFailure(Component.literal("Skybloom: nothing of that can be written in the sky"));
            return 0;
        }
        return launch(source, shape, Showcase.letters(shape, text));
    }

    private int launch(net.minecraft.commands.CommandSourceStack source, int effect, Star star) {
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
                    0,
                    star);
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

    /** Sends one launch to players in this level within range whose client has the channel. Returns how many. */
    public static int send(ServerLevel level, Vec3 origin, LaunchEvent launch) {
        long tick = level.getServer().getTickCount();
        if (!LIMITS.world(level.dimension(), tick)) return 0;
        LaunchPayload payload = new LaunchPayload(launch.encode());
        double radiusSquared = SEND_RADIUS * SEND_RADIUS;
        int sent = 0;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(origin.x, origin.y, origin.z) > radiusSquared || !hasClient(player)
                    || !LIMITS.player(player.getUUID(), payload.data().length, tick)) {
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
        // Not while the rocket is being removed: killing something then would change the entity list.
        List<Blast> due = List.copyOf(blasts);
        blasts.clear();
        due.forEach(Skybloom::hurt);
        for (Performance performance : shows) {
            for (LaunchEvent launch : performance.show().due(performance.level().getGameTime())) {
                send(performance.level(), new Vec3(launch.x(), launch.y(), launch.z()), launch);
            }
        }
        shows.removeIf(performance -> performance.show().done());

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
