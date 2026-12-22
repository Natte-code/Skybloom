package dev.skybloom.api;

import dev.skybloom.Caliber;
import dev.skybloom.LaunchEvent;
import dev.skybloom.Rocket;
import dev.skybloom.ShellEvent;
import dev.skybloom.Star;
import dev.skybloom.Volley;
import dev.skybloom.neoforge.Shells;
import dev.skybloom.neoforge.Skybloom;
import dev.skybloom.neoforge.SkybloomItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * What other mods may use of Skybloom, together with {@code dev.skybloom.Star}, {@code Rocket}, {@code Designs}
 * and {@code Caliber}. The same methods exist for the other loader. See docs/API.md.
 *
 * <p>Fireworks are fired on the server thread, and players near enough see and hear them. They hurt
 * nobody and change no blocks. A server under heavy load leaves out what is over its limits.
 */
public final class SkybloomApi {
    private SkybloomApi() {}

    /** One star bursting here on the next tick. Returns how many players it was sent to. */
    public static int burst(ServerLevel level, Vec3 at, Star star) {
        return burst(level, at, Rocket.single(Rocket.MIN_FLIGHT, java.util.List.of(star)));
    }

    /**
     * Everything in a rocket bursting here, the first stage on the next tick and the others after it.
     * Returns how many players its stars were sent to at most.
     */
    public static int burst(ServerLevel level, Vec3 at, Rocket rocket) {
        checkThread(level);
        int most = 0;
        for (LaunchEvent event : Volley.of(rocket, at.x, at.y, at.z, 0, 0, 0, Math.max(0, level.getGameTime()) + 1)) {
            most = Math.max(most, Skybloom.send(level, at, event));
        }
        return most;
    }

    /**
     * A shot that climbs from a tube with a glowing tail and bursts, or bursts early against a roof.
     *
     * @param caliber {@link Caliber#CAKE} for a small burst, up to {@link Caliber#THIRTY_TWO_INCH} for one that fills the sky
     * @param height  blocks it climbs, at most 256
     * @param ticks   how long that takes, 1 to {@value ShellEvent#MAX_RISE}
     * @throws IllegalArgumentException if height or ticks are out of range or it would leave the world
     */
    public static void shoot(ServerLevel level, Vec3 from, Star star, Caliber caliber, double height, int ticks) {
        checkThread(level);
        ShellEvent shot = ShellEvent.fire(caliber, star, from.x, from.y, from.z, 0, 0, height, Math.max(0, level.getGameTime()), ticks);
        Shells.fire(level, () -> shot);
    }

    /** The design of a star or a blueprint of one. */
    public static Optional<Star> star(ItemStack stack) {
        return Optional.ofNullable(stack.get(SkybloomItems.STAR_DESIGN.get()));
    }

    /** The design of a rocket, a shell or a blueprint of a rocket. */
    public static Optional<Rocket> rocket(ItemStack stack) {
        return Optional.ofNullable(stack.get(SkybloomItems.ROCKET_DESIGN.get()));
    }

    /** A star item. */
    public static ItemStack item(Star star) {
        return SkybloomItems.star(star);
    }

    /** Rocket items, which players, dispensers and elytra use like vanilla's. */
    public static ItemStack item(Rocket rocket, int count) {
        return SkybloomItems.rocket(rocket, count);
    }

    private static void checkThread(ServerLevel level) {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Skybloom fireworks are fired on the server thread");
    }
}
