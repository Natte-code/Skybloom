package dev.skybloom.smoke;

import dev.skybloom.ClientRenderer;
import dev.skybloom.ParticleEngine;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.DustParticleEffect;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

public final class SmokeClient implements ClientModInitializer {
    private final ClientRenderer renderer = new ClientRenderer(1);
    private ClientWorld current;
    private boolean held;
    private long tick;

    @Override public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean down = GLFW.glfwGetKey(client.getWindow().getHandle(), GLFW.GLFW_KEY_K) == GLFW.GLFW_PRESS;
            if (current != client.world) {
                renderer.clear();
                current = client.world;
                tick = 0;
                held = down;
            }
            boolean trigger = down && !held;
            held = down;
            if (current == null || client.player == null || client.isPaused() || !client.isInSingleplayer()) return;
            var eye = client.player.getEyePos();
            if (trigger && client.currentScreen == null) {
                renderer.launch(ParticleEngine.RING, eye.x, eye.y + 12, eye.z, tick);
            }
            // One sample per tip per game tick. Never send a command to the server.
            renderer.render(tick++, 0, eye.x, eye.y, eye.z, ParticleEngine.RING.tips(),
                (x,y,z,rgb,opacity) -> {
                    var color = new Vector3f(rgb >> 16, (rgb >> 8) & 255, rgb & 255).div(255f);
                    current.addParticle(new DustParticleEffect(color, (float) opacity), x,y,z, 0,0,0);
                });
        });
    }
}
