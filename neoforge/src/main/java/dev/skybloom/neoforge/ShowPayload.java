package dev.skybloom.neoforge;

import dev.skybloom.ShowMessage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The raw bytes of one {@link ShowMessage}, to or from the show editor; checked by the receiver, exactly like {@link LaunchPayload}. */
public record ShowPayload(Type<ShowPayload> type, byte[] data) implements CustomPacketPayload {
    /** From the editor to the server. */
    public static final Type<ShowPayload> EDIT = new Type<>(ResourceLocation.fromNamespaceAndPath("skybloom", "show_edit"));
    /** From the server to the editor. */
    public static final Type<ShowPayload> VIEW = new Type<>(ResourceLocation.fromNamespaceAndPath("skybloom", "show_view"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShowPayload> EDIT_CODEC = codec(EDIT, ShowMessage.MAX_FROM_EDITOR);
    public static final StreamCodec<RegistryFriendlyByteBuf, ShowPayload> VIEW_CODEC = codec(VIEW, ShowMessage.MAX_FROM_SERVER);

    private static StreamCodec<RegistryFriendlyByteBuf, ShowPayload> codec(Type<ShowPayload> type, int most) {
        return StreamCodec.of((buffer, payload) -> buffer.writeBytes(payload.data()), buffer -> {
            // One more than allowed, so that a longer one is rejected instead of cut down.
            byte[] data = new byte[Math.min(buffer.readableBytes(), most + 1)];
            buffer.readBytes(data);
            buffer.skipBytes(buffer.readableBytes());
            return new ShowPayload(type, data);
        });
    }
}
