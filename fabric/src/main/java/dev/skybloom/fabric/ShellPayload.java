package dev.skybloom.fabric;

import dev.skybloom.ShellEvent;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** The raw bytes of one {@link ShellEvent}; checked by the receiver, exactly like {@link LaunchPayload}. */
public record ShellPayload(byte[] data) implements CustomPayload {
    /** One more than the largest valid frame, so an oversized one is rejected instead of cut down. */
    private static final int MAX_KEPT = ShellEvent.MAX_ENCODED_SIZE + 1;

    public static final Id<ShellPayload> ID = new Id<>(SkybloomItems.id("shell"));
    public static final PacketCodec<RegistryByteBuf, ShellPayload> CODEC = PacketCodec.of(
        (payload, buf) -> buf.writeBytes(payload.data),
        buf -> {
            byte[] data = new byte[Math.min(buf.readableBytes(), MAX_KEPT)];
            buf.readBytes(data);
            buf.skipBytes(buf.readableBytes());
            return new ShellPayload(data);
        });

    @Override public Id<ShellPayload> getId() {
        return ID;
    }
}
