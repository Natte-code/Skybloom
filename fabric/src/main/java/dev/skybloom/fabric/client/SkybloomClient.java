package dev.skybloom.fabric.client;

import dev.skybloom.BurstSound;
import dev.skybloom.Facing;
import dev.skybloom.LaunchEvent;
import dev.skybloom.LaunchSchedule;
import dev.skybloom.Sparks;
import dev.skybloom.Dyes;
import dev.skybloom.Star;
import dev.skybloom.fabric.LaunchPayload;
import dev.skybloom.fabric.SkybloomItems;
import dev.skybloom.fabric.TableMenu;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

/** Turns launches from the server into sparks, flashes and sounds at their start tick. */
public final class SkybloomClient implements ClientModInitializer {
    private final LaunchSchedule launches = new LaunchSchedule(64);
    private final BurstSound.Queue sounds = new BurstSound.Queue(64);
    private ClientWorld current;
    private SpriteProvider sprites;

    @Override public void onInitializeClient() {
        HandledScreens.register(TableMenu.TYPE, TableScreen::new);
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
            burstDueLaunches(client);
            playDueSounds();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> syncWorld(null));
        ClientPlayNetworking.registerGlobalReceiver(LaunchPayload.ID, (payload, context) -> {
            syncWorld(context.client().world);
            receive(payload);
        });
    }

    private void syncWorld(ClientWorld world) {
        if (world != current) {
            launches.clear();
            sounds.clear();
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
        if (launches.add(event, Math.max(0, current.getTime()))) {
            // Heard late by distance from where the player is now; the burst itself is not delayed.
            Vec3d ear = MinecraftClient.getInstance().gameRenderer.getCamera().getPos();
            sounds.add(event.effect(), event.x(), event.y(), event.z(), event.startTick(), ear.x, ear.y, ear.z);
        }
    }

    private void burstDueLaunches(MinecraftClient client) {
        if (current == null || sprites == null) return;
        var camera = client.gameRenderer.getCamera();
        Vec3d eye = camera.getPos();
        for (LaunchEvent event : launches.poll(Math.max(0, current.getTime()))) {
            double[] basis = Facing.basis(event.x(), event.y(), event.z(), eye.x, eye.y, eye.z, camera.getYaw());
            var sparks = Sparks.of(event.effect(), event.star(), basis, current.random.nextLong());
            for (Sparks.Spark spark : sparks) {
                client.particleManager.addParticle(new SparkParticle(client.particleManager, current, sprites,
                    event.x(), event.y(), event.z(), spark));
            }
            Particle flash = client.particleManager.addParticle(ParticleTypes.FLASH, event.x(), event.y(), event.z(), 0, 0, 0);
            int color = sparks.getFirst().color();
            if (flash != null) flash.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f);
        }
    }

    private void playDueSounds() {
        if (current == null) return;
        for (BurstSound.Pending due : sounds.poll(Math.max(0, current.getTime()))) {
            SoundEvent sound = Registries.SOUND_EVENT.get(Identifier.of(due.sound().sound()));
            if (sound != null) {
                current.playSound(due.x(), due.y(), due.z(), sound, SoundCategory.AMBIENT,
                    due.sound().volume(), due.sound().pitch(), false);
            }
        }
    }
}
