package dev.skybloom.smoke;

import dev.skybloom.ClientRenderer;
import dev.skybloom.LaunchEvent;
import dev.skybloom.ParticleEngine;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/**
 * Development smoke test, client side. In singleplayer K launches one Ring above the player
 * locally; {@code /skybloom launch} bursts arrive from the server as validated launch events.
 * Both run on the world clock. Drawing happens once per rendered frame with the frame's
 * partial tick, as camera-facing glowing quads. Nothing persistent is spawned.
 */
public final class SmokeClient implements ClientModInitializer {
    private static final int FRAME_BUDGET = 512;
    private static final float HALF_SIZE = 0.09f;

    private final ClientRenderer renderer = new ClientRenderer(4);
    private final FrameSink sink = new FrameSink();
    private ClientWorld current;
    private boolean held;
    private long tick;

    @Override public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean down = GLFW.glfwGetKey(client.getWindow().getHandle(), GLFW.GLFW_KEY_K) == GLFW.GLFW_PRESS;
            if (current != client.world) {
                renderer.clear();
                current = client.world;
                held = down;
            }
            boolean trigger = down && !held;
            held = down;
            if (current == null || client.player == null) return;
            tick = Math.max(0, current.getTime());
            if (trigger && client.currentScreen == null && client.isInSingleplayer()) {
                var eye = client.player.getEyePos();
                renderer.launch(ParticleEngine.RING, eye.x, eye.y + 12, eye.z, tick);
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(LaunchPayload.ID, (payload, context) -> receive(payload));
        WorldRenderEvents.LAST.register(this::draw);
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
        long now = Math.max(0, current.getTime());
        if (event.isSchedulable(now)) {
            renderer.launch(event.shape(), event.x(), event.y(), event.z(), event.startTick());
        }
    }

    private void draw(WorldRenderContext context) {
        if (current == null || context.world() != current) return;
        VertexConsumerProvider consumers = context.consumers();
        if (consumers == null) return;

        Vec3d camera = context.camera().getPos();
        sink.prepare(context, consumers.getBuffer(RenderLayer.getLightning()));
        renderer.render(tick, context.tickCounter().getTickDelta(false),
            camera.x, camera.y, camera.z, FRAME_BUDGET, sink);
        if (consumers instanceof VertexConsumerProvider.Immediate immediate) {
            immediate.draw(RenderLayer.getLightning());
        }
    }

    /** Writes one billboard quad per point, relative to the camera. Reused every frame. */
    private static final class FrameSink implements ClientRenderer.Sink {
        private final Vector3f right = new Vector3f();
        private final Vector3f up = new Vector3f();
        private Matrix4f matrix;
        private VertexConsumer buffer;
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
            float s = HALF_SIZE * (0.6f + 0.4f * (float) opacity);
            float rx = right.x * s, ry = right.y * s, rz = right.z * s;
            float ux = up.x * s, uy = up.y * s, uz = up.z * s;
            int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
            int a = (int) Math.round(255 * Math.max(0, Math.min(1, opacity)));
            buffer.vertex(matrix, px - rx - ux, py - ry - uy, pz - rz - uz).color(r, g, b, a);
            buffer.vertex(matrix, px + rx - ux, py + ry - uy, pz + rz - uz).color(r, g, b, a);
            buffer.vertex(matrix, px + rx + ux, py + ry + uy, pz + rz + uz).color(r, g, b, a);
            buffer.vertex(matrix, px - rx + ux, py - ry + uy, pz - rz + uz).color(r, g, b, a);
        }
    }
}
