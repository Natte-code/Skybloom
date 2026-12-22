package dev.skybloom.fabric;

import dev.skybloom.ShowMessage;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** The raw bytes of one {@link ShowMessage}, to or from the show editor; checked by the receiver, exactly like {@link LaunchPayload}. */
public record ShowPayload(Id<ShowPayload> id, byte[] data) implements CustomPayload {
    /** From the editor to the server. */
    public static final Id<ShowPayload> EDIT = new Id<>(SkybloomItems.id("show_edit"));
    /** From the server to the editor. */
    public static final Id<ShowPayload> VIEW = new Id<>(SkybloomItems.id("show_view"));
    public static final PacketCodec<RegistryByteBuf, ShowPayload> EDIT_CODEC = codec(EDIT, ShowMessage.MAX_FROM_EDITOR);
    public static final PacketCodec<RegistryByteBuf, ShowPayload> VIEW_CODEC = codec(VIEW, ShowMessage.MAX_FROM_SERVER);

    private static PacketCodec<RegistryByteBuf, ShowPayload> codec(Id<ShowPayload> id, int most) {
        return PacketCodec.of((payload, buf) -> buf.writeBytes(payload.data), buf -> {
            // One more than allowed, so that a longer one is rejected instead of cut down.
            byte[] data = new byte[Math.min(buf.readableBytes(), most + 1)];
            buf.readBytes(data);
            buf.skipBytes(buf.readableBytes());
            return new ShowPayload(id, data);
        });
    }

    @Override public Id<ShowPayload> getId() {
        return id;
    }
}
