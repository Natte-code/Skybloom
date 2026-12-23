package dev.skybloom.fabric;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Tells the guide which patterns its reader has found, see {@link dev.skybloom.PatternJournal#bits}. */
public record GuidePayload(int patterns) implements CustomPayload {
    public static final Id<GuidePayload> ID = new Id<>(SkybloomItems.id("guide"));
    public static final PacketCodec<RegistryByteBuf, GuidePayload> CODEC = PacketCodecs.INTEGER.xmap(GuidePayload::new, GuidePayload::patterns).cast();

    @Override public Id<GuidePayload> getId() {
        return ID;
    }
}
