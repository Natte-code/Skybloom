package dev.skybloom.neoforge;

import dev.skybloom.ShellEvent;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** One {@link ShellEvent} on its way to a client. */
public record ShellPayload(byte[] data) implements CustomPacketPayload {
    /** One byte more than the largest valid frame, for the same reason as in {@link LaunchPayload}. */
    private static final int MAX_KEPT = ShellEvent.MAX_ENCODED_SIZE + 1;

    public static final Type<ShellPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("skybloom", "shell"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShellPayload> CODEC = StreamCodec.of(
            (buffer, payload) -> buffer.writeBytes(payload.data()),
            ShellPayload::decode);

    private static ShellPayload decode(RegistryFriendlyByteBuf buffer) {
        int size = Math.min(buffer.readableBytes(), MAX_KEPT);
        byte[] data = new byte[size];
        buffer.readBytes(data);
        buffer.skipBytes(buffer.readableBytes());
        return new ShellPayload(data);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
