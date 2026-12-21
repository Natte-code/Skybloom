package dev.skybloom.fabric;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Carries the raw bytes of one {@link dev.skybloom.LaunchEvent}. The codec never throws on bad
 * input: it keeps at most a small prefix and the receiver validates it with LaunchEvent.decode,
 * so a malformed packet is dropped instead of disconnecting the player.
 */
public record LaunchPayload(byte[] data) implements CustomPayload {
    /**
     * One byte more than the largest valid frame, so an oversized frame stays oversized and is
     * rejected by LaunchEvent.decode instead of being cut down to something that might decode.
     */
    private static final int MAX_KEPT = dev.skybloom.LaunchEvent.MAX_ENCODED_SIZE + 1;

    public static final Id<LaunchPayload> ID = new Id<>(Identifier.of("skybloom", "launch"));
    public static final PacketCodec<RegistryByteBuf, LaunchPayload> CODEC = PacketCodec.of(
        (payload, buf) -> buf.writeBytes(payload.data),
        buf -> {
            byte[] data = new byte[Math.min(buf.readableBytes(), MAX_KEPT)];
            buf.readBytes(data);
            buf.skipBytes(buf.readableBytes());
            return new LaunchPayload(data);
        });

    @Override public Id<LaunchPayload> getId() {
        return ID;
    }
}
