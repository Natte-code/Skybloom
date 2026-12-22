package dev.skybloom.fabric;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.serialization.Dynamic;
import dev.skybloom.LaunchEvent;
import dev.skybloom.Rocket;
import dev.skybloom.ShellEvent;
import dev.skybloom.ShowCodecs;
import dev.skybloom.ShowCommands;
import dev.skybloom.ShowLibrary;
import dev.skybloom.ShowMessage;
import dev.skybloom.ShowPlace;
import dev.skybloom.ShowPlan;
import dev.skybloom.ShowSave;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.command.argument.TimeArgumentType;
import net.minecraft.command.argument.Vec3ArgumentType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.PersistentState;

import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

/** Connects {@link ShowLibrary} and {@link ShowCommands} to the game. */
public final class Shows implements ShowCommands.Host<ServerCommandSource> {
    private static final System.Logger LOG = System.getLogger("Skybloom");
    /** On rockets of a show, which hurt nobody. */
    private static final String TAG = "skybloom.show";

    private volatile Map<String, ShowPlan> packs = Map.of();
    private MinecraftServer server;

    void register() {
        ResourceManagerHelper.get(ResourceType.SERVER_DATA).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override public Identifier getFabricId() {
                return SkybloomItems.id("shows");
            }

            @Override public void reload(ResourceManager manager) {
                var files = manager.findResources(ShowCodecs.FOLDER, id -> id.getPath().endsWith(".json"));
                packs = ShowCodecs.packs(files.keySet(), id -> files.get(id).getReader(), Shows::warn);
            }
        });
        PayloadTypeRegistry.playS2C().register(ShowPayload.VIEW, ShowPayload.VIEW_CODEC);
        PayloadTypeRegistry.playC2S().register(ShowPayload.EDIT, ShowPayload.EDIT_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ShowPayload.EDIT, (payload, context) -> {
            try {
                library().receive(context.player().getUuid(), mayEdit(context.player()), ShowMessage.decode(payload.data(), ShowMessage.MAX_FROM_EDITOR), this);
            } catch (IllegalArgumentException broken) {
                // Not from our screen; the show stays as it is.
            }
        });
    }

    void left(java.util.UUID player) {
        if (server != null) library().left(player);
    }

    /** @param running the server, or null when it has stopped */
    void server(MinecraftServer running) {
        server = running;
    }

    void endTick() {
        library().tick(this);
    }

    static boolean isHarmless(FireworkRocketEntity rocket) {
        return rocket.getCommandTags().contains(TAG);
    }

    static void makeHarmless(FireworkRocketEntity rocket) {
        rocket.addCommandTag(TAG);
    }

    private static void warn(String problem) {
        LOG.log(System.Logger.Level.WARNING, problem);
    }

    private static boolean mayEdit(ServerPlayerEntity player) {
        return player.isCreative() && player.hasPermissionLevel(2);
    }

    /** The library in the world's data folder, as {@code skybloom_shows.dat}. */
    private static final class State extends PersistentState {
        final ShowSave save;

        State(ShowSave save) {
            this.save = save;
        }

        @Override public boolean isDirty() {
            return super.isDirty() || save.library().changed();
        }

        @Override public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
            return nbt.copyFrom((NbtCompound) save.write(NbtOps.INSTANCE));
        }
    }

    private State state() {
        return new State(new ShowSave(new ShowLibrary(() -> packs), Shows::warn));
    }

    @Override public ShowLibrary library() {
        return server.getOverworld().getPersistentStateManager().getOrCreate(new PersistentState.Type<>(this::state, (nbt, registries) -> {
            State state = state();
            state.save.read(new Dynamic<>(NbtOps.INSTANCE, nbt));
            return state;
        }, null), "skybloom_shows").save.library();
    }

    @Override public Path folder() {
        return server.getSavePath(WorldSavePath.ROOT).resolve("skybloom").resolve("shows");
    }

    ServerWorld world(String dimension) {
        Identifier id = Identifier.tryParse(dimension);
        return id == null ? null : server.getWorld(RegistryKey.of(RegistryKeys.WORLD, id));
    }

    @Override public long tick() {
        return server.getTicks();
    }

    @Override public long time(String dimension) {
        ServerWorld world = world(dimension);
        return world == null ? -1 : Math.max(0, world.getTime());
    }

    @Override public void burst(String dimension, LaunchEvent event) {
        ServerWorld world = world(dimension);
        if (world != null) Skybloom.send(world, new Vec3d(event.x(), event.y(), event.z()), event);
    }

    @Override public void launch(String dimension, ShowPlan.Launch launch, double[] at, double[] velocity) {
        ServerWorld world = world(dimension);
        // Where nothing moves it would hang in the air until someone comes by.
        if (world == null || !world.shouldTickEntity(BlockPos.ofFloored(at[0], at[1], at[2]))) return;
        double y = launch.start(at[1], world.getTopY(Heightmap.Type.MOTION_BLOCKING, MathHelper.floor(at[0]), MathHelper.floor(at[2])));
        FireworkRocketEntity rocket = new FireworkRocketEntity(world, SkybloomItems.rocket(launch.rocket(), 1), at[0], y, at[2], velocity != null);
        if (velocity != null) {
            Vec3d way = new Vec3d(velocity[0], velocity[1], velocity[2]);
            rocket.setVelocity(way.x, way.y, way.z, (float) way.length(), 0);
        } else {
            rocket.setVelocity(0, 0.05, 0);
        }
        // Vanilla draws its flight time and a drift to the side at random; a show has to look the same every time.
        NbtCompound nbt = new NbtCompound();
        rocket.writeCustomDataToNbt(nbt);
        nbt.putInt("LifeTime", launch.lifetime());
        rocket.readCustomDataFromNbt(nbt);
        makeHarmless(rocket);
        world.spawnEntity(rocket);
    }

    @Override public void shell(String dimension, ShellEvent event) {
        ServerWorld world = world(dimension);
        if (world != null) Shells.show(world, event);
    }

    @Override public void send(UUID player, ShowMessage message) {
        ServerPlayerEntity to = server.getPlayerManager().getPlayer(player);
        if (to != null && ServerPlayNetworking.canSend(to, ShowPayload.VIEW)) ServerPlayNetworking.send(to, new ShowPayload(ShowPayload.VIEW, message.encode()));
    }

    @Override public ArgumentType<?> position() {
        return Vec3ArgumentType.vec3();
    }

    @Override public double[] position(CommandContext<ServerCommandSource> context, String argument) {
        Vec3d at = Vec3ArgumentType.getVec3(context, argument);
        return new double[] {at.x, at.y, at.z};
    }

    @Override public ArgumentType<?> id() {
        return IdentifierArgumentType.identifier();
    }

    @Override public ArgumentType<Integer> time() {
        return TimeArgumentType.time();
    }

    @Override public ShowPlace place(ServerCommandSource source) {
        Vec3d at = source.getPosition();
        return new ShowPlace(source.getWorld().getRegistryKey().getValue().toString(), at.x, at.y, at.z, source.getRotation().y);
    }

    @Override public double pitch(ServerCommandSource source) {
        return source.getRotation().x;
    }

    @Override public Object held(ServerCommandSource source) {
        return source.getEntity() instanceof LivingEntity holder ? held(holder) : null;
    }

    /** The design of the star, rocket, shell or blueprint in the main hand, or else in the other. */
    public static Object held(LivingEntity holder) {
        Object design = design(holder.getMainHandStack());
        return design != null ? design : design(holder.getOffHandStack());
    }

    private static Object design(ItemStack stack) {
        Rocket rocket = stack.get(SkybloomItems.ROCKET_DESIGN);
        if (stack.getItem() instanceof SkybloomCakes.ShellItem shell) {
            return rocket == null || rocket.stages().isEmpty() ? null : new ShowPlan.Shell(shell.caliber, rocket, 0);
        }
        return rocket != null ? rocket : stack.get(SkybloomItems.STAR_DESIGN);
    }

    @Override public UUID editor(ServerCommandSource source) {
        ServerPlayerEntity player = source.getPlayer();
        return player != null && mayEdit(player) && ServerPlayNetworking.canSend(player, ShowPayload.VIEW) ? player.getUuid() : null;
    }

    @Override public void reply(ServerCommandSource source, String text, boolean failed) {
        if (failed) source.sendError(Text.literal(text));
        else source.sendFeedback(() -> Text.literal(text), false);
    }
}
