package dev.skybloom.smoke;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record LaunchPayload(byte[] data) implements CustomPacketPayload {
    private static final int MAX_KEPT = 64;

    public static final String MOD_ID = "skybloom_smoke";
    public static final Type<LaunchPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "launch"));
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
