package dev.skybloom.smoke;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import dev.skybloom.ClientRenderer;
import dev.skybloom.ParticleEngine;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.fml.common.Mod;
import net.neoforged.api.distmarker.Dist;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

@Mod(value = "skybloom_smoke", dist = Dist.CLIENT)
public final class SmokeClient {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final KeyMapping LAUNCH = new KeyMapping(
            "key.skybloom_smoke.launch",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_K,
            "key.categories.misc");

    private final ClientRenderer renderer = new ClientRenderer(1);
    private ClientLevel currentWorld;
    private final ClientRenderer.Sink sink = (x, y, z, rgb, opacity) -> {
        ClientLevel world = currentWorld;
        if (world == null) {
            return;
        }
        Vector3f color = new Vector3f(
                ((rgb >>> 16) & 0xFF) / 255.0f,
                ((rgb >>> 8) & 0xFF) / 255.0f,
                (rgb & 0xFF) / 255.0f);
        world.addParticle(new DustParticleOptions(color, (float) opacity), x, y, z, 0, 0, 0);
    };

    private long tick;
    private boolean held;

    public SmokeClient(IEventBus modEventBus) {
        modEventBus.addListener(this::registerKeyMappings);
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        LOGGER.info("SB-013 NeoForge client-only smoke mod loaded");
    }

    private void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(LAUNCH);
    }

    private void onClientTick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        // Key repeat counts as a click in vanilla, so a held key would keep queueing launches.
        // Launch on the rising edge of the key state instead and drop any queued clicks.
        while (LAUNCH.consumeClick()) {
            // discard
        }
        boolean down = LAUNCH.isDown();
        boolean launch = down && !held;
        held = down;
        if (currentWorld != client.level) {
            renderer.clear();
            currentWorld = client.level;
            tick = 0;
            launch = false;
        }
        if (currentWorld == null || client.player == null || client.isPaused()
                || !client.hasSingleplayerServer()) {
            return;
        }

        var eye = client.player.getEyePosition();
        if (launch && client.screen == null) {
            renderer.launch(ParticleEngine.RING, eye.x, eye.y + 12, eye.z, tick);
        }
        renderer.render(tick++, 0, eye.x, eye.y, eye.z, ParticleEngine.RING.tips(), sink);
    }
}
