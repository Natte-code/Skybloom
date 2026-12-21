package dev.skybloom.neoforge.client;

import com.mojang.logging.LogUtils;
import dev.skybloom.BurstSound;
import dev.skybloom.Facing;
import dev.skybloom.LaunchEvent;
import dev.skybloom.LaunchSchedule;
import dev.skybloom.Sparks;
import dev.skybloom.Dyes;
import dev.skybloom.Star;
import dev.skybloom.neoforge.LaunchPayload;
import dev.skybloom.neoforge.SkybloomItems;
import dev.skybloom.neoforge.TableMenu;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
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
    private final LaunchSchedule launches = new LaunchSchedule(64);
    private final BurstSound.Queue sounds = new BurstSound.Queue(64);
    private ClientLevel currentLevel;
    private SpriteSet sprites;
    private long tick;

    public ClientRendererEvents(IEventBus modEventBus) {
        modEventBus.addListener(this::registerPayloadHandlers);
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
        modEventBus.addListener(RegisterMenuScreensEvent.class, event -> event.register(TableMenu.TYPE.get(), TableScreen::new));
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener(this::onLoggingOut);
    }

    private void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .optional()
                .executesOn(HandlerThread.MAIN)
                .playToClient(LaunchPayload.TYPE, LaunchPayload.CODEC, this::onLaunch);
    }

    private void onClientTick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (currentLevel != client.level) {
            launches.clear();
            sounds.clear();
            currentLevel = client.level;
            tick = 0;
        }
        if (currentLevel != null) {
            tick = Math.max(0L, currentLevel.getGameTime());
            burstDueLaunches(client);
            playDueSounds();
        }
    }

    private void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        launches.clear();
        sounds.clear();
        currentLevel = null;
        tick = 0;
    }

    private void onLaunch(LaunchPayload payload, net.neoforged.neoforge.network.handling.IPayloadContext context) {
        Minecraft client = Minecraft.getInstance();
        if (currentLevel != client.level) {
            launches.clear();
            sounds.clear();
            currentLevel = client.level;
            tick = currentLevel == null ? 0 : Math.max(0L, currentLevel.getGameTime());
        }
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
            sounds.add(launch.effect(), launch.x(), launch.y(), launch.z(), launch.startTick(), ear.x, ear.y, ear.z);
        }
    }

    private void burstDueLaunches(Minecraft client) {
        if (sprites == null) return;
        Camera camera = client.gameRenderer.getMainCamera();
        var eye = camera.getPosition();
        for (LaunchEvent launch : launches.poll(tick)) {
            double[] basis = Facing.basis(launch.x(), launch.y(), launch.z(), eye.x, eye.y, eye.z, camera.getYRot());
            var sparks = Sparks.of(launch.effect(), launch.star(), basis, currentLevel.random.nextLong());
            for (Sparks.Spark spark : sparks) {
                client.particleEngine.add(new SparkParticle(client.particleEngine, currentLevel, sprites,
                        launch.x(), launch.y(), launch.z(), spark));
            }
            Particle flash = client.particleEngine.createParticle(ParticleTypes.FLASH, launch.x(), launch.y(), launch.z(), 0, 0, 0);
            int color = sparks.getFirst().color();
            if (flash != null) flash.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f);
        }
    }

    private void playDueSounds() {
        for (BurstSound.Pending due : sounds.poll(tick)) {
            SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.parse(due.sound().sound()));
            if (sound != null) {
                currentLevel.playLocalSound(due.x(), due.y(), due.z(), sound, SoundSource.AMBIENT,
                    due.sound().volume(), due.sound().pitch(), false);
            }
        }
    }
}
