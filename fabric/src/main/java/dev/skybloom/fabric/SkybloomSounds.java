package dev.skybloom.fabric;

import dev.skybloom.Noise;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.EnumMap;
import java.util.Map;

/** Registers every {@link Noise}. */
final class SkybloomSounds {
    private static final Map<Noise, SoundEvent> EVENTS = new EnumMap<>(Noise.class);

    static {
        for (Noise noise : Noise.values()) {
            var id = SkybloomItems.id(noise.path);
            EVENTS.put(noise, Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id)));
        }
    }

    private SkybloomSounds() {}

    /** Loads the class, which registers them. */
    static void register() {}

    static SoundEvent of(Noise noise) {
        return EVENTS.get(noise);
    }

    /** For everyone nearby; does nothing on the client. */
    static void play(World world, BlockPos pos, Noise noise, float volume, float pitch) {
        if (!world.isClient) world.playSound(null, pos, of(noise), SoundCategory.BLOCKS, volume, pitch);
    }
}
