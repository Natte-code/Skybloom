package dev.skybloom.neoforge;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Tells the guide which patterns its reader has found, see {@link dev.skybloom.PatternJournal#bits}. */
public record GuidePayload(int patterns) implements CustomPacketPayload {
    public static final Type<GuidePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("skybloom", "guide"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GuidePayload> CODEC =
            ByteBufCodecs.INT.map(GuidePayload::new, GuidePayload::patterns).cast();

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
