package dev.skybloom.neoforge;

import dev.skybloom.Noise;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.Map;

/** Registers every {@link Noise}. */
final class SkybloomSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, "skybloom");
    /** Made at once, so that others can refer to them while they are registered themselves. */
    private static final Map<Noise, SoundEvent> EVENTS = new EnumMap<>(Noise.class);

    static {
        for (Noise noise : Noise.values()) {
            SoundEvent event = SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("skybloom", noise.path));
            EVENTS.put(noise, event);
            SOUNDS.register(noise.path, () -> event);
        }
    }

    private SkybloomSounds() {}

    static void register(IEventBus modEventBus) {
        SOUNDS.register(modEventBus);
    }

    static SoundEvent of(Noise noise) {
        return EVENTS.get(noise);
    }

    /** For everyone nearby; does nothing on the client. */
    static void play(Level level, BlockPos pos, Noise noise, float volume, float pitch) {
        if (!level.isClientSide) level.playSound(null, pos, of(noise), SoundSource.BLOCKS, volume, pitch);
    }
}
