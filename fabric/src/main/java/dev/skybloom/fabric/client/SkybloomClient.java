package dev.skybloom.fabric.client;

import dev.skybloom.BurstSound;
import dev.skybloom.ClientRenderer;
import dev.skybloom.LaunchEvent;
import dev.skybloom.Dyes;
import dev.skybloom.Star;
import dev.skybloom.fabric.LaunchPayload;
import dev.skybloom.fabric.SkybloomItems;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

/** Render server launches against the client world clock without spawning persistent particles. */
public final class SkybloomClient implements ClientModInitializer {
    /** Points per frame. A star with a trail draws up to 700, and a finale has a dozen at once. */
    private static final int FRAME_BUDGET = 12288;

    private final ClientRenderer renderer = new ClientRenderer(64);
    private final FrameSink sink = new FrameSink();
    private final BurstSound.Queue sounds = new BurstSound.Queue(64);
    private ClientWorld current;

    @Override public void onInitializeClient() {
        ColorProviderRegistry.ITEM.register((stack, layer) -> {
            Star star = stack.get(SkybloomItems.STAR_DESIGN);
            return layer == 0 && star != null ? 0xff000000 | Dyes.mix(star.colors()) : -1;
        }, SkybloomItems.STAR);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            syncWorld(client.world);
            playDueSounds();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> syncWorld(null));
        ClientPlayNetworking.registerGlobalReceiver(LaunchPayload.ID, (payload, context) -> {
            syncWorld(context.client().world);
            receive(payload);
        });
        WorldRenderEvents.LAST.register(this::draw);
    }

    private void syncWorld(ClientWorld world) {
        if (world != current) {
            renderer.clear();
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
        var camera = MinecraftClient.getInstance().gameRenderer.getCamera();
        Vec3d ear = camera.getPos();
        if (renderer.launch(event, Math.max(0, current.getTime()), ear.x, ear.y, ear.z, camera.getYaw())) {
            // Heard late by distance from where the player is now; the burst itself is not delayed.
            sounds.add(event.effect(), event.x(), event.y(), event.z(), event.startTick(), ear.x, ear.y, ear.z);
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

    private void draw(WorldRenderContext context) {
        if (current == null || context.world() != current) return;
        VertexConsumerProvider consumers = context.consumers();
        if (consumers == null) return;

        Vec3d camera = context.camera().getPos();
        sink.prepare(context, consumers.getBuffer(RenderLayer.getLightning()));
        renderer.render(Math.max(0, current.getTime()), context.tickCounter().getTickDelta(false),
            camera.x, camera.y, camera.z, FRAME_BUDGET, sink);
        if (consumers instanceof VertexConsumerProvider.Immediate immediate) {
            immediate.draw(RenderLayer.getLightning());
        }
        // Asked for only now: these layers share one buffer, so opening one closes the other.
        sink.glow = consumers.getBuffer(RenderLayer.getDragonRays());
        renderer.renderGlows(sink);
        if (consumers instanceof VertexConsumerProvider.Immediate immediate) {
            immediate.draw(RenderLayer.getDragonRays());
        }
    }

    /** Writes one billboard quad per point, relative to the camera. Reused every frame. */
    private static final class FrameSink implements ClientRenderer.Sink, ClientRenderer.GlowSink {
        private final Vector3f right = new Vector3f();
        private final Vector3f up = new Vector3f();
        private Matrix4f matrix;
        private VertexConsumer buffer;
        private VertexConsumer glow;
        private double cx;
        private double cy;
        private double cz;

        void prepare(WorldRenderContext context, VertexConsumer buffer) {
            this.buffer = buffer;
            this.matrix = context.matrixStack().peek().getPositionMatrix();
            Vec3d camera = context.camera().getPos();
            cx = camera.x;
            cy = camera.y;
            cz = camera.z;
            context.camera().getRotation().transform(right.set(1, 0, 0));
            context.camera().getRotation().transform(up.set(0, 1, 0));
        }

        @Override public void draw(double x, double y, double z, int rgb, double opacity) {
            float px = (float) (x - cx);
            float py = (float) (y - cy);
            float pz = (float) (z - cz);
            float s = ClientRenderer.halfSize(Math.sqrt(px * px + py * py + pz * pz), opacity);
            float rx = right.x * s, ry = right.y * s, rz = right.z * s;
            float ux = up.x * s, uy = up.y * s, uz = up.z * s;
            int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
            int a = (int) Math.round(255 * Math.max(0, Math.min(1, opacity)));
            buffer.vertex(matrix, px - rx - ux, py - ry - uy, pz - rz - uz).color(r, g, b, a);
            buffer.vertex(matrix, px + rx - ux, py + ry - uy, pz + rz - uz).color(r, g, b, a);
            buffer.vertex(matrix, px + rx + ux, py + ry + uy, pz + rz + uz).color(r, g, b, a);
            buffer.vertex(matrix, px - rx + ux, py - ry + uy, pz - rz + uz).color(r, g, b, a);
        }

        @Override public void vertex(double x, double y, double z, double across, double along, int rgb, double opacity) {
            glow.vertex(matrix, (float) (x - cx + right.x * across + up.x * along),
                    (float) (y - cy + right.y * across + up.y * along), (float) (z - cz + right.z * across + up.z * along))
                .color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int) Math.round(255 * opacity));
        }
    }
}
