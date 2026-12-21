package dev.skybloom.neoforge;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record LaunchPayload(byte[] data) implements CustomPacketPayload {
    /**
     * One byte more than the largest valid frame, so an oversized frame stays oversized and is
     * rejected by LaunchEvent.decode instead of being cut down to something that might decode.
     */
    private static final int MAX_KEPT = dev.skybloom.LaunchEvent.MAX_ENCODED_SIZE + 1;

    public static final Type<LaunchPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("skybloom", "launch"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LaunchPayload> CODEC = StreamCodec.of(
            (buffer, payload) -> buffer.writeBytes(payload.data()),
            LaunchPayload::decode);

    private static LaunchPayload decode(RegistryFriendlyByteBuf buffer) {
        int size = Math.min(buffer.readableBytes(), MAX_KEPT);
        byte[] data = new byte[size];
        buffer.readBytes(data);
        buffer.skipBytes(buffer.readableBytes());
        return new LaunchPayload(data);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
