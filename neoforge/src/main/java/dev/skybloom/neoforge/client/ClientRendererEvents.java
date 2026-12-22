package dev.skybloom.neoforge.client;

import com.mojang.logging.LogUtils;
import dev.skybloom.BurstSound;
import dev.skybloom.Caliber;
import dev.skybloom.LaunchEvent;
import dev.skybloom.LaunchSchedule;
import dev.skybloom.Dyes;
import dev.skybloom.ShellEvent;
import dev.skybloom.Sky;
import dev.skybloom.Sparks;
import dev.skybloom.Star;
import dev.skybloom.neoforge.LaunchPayload;
import dev.skybloom.neoforge.ShellPayload;
import dev.skybloom.neoforge.SkybloomItems;
import dev.skybloom.neoforge.SkybloomRack;
import dev.skybloom.neoforge.TableMenu;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.HandlerThread;
import org.slf4j.Logger;

@Mod(value = "skybloom", dist = Dist.CLIENT)
public final class ClientRendererEvents {
    private static final Logger LOGGER = LogUtils.getLogger();
    private final LaunchSchedule launches = new LaunchSchedule(256);
    private final BurstSound.Queue sounds = new BurstSound.Queue(256);
    /** Draws the bursts of rockets and everything about shells, which have their own sounds. */
    private final Sky sky = new Sky(System.nanoTime());
    private final Sky.Stage stage = new GameStage();
    private ClientLevel currentLevel;
    private SpriteSet sprites;
    private long tick;

    public ClientRendererEvents(IEventBus modEventBus) {
        modEventBus.addListener(this::registerPayloadHandlers);
        SkybloomItems.openDrawing = (drawing, hand) -> Minecraft.getInstance().setScreen(new DrawingScreen(drawing, hand));
        modEventBus.addListener(RegisterColorHandlersEvent.Item.class, event -> event.register((stack, layer) -> {
            Star star = stack.get(SkybloomItems.STAR_DESIGN.get());
            return layer == 0 && star != null ? 0xff000000 | Dyes.mix(star.colors()) : -1;
        }, SkybloomItems.STAR.get()));
        // Registered for its sprites; sparks are always made from a star, never by the server.
        modEventBus.addListener(RegisterParticleProvidersEvent.class, event ->
                event.registerSpriteSet(SkybloomItems.SPARK.get(), set -> {
                    sprites = set;
                    return (type, level, x, y, z, vx, vy, vz) -> null;
                }));
        modEventBus.addListener(RegisterMenuScreensEvent.class, event -> {
            event.register(TableMenu.TYPE.get(), TableScreen::new);
            event.register(SkybloomRack.MENU.get(), RackScreen::new);
        });
        // A crossbow with one of our rockets looks like one with vanilla's.
        modEventBus.addListener(FMLClientSetupEvent.class, event -> event.enqueueWork(() -> ItemProperties.register(Items.CROSSBOW,
                ResourceLocation.withDefaultNamespace("firework"), (stack, level, entity, seed) -> {
                    ChargedProjectiles loaded = stack.get(DataComponents.CHARGED_PROJECTILES);
                    return loaded != null && (loaded.contains(Items.FIREWORK_ROCKET) || loaded.contains(SkybloomItems.ROCKET.get())) ? 1 : 0;
                })));
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener(this::onLoggingOut);
    }

    private void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .optional()
                .executesOn(HandlerThread.MAIN)
                .playToClient(LaunchPayload.TYPE, LaunchPayload.CODEC, this::onLaunch)
                .playToClient(ShellPayload.TYPE, ShellPayload.CODEC, this::onShell);
    }

    private void onClientTick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (currentLevel != client.level) {
            launches.clear();
            sounds.clear();
            sky.clear();
            currentLevel = client.level;
            tick = 0;
        }
        if (currentLevel != null) {
            tick = Math.max(0L, currentLevel.getGameTime());
            drawSky(client);
            playDueSounds();
        }
    }

    private void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        launches.clear();
        sounds.clear();
        sky.clear();
        currentLevel = null;
        tick = 0;
    }

    /** A payload can arrive before the first tick in a new level. */
    private void followLevel(Minecraft client) {
        if (currentLevel == client.level) return;
        launches.clear();
        sounds.clear();
        sky.clear();
        currentLevel = client.level;
        tick = currentLevel == null ? 0 : Math.max(0L, currentLevel.getGameTime());
    }

    private void onLaunch(LaunchPayload payload, net.neoforged.neoforge.network.handling.IPayloadContext context) {
        Minecraft client = Minecraft.getInstance();
        followLevel(client);
        if (currentLevel == null) {
            LOGGER.debug("Ignoring Skybloom launch payload because no client level is loaded");
            return;
        }

        LaunchEvent launch;
        try {
            launch = LaunchEvent.decode(payload.data());
        } catch (IllegalArgumentException exception) {
            LOGGER.debug("Ignoring malformed Skybloom launch payload: {}", exception.getMessage());
            return;
        }

        long now = Math.max(0L, currentLevel.getGameTime());
        if (!launch.isSchedulable(now)) {
            LOGGER.debug("Ignoring unschedulable Skybloom launch at tick {} (client tick {})",
                    launch.startTick(), now);
            return;
        }
        var ear = client.gameRenderer.getMainCamera().getPosition();
        if (launches.add(launch, now)) {
            // Heard late by distance from where the player is now; the burst itself is not delayed.
            sounds.add(launch, ear.x, ear.y, ear.z);
        }
    }

    private void onShell(ShellPayload payload, net.neoforged.neoforge.network.handling.IPayloadContext context) {
        Minecraft client = Minecraft.getInstance();
        followLevel(client);
        if (currentLevel == null) return;
        ShellEvent shell;
        try {
            shell = ShellEvent.decode(payload.data());
        } catch (IllegalArgumentException exception) {
            LOGGER.debug("Ignoring malformed Skybloom shell payload: {}", exception.getMessage());
            return;
        }
        sky.add(shell, Math.max(0L, currentLevel.getGameTime()), eye(client));
    }

    private static Sky.Eye eye(Minecraft client) {
        Camera camera = client.gameRenderer.getMainCamera();
        var at = camera.getPosition();
        return new Sky.Eye(at.x, at.y, at.z, camera.getYRot());
    }

    private void drawSky(Minecraft client) {
        if (sprites == null) return;
        Sky.Eye eye = eye(client);
        for (LaunchEvent launch : launches.poll(tick)) {
            sky.burst(launch.effect(), launch.star(), Caliber.ROCKET, launch.x(), launch.y(), launch.z(), tick, eye, stage);
        }
        // While time stands still particles do too, and tails would pile up in one place.
        if (!client.isPaused() && currentLevel.tickRateManager().runsNormally()) sky.tick(tick, eye, stage);
    }

    private void playDueSounds() {
        for (BurstSound.Pending due : sounds.poll(tick)) play(due.sound(), due.x(), due.y(), due.z());
    }

    private void play(BurstSound burst, double x, double y, double z) {
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.parse(burst.sound()));
        if (sound != null) {
            currentLevel.playLocalSound(x, y, z, sound, SoundSource.AMBIENT, burst.volume(), burst.pitch(), false);
        }
    }

    /** What {@link Sky} asks for, done by the game. */
    private final class GameStage implements Sky.Stage {
        @Override
        public void spark(double x, double y, double z, Sparks.Spark spark, float size) {
            var particles = Minecraft.getInstance().particleEngine;
            particles.add(new SparkParticle(particles, currentLevel, sprites, x, y, z, spark, size));
        }

        @Override
        public void flash(double x, double y, double z, int color) {
            Particle flash = Minecraft.getInstance().particleEngine.createParticle(ParticleTypes.FLASH, x, y, z, 0, 0, 0);
            if (flash != null) flash.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f);
        }

        @Override
        public void sound(BurstSound sound, double x, double y, double z) {
            play(sound, x, y, z);
        }
    }
}
