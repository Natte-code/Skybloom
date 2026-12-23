package dev.skybloom.neoforge.client;

import com.mojang.logging.LogUtils;
import dev.skybloom.BurstSound;
import dev.skybloom.ClientSettings;
import dev.skybloom.LaunchEvent;
import dev.skybloom.Dyes;
import dev.skybloom.ShellEvent;
import dev.skybloom.Sky;
import dev.skybloom.Sparks;
import dev.skybloom.Star;
import dev.skybloom.neoforge.GuidePayload;
import dev.skybloom.neoforge.LaunchPayload;
import dev.skybloom.neoforge.ShellPayload;
import dev.skybloom.neoforge.ShowPayload;
import dev.skybloom.neoforge.SkybloomItems;
import dev.skybloom.neoforge.SkybloomRack;
import dev.skybloom.neoforge.TableMenu;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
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
    /** Every burst goes through here, so rockets, cakes and mortars share one particle limit. */
    private final Sky sky = new Sky(System.nanoTime());
    private final Sky.Stage stage = new GameStage();
    private ClientLevel currentLevel;
    private SpriteSet sprites;

    public ClientRendererEvents(IEventBus modEventBus, ModContainer mod) {
        SettingsScreen.register(modEventBus, mod);
        modEventBus.addListener(this::registerPayloadHandlers);
        SkybloomItems.openDrawing = (drawing, hand) -> Minecraft.getInstance().setScreen(new DrawingScreen(drawing, hand));
        SkybloomItems.openGuide = () -> Minecraft.getInstance().setScreen(new GuideScreen());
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
                .playToClient(ShellPayload.TYPE, ShellPayload.CODEC, this::onShell)
                .playToClient(GuidePayload.TYPE, GuidePayload.CODEC, (payload, context) -> dev.skybloom.GuideBook.found(payload.patterns()))
                .playToClient(ShowPayload.VIEW, ShowPayload.VIEW_CODEC, (payload, context) -> ShowScreen.receive(Minecraft.getInstance(), payload));
    }

    private void onClientTick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        followLevel(client);
        // While time stands still particles do too, and tails would pile up in one place.
        if (currentLevel != null && sprites != null && !client.isPaused() && currentLevel.tickRateManager().runsNormally()) {
            sky.tick(now(), eye(client), stage);
        }
    }

    private void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        sky.clear();
        currentLevel = null;
    }

    /** A payload can arrive before the first tick in a new level. */
    private void followLevel(Minecraft client) {
        if (currentLevel == client.level) return;
        sky.clear();
        currentLevel = client.level;
    }

    private long now() {
        return Math.max(0L, currentLevel.getGameTime());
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

        if (!sky.add(launch, now(), eye(client))) {
            LOGGER.debug("Ignoring Skybloom launch at tick {} (client tick {})", launch.startTick(), now());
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
        sky.add(shell, now(), eye(client));
    }

    private static Sky.Eye eye(Minecraft client) {
        Camera camera = client.gameRenderer.getMainCamera();
        var at = camera.getPosition();
        return new Sky.Eye(at.x, at.y, at.z, camera.getYRot());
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
        public void sound(BurstSound burst, double x, double y, double z) {
            SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.parse(burst.sound()));
            if (sound == null) return;
            Minecraft client = Minecraft.getInstance();
            float gain = ClientSettings.current().gain(burst, client.gameRenderer.getMainCamera().getPosition().distanceTo(new Vec3(x, y, z)));
            if (gain > 0) client.getSoundManager().play(new SimpleSoundInstance(sound.getLocation(), SoundSource.AMBIENT, gain, burst.pitch(),
                    SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, x, y, z, false));
        }

        @Override
        public int particles() {
            return Minecraft.getInstance().options.particles().get().getId();
        }
    }
}
