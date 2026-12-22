package dev.skybloom.fabric;

import dev.skybloom.DrawingEdit;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** The raw bytes of one {@link DrawingEdit}; checked by the receiver, exactly like {@link LaunchPayload}. */
public record DrawingPayload(byte[] data) implements CustomPayload {
    /** One more than the largest valid frame, so an oversized one is rejected instead of cut down. */
    private static final int MAX_KEPT = DrawingEdit.MAX_ENCODED_SIZE + 1;

    public static final Id<DrawingPayload> ID = new Id<>(SkybloomItems.id("drawing"));
    public static final PacketCodec<RegistryByteBuf, DrawingPayload> CODEC = PacketCodec.of(
        (payload, buf) -> buf.writeBytes(payload.data),
        buf -> {
            byte[] data = new byte[Math.min(buf.readableBytes(), MAX_KEPT)];
            buf.readBytes(data);
            buf.skipBytes(buf.readableBytes());
            return new DrawingPayload(data);
        });

    @Override public Id<DrawingPayload> getId() {
        return ID;
    }
}
