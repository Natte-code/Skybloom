package dev.skybloom.neoforge.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import dev.skybloom.BurstSound;
import dev.skybloom.ClientRenderer;
import dev.skybloom.LaunchEvent;
import dev.skybloom.Dyes;
import dev.skybloom.Star;
import dev.skybloom.neoforge.LaunchPayload;
import dev.skybloom.neoforge.SkybloomItems;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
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
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.HandlerThread;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.slf4j.Logger;

@Mod(value = "skybloom", dist = Dist.CLIENT)
public final class ClientRendererEvents {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Points per frame. A star with a trail draws up to 700, and a finale has a dozen at once. */
    private static final int FRAME_BUDGET = 12288;

    private final ClientRenderer renderer = new ClientRenderer(64);
    private final FrameSink sink = new FrameSink();
    private final BurstSound.Queue sounds = new BurstSound.Queue(64);
    private ClientLevel currentLevel;
    private long tick;

    public ClientRendererEvents(IEventBus modEventBus) {
        modEventBus.addListener(this::registerPayloadHandlers);
        modEventBus.addListener(RegisterColorHandlersEvent.Item.class, event -> event.register((stack, layer) -> {
            Star star = stack.get(SkybloomItems.STAR_DESIGN.get());
            return layer == 0 && star != null ? 0xff000000 | Dyes.mix(star.colors()) : -1;
        }, SkybloomItems.STAR.get()));
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener(this::onRenderLevelStage);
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
            renderer.clear();
            sounds.clear();
            currentLevel = client.level;
            tick = 0;
        }
        if (currentLevel != null) {
            tick = Math.max(0L, currentLevel.getGameTime());
            playDueSounds();
        }
    }

    private void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        renderer.clear();
        sounds.clear();
        currentLevel = null;
        tick = 0;
    }

    private void onLaunch(LaunchPayload payload, net.neoforged.neoforge.network.handling.IPayloadContext context) {
        Minecraft client = Minecraft.getInstance();
        if (currentLevel != client.level) {
            renderer.clear();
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
        Camera camera = client.gameRenderer.getMainCamera();
        var ear = camera.getPosition();
        if (renderer.launch(launch, now, ear.x, ear.y, ear.z, camera.getYRot())) {
            // Heard late by distance from where the player is now; the burst itself is not delayed.
            sounds.add(launch.effect(), launch.x(), launch.y(), launch.z(), launch.startTick(), ear.x, ear.y, ear.z);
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

    private void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (currentLevel == null || client.level != currentLevel) {
            return;
        }

        RenderType renderType = RenderType.lightning();
        MultiBufferSource.BufferSource buffers = client.renderBuffers().bufferSource();
        Camera camera = event.getCamera();
        sink.prepare(event.getPoseStack(), camera, buffers.getBuffer(renderType));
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
        // Asked for only now: these types share one buffer, so opening one closes the other.
        sink.glow = buffers.getBuffer(RenderType.dragonRays());
        renderer.renderGlows(sink);
        buffers.endBatch(RenderType.dragonRays());
    }

    private static final class FrameSink implements ClientRenderer.Sink, ClientRenderer.GlowSink {
        private final Vector3f right = new Vector3f();
        private final Vector3f up = new Vector3f();
        private Matrix4f matrix;
        private VertexConsumer buffer;
        private VertexConsumer glow;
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
            float size = ClientRenderer.halfSize(Math.sqrt(px * px + py * py + pz * pz), opacity);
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

        @Override
        public void vertex(double x, double y, double z, double across, double along, int rgb, double opacity) {
            glow.addVertex(matrix, (float) (x - cameraX + right.x * across + up.x * along),
                            (float) (y - cameraY + right.y * across + up.y * along),
                            (float) (z - cameraZ + right.z * across + up.z * along))
                    .setColor(rgb >>> 16 & 0xFF, rgb >>> 8 & 0xFF, rgb & 0xFF, (int) Math.round(255 * opacity));
        }
    }
}
