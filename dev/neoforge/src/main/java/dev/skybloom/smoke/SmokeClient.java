package dev.skybloom.smoke;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import dev.skybloom.ClientRenderer;
import dev.skybloom.LaunchEvent;
import dev.skybloom.ParticleEngine;
import net.minecraft.client.Camera;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.HandlerThread;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

@Mod(value = LaunchPayload.MOD_ID, dist = Dist.CLIENT)
public final class SmokeClient {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int FRAME_BUDGET = 512;
    private static final float HALF_SIZE = 0.09f;
    private static final KeyMapping LAUNCH = new KeyMapping(
            "key.skybloom_smoke.launch",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_K,
            "key.categories.misc");

    private final ClientRenderer renderer = new ClientRenderer(4);
    private final FrameSink sink = new FrameSink();
    private ClientLevel currentWorld;
    private boolean held;
    private long tick;

    public SmokeClient(IEventBus modEventBus) {
        modEventBus.addListener(this::registerKeyMappings);
        modEventBus.addListener(this::registerPayloads);
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener(this::onRenderLevelStage);
        LOGGER.info("SB-015 NeoForge client renderer and launch networking loaded");
    }

    private void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(LAUNCH);
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .optional()
                .executesOn(HandlerThread.MAIN)
                .playToClient(LaunchPayload.TYPE, LaunchPayload.CODEC, this::onLaunch);
    }

    private void onClientTick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        while (LAUNCH.consumeClick()) {
            // Discard repeat-generated clicks; only the held-state rising edge launches.
        }
        boolean down = LAUNCH.isDown();
        boolean trigger = down && !held;
        held = down;

        if (currentWorld != client.level) {
            renderer.clear();
            currentWorld = client.level;
            tick = 0;
            trigger = false;
        }
        if (currentWorld == null || client.player == null) {
            return;
        }

        tick = Math.max(0L, currentWorld.getGameTime());
        if (trigger && client.screen == null && client.hasSingleplayerServer()) {
            var eye = client.player.getEyePosition();
            renderer.launch(ParticleEngine.RING, eye.x, eye.y + 12, eye.z, tick);
        }
    }

    private void onLaunch(LaunchPayload payload, net.neoforged.neoforge.network.handling.IPayloadContext context) {
        Minecraft client = Minecraft.getInstance();
        if (currentWorld != client.level) {
            renderer.clear();
            currentWorld = client.level;
            held = LAUNCH.isDown();
        }
        if (currentWorld == null) {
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

        long now = Math.max(0L, currentWorld.getGameTime());
        if (!launch.isSchedulable(now)) {
            LOGGER.debug("Ignoring unschedulable Skybloom launch at tick {} (client tick {})",
                    launch.startTick(), now);
            return;
        }
        renderer.launch(launch.shape(), launch.x(), launch.y(), launch.z(), launch.startTick());
    }

    private void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (currentWorld == null || client.level != currentWorld) {
            return;
        }

        RenderType renderType = RenderType.lightning();
        MultiBufferSource.BufferSource buffers = client.renderBuffers().bufferSource();
        sink.prepare(event.getPoseStack(), event.getCamera(), buffers.getBuffer(renderType));
        Camera camera = event.getCamera();
        var position = camera.getPosition();
        renderer.render(
                tick,
                event.getPartialTick().getGameTimeDeltaPartialTick(false),
                position.x,
                position.y,
                position.z,
                FRAME_BUDGET,
                sink);
        buffers.endBatch(renderType);
    }

    private static final class FrameSink implements ClientRenderer.Sink {
        private final Vector3f right = new Vector3f();
        private final Vector3f up = new Vector3f();
        private Matrix4f matrix;
        private VertexConsumer buffer;
        private double cameraX;
        private double cameraY;
        private double cameraZ;

        private void prepare(PoseStack poseStack, Camera camera, VertexConsumer buffer) {
            this.buffer = buffer;
            matrix = poseStack.last().pose();
            var position = camera.getPosition();
            cameraX = position.x;
            cameraY = position.y;
            cameraZ = position.z;
            camera.rotation().transform(right.set(1, 0, 0));
            camera.rotation().transform(up.set(0, 1, 0));
        }

        @Override
        public void draw(double x, double y, double z, int rgb, double opacity) {
            float px = (float) (x - cameraX);
            float py = (float) (y - cameraY);
            float pz = (float) (z - cameraZ);
            float size = HALF_SIZE * (0.6f + 0.4f * (float) opacity);
            float rx = right.x * size;
            float ry = right.y * size;
            float rz = right.z * size;
            float ux = up.x * size;
            float uy = up.y * size;
            float uz = up.z * size;
            int red = rgb >>> 16 & 0xFF;
            int green = rgb >>> 8 & 0xFF;
            int blue = rgb & 0xFF;
            int alpha = (int) Math.round(255 * Math.max(0, Math.min(1, opacity)));

            buffer.addVertex(matrix, px - rx - ux, py - ry - uy, pz - rz - uz).setColor(red, green, blue, alpha);
            buffer.addVertex(matrix, px + rx - ux, py + ry - uy, pz + rz - uz).setColor(red, green, blue, alpha);
            buffer.addVertex(matrix, px + rx + ux, py + ry + uy, pz + rz + uz).setColor(red, green, blue, alpha);
            buffer.addVertex(matrix, px - rx + ux, py - ry + uy, pz - rz + uz).setColor(red, green, blue, alpha);
        }
    }
}
