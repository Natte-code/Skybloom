package dev.skybloom.neoforge;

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
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.TimeArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

/** Connects {@link ShowLibrary} and {@link ShowCommands} to the game. */
public final class Shows implements ShowCommands.Host<CommandSourceStack> {
    private static final System.Logger LOG = System.getLogger("Skybloom");
    /** On rockets of a show, which hurt nobody. */
    private static final String TAG = "skybloom.show";

    private volatile Map<String, ShowPlan> packs = Map.of();
    private MinecraftServer server;

    void register() {
        NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, event -> event.addListener((ResourceManagerReloadListener) manager -> {
            var files = manager.listResources(ShowCodecs.FOLDER, id -> id.getPath().endsWith(".json"));
            packs = ShowCodecs.packs(files.keySet(), id -> files.get(id).openAsReader(), Shows::warn);
        }));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, event -> library().left(event.getEntity().getUUID()));
    }

    void receive(ShowPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        try {
            library().receive(player.getUUID(), mayEdit(player), ShowMessage.decode(payload.data(), ShowMessage.MAX_FROM_EDITOR), this);
        } catch (IllegalArgumentException broken) {
            // Not from our screen; the show stays as it is.
        }
    }

    /** @param running the server, or null when it has stopped */
    void server(MinecraftServer running) {
        server = running;
    }

    void endTick() {
        library().tick(this);
    }

    static boolean isHarmless(FireworkRocketEntity rocket) {
        return rocket.getTags().contains(TAG);
    }

    static void makeHarmless(FireworkRocketEntity rocket) {
        rocket.addTag(TAG);
    }

    private static void warn(String problem) {
        LOG.log(System.Logger.Level.WARNING, problem);
    }

    private static boolean hasEditor(ServerPlayer player) {
        return NetworkRegistry.hasChannel(player.connection, ShowPayload.VIEW.id());
    }

    private static boolean mayEdit(ServerPlayer player) {
        return player.isCreative() && player.hasPermissions(2);
    }

    /** The library in the world's data folder, as {@code skybloom_shows.dat}. */
    private static final class State extends SavedData {
        final ShowSave save;

        State(ShowSave save) {
            this.save = save;
        }

        @Override
    public boolean isDirty() {
            return super.isDirty() || save.library().changed();
        }

        @Override
    public CompoundTag save(CompoundTag nbt, HolderLookup.Provider registries) {
            return nbt.merge((CompoundTag) save.write(NbtOps.INSTANCE));
        }
    }

    private State state() {
        return new State(new ShowSave(new ShowLibrary(() -> packs), Shows::warn));
    }

    @Override
    public ShowLibrary library() {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(this::state, (nbt, registries) -> {
            State state = state();
            state.save.read(new Dynamic<>(NbtOps.INSTANCE, nbt));
            return state;
        }, null), "skybloom_shows").save.library();
    }

    @Override
    public Path folder() {
        return server.getWorldPath(LevelResource.ROOT).resolve("skybloom").resolve("shows");
    }

    ServerLevel level(String dimension) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    @Override
    public long tick() {
        return server.getTickCount();
    }

    @Override
    public long time(String dimension) {
        ServerLevel level = level(dimension);
        return level == null ? -1 : Math.max(0, level.getGameTime());
    }

    @Override
    public void burst(String dimension, LaunchEvent event) {
        ServerLevel level = level(dimension);
        if (level != null) Skybloom.send(level, new Vec3(event.x(), event.y(), event.z()), event);
    }

    @Override
    public void launch(String dimension, ShowPlan.Launch launch, double[] at, double[] velocity) {
        ServerLevel level = level(dimension);
        // Where nothing moves it would hang in the air until someone comes by.
        if (level == null || !level.isPositionEntityTicking(BlockPos.containing(at[0], at[1], at[2]))) return;
        double y = launch.start(at[1], level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(at[0]), Mth.floor(at[2])));
        FireworkRocketEntity rocket = new FireworkRocketEntity(level, SkybloomItems.rocket(launch.rocket(), 1), at[0], y, at[2], velocity != null);
        if (velocity != null) {
            Vec3 way = new Vec3(velocity[0], velocity[1], velocity[2]);
            rocket.shoot(way.x, way.y, way.z, (float) way.length(), 0);
        } else {
            rocket.setDeltaMovement(0, 0.05, 0);
        }
        // Vanilla draws its flight time and a drift to the side at random; a show has to look the same every time.
        CompoundTag nbt = new CompoundTag();
        rocket.addAdditionalSaveData(nbt);
        nbt.putInt("LifeTime", launch.lifetime());
        rocket.readAdditionalSaveData(nbt);
        makeHarmless(rocket);
        level.addFreshEntity(rocket);
    }

    @Override
    public void shell(String dimension, ShellEvent event) {
        ServerLevel level = level(dimension);
        if (level != null) Shells.show(level, event);
    }

    @Override
    public void send(UUID player, ShowMessage message) {
        ServerPlayer to = server.getPlayerList().getPlayer(player);
        if (to != null && hasEditor(to)) PacketDistributor.sendToPlayer(to, new ShowPayload(ShowPayload.VIEW, message.encode()));
    }

    @Override
    public ArgumentType<?> position() {
        return Vec3Argument.vec3();
    }

    @Override
    public double[] position(CommandContext<CommandSourceStack> context, String argument) {
        Vec3 at = Vec3Argument.getVec3(context, argument);
        return new double[] {at.x, at.y, at.z};
    }

    @Override
    public ArgumentType<?> id() {
        return ResourceLocationArgument.id();
    }

    @Override
    public ArgumentType<Integer> time() {
        return TimeArgument.time();
    }

    @Override
    public ShowPlace place(CommandSourceStack source) {
        Vec3 at = source.getPosition();
        return new ShowPlace(source.getLevel().dimension().location().toString(), at.x, at.y, at.z, source.getRotation().y);
    }

    @Override
    public double pitch(CommandSourceStack source) {
        return source.getRotation().x;
    }

    @Override
    public Object held(CommandSourceStack source) {
        return source.getEntity() instanceof LivingEntity holder ? held(holder) : null;
    }

    /** The design of the star, rocket, shell or blueprint in the main hand, or else in the other. */
    public static Object held(LivingEntity holder) {
        Object design = design(holder.getMainHandItem());
        return design != null ? design : design(holder.getOffhandItem());
    }

    private static Object design(ItemStack stack) {
        Rocket rocket = stack.get(SkybloomItems.ROCKET_DESIGN.get());
        if (stack.getItem() instanceof SkybloomCakes.ShellItem shell) {
            return rocket == null || rocket.stages().isEmpty() ? null : new ShowPlan.Shell(shell.caliber, rocket, 0);
        }
        return rocket != null ? rocket : stack.get(SkybloomItems.STAR_DESIGN.get());
    }

    @Override
    public UUID editor(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        return player != null && mayEdit(player) && hasEditor(player) ? player.getUUID() : null;
    }

    @Override
    public void reply(CommandSourceStack source, String text, boolean failed) {
        if (failed) source.sendFailure(Component.literal(text));
        else source.sendSuccess(() -> Component.literal(text), false);
    }
}
