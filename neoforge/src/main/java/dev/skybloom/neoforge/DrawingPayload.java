package dev.skybloom.neoforge;

import dev.skybloom.DrawingEdit;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** One {@link DrawingEdit} on its way to the server. */
public record DrawingPayload(byte[] data) implements CustomPacketPayload {
    /** One byte more than the largest valid frame, for the same reason as in {@link LaunchPayload}. */
    private static final int MAX_KEPT = DrawingEdit.MAX_ENCODED_SIZE + 1;

    public static final Type<DrawingPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("skybloom", "drawing"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DrawingPayload> CODEC = StreamCodec.of(
            (buffer, payload) -> buffer.writeBytes(payload.data()),
            DrawingPayload::decode);

    private static DrawingPayload decode(RegistryFriendlyByteBuf buffer) {
        int size = Math.min(buffer.readableBytes(), MAX_KEPT);
        byte[] data = new byte[size];
        buffer.readBytes(data);
        buffer.skipBytes(buffer.readableBytes());
        return new DrawingPayload(data);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
