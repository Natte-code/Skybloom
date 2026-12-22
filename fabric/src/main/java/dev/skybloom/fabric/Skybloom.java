package dev.skybloom.fabric;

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
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Rockets carrying a Skybloom design, {@code /skybloom launch <shape>} and {@code /skybloom show}
 * all end as encoded launch events. The launch command validates one launch,
 * applies a server-wide rate limit and sends the encoded event to nearby players whose client
 * registered the payload. The burst is placed 12 blocks above the command source and starts
 * one tick later on the world clock, so every receiving client starts it on the same tick.
 */
public final class Skybloom implements ModInitializer {
    private static final double SEND_RADIUS = 160;
    private static final int START_DELAY = 1;

    private static final String CLIENT_TAG = "skybloom.client";
    private static final String BURST_TAG = "skybloom.burst";
    private final Set<UUID> forwarded = new HashSet<>();
    private final Set<UUID> active = new HashSet<>();
    static final SendLimits LIMITS = new SendLimits();
    private final LaunchLimiter limiter = new LaunchLimiter(8, 20);
    private MinecraftServer activeServer;
    private final LaunchAwards awards = new LaunchAwards();
    private static final int MAX_SHOWS = 4;
    private record Performance(ServerWorld world, Show show) {}
    private final List<Performance> shows = new ArrayList<>();
    private static final double BLAST_RADIUS = 5;
    private record Blast(ServerWorld world, FireworkRocketEntity firework, Vec3d at, float damage) {}
    private final List<Blast> blasts = new ArrayList<>();

    @Override public void onInitialize() {
        System.getLogger("Skybloom").log(System.Logger.Level.INFO, "Skybloom | First Light");
        SkybloomItems.register();
        SkybloomCakes.register();
        SkybloomRack.register();
        DesignRecipe.register();
        PatternSources.register();
        SkybloomVillagers.register();
        ServerLifecycleEvents.SERVER_STARTED.register(server -> activeServer = server);
        Ignition.listen(lit -> LaunchAwards.ignition(lit, (owner, key) -> {
            if (activeServer == null) return;
            var player = activeServer.getPlayerManager().getPlayer(owner);
            if (player != null) grant(activeServer, player, key);
        }));
        TableMenu.register();
        ServerEntityEvents.ENTITY_UNLOAD.register(this::burst);
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (!(entity instanceof FireworkRocketEntity rocket) || rocket.age != 0
                    || !(rocket.getOwner() instanceof ServerPlayerEntity player)) return;
            Rocket design = rocket.getStack().get(SkybloomItems.ROCKET_DESIGN);
            if (design == null) return;
            var server = world.getServer();
            awards.launch(player.getUuid(), design, server.getTicks(), Instant.now(), ZoneId.systemDefault(), key -> grant(server, player, key));
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> awards.disconnect(handler.player.getUuid()));
        PayloadTypeRegistry.playS2C().register(LaunchPayload.ID, LaunchPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(DrawingPayload.ID, DrawingPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(DrawingPayload.ID, (payload, context) -> {
            try {
                SkybloomItems.draw(context.player(), DrawingEdit.decode(payload.data()));
            } catch (IllegalArgumentException broken) {
                // Not from our screen; the pattern stays as it is.
            }
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> refreshTag(handler.player));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, player, alive) -> refreshTag(player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            LIMITS.forget(handler.player.getUuid());
            handler.player.removeCommandTag(CLIENT_TAG);
            if (handler.player.currentScreenHandler instanceof TableMenu menu) menu.giveBack(handler.player);
        });
        ServerTickEvents.END_SERVER_TICK.register(this::endTick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            forwarded.clear();
            active.clear();
            shows.clear();
            blasts.clear();
            activeServer = null;
            awards.clear();
            LIMITS.clear();
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> {
            var launch = CommandManager.literal("launch");
            for (int id = 0; id < Shapes.COUNT; id++) {
                int effect = id;
                launch.then(CommandManager.literal(Shapes.key(id)).executes(ctx -> launch(ctx.getSource(), effect,
                    // The first four keep the data pack's own colors; the rest have none, so show a design.
                    effect <= Shapes.PEONY ? null : Showcase.star(effect))));
            }
            launch.then(CommandManager.literal(Patterns.DRAWING.key())
                .executes(ctx -> launch(ctx.getSource(), Shapes.DRAWING, Showcase.star(Shapes.DRAWING))));
            for (Patterns.Pattern words : Patterns.WORDS) {
                launch.then(CommandManager.literal(words.key()).then(CommandManager.argument("text", StringArgumentType.greedyString())
                    .executes(ctx -> launchText(ctx.getSource(), words.id(), StringArgumentType.getString(ctx, "text")))));
            }
            dispatcher.register(CommandManager.literal("skybloom")
                .requires(source -> source.hasPermissionLevel(2))
                .then(launch)
                .then(CommandManager.literal("show").executes(ctx -> show(ctx.getSource()))));
        });
    }

    private static void grant(MinecraftServer server, ServerPlayerEntity player, String key) {
        var entry = server.getAdvancementLoader().get(SkybloomItems.id(key));
        if (entry != null) player.getAdvancementTracker().grantCriterion(entry, "earned");
    }

    private static void refreshTag(ServerPlayerEntity player) {
        if (ServerPlayNetworking.canSend(player, LaunchPayload.ID)) {
            player.addCommandTag(CLIENT_TAG);
        } else {
            player.removeCommandTag(CLIENT_TAG);
        }
    }

    /**
     * A rocket that has flown its time (or hit something) is discarded by vanilla, which is when
     * its stars burst. One that only leaves with its chunk is saved and carries on later.
     */
    private void burst(Entity entity, ServerWorld world) {
        if (!(entity instanceof FireworkRocketEntity firework)
                || entity.getRemovalReason() != Entity.RemovalReason.DISCARDED) return;
        Rocket rocket = firework.getStack().get(SkybloomItems.ROCKET_DESIGN);
        if (rocket == null) return;
        Vec3d velocity = entity.getVelocity();
        boolean boosting = ((BoostingRocket) firework).skybloom$boosting();
        double[] away = Boost.burst(entity.getX(), entity.getY(), entity.getZ(), velocity.x, velocity.y, velocity.z);
        Vec3d at = boosting ? new Vec3d(away[0], away[1], away[2]) : entity.getPos();
        for (LaunchEvent event : Volley.of(rocket, at.x, at.y, at.z, velocity.x, velocity.y, velocity.z,
                world.getTime() + START_DELAY)) {
            send(world, at, event);
        }
        if (LaunchAwards.swedishBonus(rocket, Instant.now(), ZoneId.systemDefault())) {
            for (var bonus : Volley.of(LaunchAwards.swedishStar(), at.x, at.y, at.z, 0, 0, 0, world.getTime() + START_DELAY)) {
                send(world, at, bonus);
            }
        }
        // Not now: hurting something while the world is removing an entity could remove another.
        if (rocket.damage() > 0 && !boosting) blasts.add(new Blast(world, firework, at, rocket.damage()));
    }

    /** Vanilla's rule for fireworks: less further away, and nothing behind walls. */
    private static void hurt(Blast blast) {
        FireworkRocketEntity firework = blast.firework();
        Vec3d at = blast.at();
        for (LivingEntity target : blast.world().getNonSpectatingEntities(LivingEntity.class,
                firework.getBoundingBox().expand(BLAST_RADIUS))) {
            double distance = target.getPos().distanceTo(at);
            if (distance > BLAST_RADIUS || !sees(blast, target, 0) && !sees(blast, target, 0.5)) continue;
            target.damage(blast.world().getDamageSources().fireworks(firework, firework.getOwner()),
                blast.damage() * (float) Math.sqrt((BLAST_RADIUS - distance) / BLAST_RADIUS));
        }
    }

    private static boolean sees(Blast blast, LivingEntity target, double height) {
        return blast.world().raycast(new RaycastContext(blast.at(), new Vec3d(target.getX(), target.getBodyY(height), target.getZ()),
            RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, blast.firework())).getType() == HitResult.Type.MISS;
    }

    private int show(ServerCommandSource source) {
        if (shows.size() >= MAX_SHOWS) {
            source.sendError(Text.literal("Skybloom: too many shows are running"));
            return 0;
        }
        Vec3d at = source.getPosition();
        shows.add(new Performance(source.getWorld(),
            new Show(at.x, at.y, at.z, source.getRotation().y, source.getWorld().getTime() + 20)));
        source.sendFeedback(() -> Text.literal("Skybloom: enjoy the show"), false);
        return 1;
    }

    private void endTick(MinecraftServer server) {
        List<Blast> due = List.copyOf(blasts);
        blasts.clear();
        due.forEach(Skybloom::hurt);
        for (Performance performance : shows) {
            for (LaunchEvent event : performance.show().due(performance.world().getTime())) {
                send(performance.world(), new Vec3d(event.x(), event.y(), event.z()), event);
            }
        }
        shows.removeIf(performance -> performance.show().done());

        // Reload clears the tag, and channel negotiation can finish after JOIN.
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            refreshTag(player);
        }

        active.clear();
        for (ServerWorld world : server.getWorlds()) {
            for (var marker : world.getEntitiesByType(EntityType.MARKER,
                    entity -> entity.getCommandTags().contains(BURST_TAG))) {
                UUID id = marker.getUuid();
                active.add(id);
                if (forwarded.contains(id)) continue;
                int effect = effectOf(marker.getCommandTags());
                if (effect < 0) continue;
                Vec3d at = marker.getPos();
                LaunchEvent event;
                try {
                    event = new LaunchEvent(effect, at.x, at.y, at.z, world.getTime() + START_DELAY, 0);
                } catch (IllegalArgumentException invalidPosition) {
                    continue;
                }
                send(world, at, event);
                forwarded.add(id);
            }
        }
        // Prune after all dimensions, so a second world cannot reset the first.
        forwarded.retainAll(active);
    }

    private static int effectOf(Set<String> tags) {
        if (tags.contains("skybloom.willow")) return LaunchEvent.WILLOW;
        if (tags.contains("skybloom.ring")) return LaunchEvent.RING;
        if (tags.contains("skybloom.palm")) return LaunchEvent.PALM;
        if (tags.contains("skybloom.peony")) return LaunchEvent.PEONY;
        return -1;
    }

    private int launchText(ServerCommandSource source, int shape, String text) {
        if (Letters.clean(text).isEmpty()) {
            source.sendError(Text.literal("Skybloom: nothing of that can be written in the sky"));
            return 0;
        }
        return launch(source, shape, Showcase.letters(shape, text));
    }

    private int launch(ServerCommandSource source, int effect, Star star) {
        if (!limiter.tryAcquire(source.getServer().getTicks())) {
            source.sendError(Text.literal("Skybloom: too many launches, try again in a second"));
            return 0;
        }
        ServerWorld world = source.getWorld();
        Vec3d at = source.getPosition().add(0, 12, 0);
        LaunchEvent event;
        try {
            event = new LaunchEvent(effect, at.x, at.y, at.z, world.getTime() + START_DELAY, 0, star);
        } catch (IllegalArgumentException e) {
            source.sendError(Text.literal("Skybloom: " + e.getMessage()));
            return 0;
        }
        int count = send(world, at, event);
        source.sendFeedback(() -> Text.literal("Skybloom: launched for " + count + " player(s)"), false);
        return count;
    }

    /** Sends one burst to players in this world within range who have the mod. Returns how many. */
    public static int send(ServerWorld world, Vec3d at, LaunchEvent event) {
        long tick = world.getServer().getTicks();
        if (!LIMITS.world(world.getRegistryKey(), tick)) return 0;
        LaunchPayload payload = new LaunchPayload(event.encode());
        int sent = 0;
        for (ServerPlayerEntity player : PlayerLookup.around(world, at, SEND_RADIUS)) {
            if (ServerPlayNetworking.canSend(player, LaunchPayload.ID) && LIMITS.player(player.getUuid(), payload.data().length, tick)) {
                ServerPlayNetworking.send(player, payload);
                sent++;
            }
        }
        return sent;
    }
}
