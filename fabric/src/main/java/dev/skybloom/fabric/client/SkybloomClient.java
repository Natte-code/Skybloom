package dev.skybloom.fabric.client;

import dev.skybloom.BurstSound;
import dev.skybloom.Caliber;
import dev.skybloom.LaunchEvent;
import dev.skybloom.LaunchSchedule;
import dev.skybloom.ShellEvent;
import dev.skybloom.Sky;
import dev.skybloom.Sparks;
import dev.skybloom.Dyes;
import dev.skybloom.Star;
import dev.skybloom.fabric.LaunchPayload;
import dev.skybloom.fabric.ShellPayload;
import dev.skybloom.fabric.SkybloomItems;
import dev.skybloom.fabric.SkybloomRack;
import dev.skybloom.fabric.TableMenu;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.item.ModelPredicateProviderRegistry;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ChargedProjectilesComponent;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

/** Turns launches and shells from the server into sparks, flashes and sounds at their start tick. */
public final class SkybloomClient implements ClientModInitializer {
    private final LaunchSchedule launches = new LaunchSchedule(256);
    private final BurstSound.Queue sounds = new BurstSound.Queue(256);
    /** Every burst goes through here, so rockets, cakes and mortars share one particle limit. */
    private final Sky sky = new Sky(System.nanoTime());
    private final Sky.Stage stage = new GameStage();
    private long lastTick = -1;
    private ClientWorld current;
    private SpriteProvider sprites;

    @Override public void onInitializeClient() {
        HandledScreens.register(TableMenu.TYPE, TableScreen::new);
        HandledScreens.register(SkybloomRack.MENU, RackScreen::new);
        // A crossbow with one of our rockets looks like one with vanilla's.
        ModelPredicateProviderRegistry.register(Items.CROSSBOW, Identifier.ofVanilla("firework"), (stack, world, entity, seed) -> {
            ChargedProjectilesComponent loaded = stack.get(DataComponentTypes.CHARGED_PROJECTILES);
            return loaded != null && (loaded.contains(Items.FIREWORK_ROCKET) || loaded.contains(SkybloomItems.ROCKET)) ? 1 : 0;
        });
        SkybloomItems.openDrawing = (drawing, hand) -> MinecraftClient.getInstance().setScreen(new DrawingScreen(drawing, hand));
        ColorProviderRegistry.ITEM.register((stack, layer) -> {
            Star star = stack.get(SkybloomItems.STAR_DESIGN);
            return layer == 0 && star != null ? 0xff000000 | Dyes.mix(star.colors()) : -1;
        }, SkybloomItems.STAR);
        // Registered for its sprites; sparks are always made from a star, never by the server.
        ParticleFactoryRegistry.getInstance().register(SkybloomItems.SPARK, provider -> {
            sprites = provider;
            return (type, world, x, y, z, vx, vy, vz) -> null;
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            syncWorld(client.world);
            burstDueLaunches();
            playDueSounds();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> syncWorld(null));
        ClientPlayNetworking.registerGlobalReceiver(LaunchPayload.ID, (payload, context) -> {
            syncWorld(context.client().world);
            receive(payload);
        });
        ClientPlayNetworking.registerGlobalReceiver(ShellPayload.ID, (payload, context) -> {
            syncWorld(context.client().world);
            receive(payload);
        });
    }

    private void syncWorld(ClientWorld world) {
        if (world != current) {
            launches.clear();
            sounds.clear();
            sky.clear();
            lastTick = -1;
            current = world;
        }
    }

    /** Runs on the client thread. Malformed or badly timed events are dropped, never thrown. */
    private void receive(LaunchPayload payload) {
        if (current == null) return;
        LaunchEvent event;
        try {
            event = LaunchEvent.decode(payload.data());
        } catch (IllegalArgumentException e) {
            return;
        }
        if (launches.add(event, now())) {
            // Heard late by distance from where the player is now; the burst itself is not delayed.
            Vec3d ear = MinecraftClient.getInstance().gameRenderer.getCamera().getPos();
            sounds.add(event, ear.x, ear.y, ear.z);
        }
    }

    private void receive(ShellPayload payload) {
        if (current == null) return;
        ShellEvent shell;
        try {
            shell = ShellEvent.decode(payload.data());
        } catch (IllegalArgumentException e) {
            return;
        }
        sky.add(shell, now(), eye());
    }

    private long now() {
        return Math.max(0, current.getTime());
    }

    private static Sky.Eye eye() {
        var camera = MinecraftClient.getInstance().gameRenderer.getCamera();
        Vec3d at = camera.getPos();
        return new Sky.Eye(at.x, at.y, at.z, camera.getYaw());
    }

    private void burstDueLaunches() {
        if (current == null || sprites == null) return;
        long now = now();
        Sky.Eye eye = eye();
        for (LaunchEvent event : launches.poll(now)) {
            sky.burst(event.effect(), event.star(), Caliber.ROCKET, event.x(), event.y(), event.z(), now, eye, stage);
        }
        // The clock stands still while the game is paused or frozen; tails must not pile up then.
        if (now != lastTick) sky.tick(now, eye, stage);
        lastTick = now;
    }

    private void playDueSounds() {
        if (current == null) return;
        for (BurstSound.Pending due : sounds.poll(now())) stage.sound(due.sound(), due.x(), due.y(), due.z());
    }

    /** Only used while there is a world and the sprites are loaded. */
    private final class GameStage implements Sky.Stage {
        @Override public void spark(double x, double y, double z, Sparks.Spark spark, float size) {
            var particles = MinecraftClient.getInstance().particleManager;
            particles.addParticle(new SparkParticle(particles, current, sprites, x, y, z, spark, size));
        }

        @Override public void flash(double x, double y, double z, int color) {
            Particle flash = MinecraftClient.getInstance().particleManager.addParticle(ParticleTypes.FLASH, x, y, z, 0, 0, 0);
            if (flash != null) flash.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f);
        }

        @Override public void sound(BurstSound sound, double x, double y, double z) {
            SoundEvent event = Registries.SOUND_EVENT.get(Identifier.of(sound.sound()));
            if (event != null) current.playSound(x, y, z, event, SoundCategory.AMBIENT, sound.volume(), sound.pitch(), false);
        }
    }
}
