package dev.skybloom;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;

/**
 * What a client sends when the player is done drawing. Like the launches, the bytes are only trusted
 * after {@link #decode}: hand (1), then nothing for an empty drawing or the {@link Drawing}.
 *
 * @param offHand which hand holds the pattern
 * @param drawing a drawing, or empty to clear the pattern
 */
public record DrawingEdit(boolean offHand, String drawing) {
    public static final int MAX_ENCODED_SIZE = 1 + Drawing.MAX_ENCODED_SIZE;

    public DrawingEdit {
        if (!drawing.isEmpty() && !Drawing.isDrawing(drawing)) throw new IllegalArgumentException("not a drawing");
    }

    public byte[] encode() {
        ByteBuffer out = ByteBuffer.allocate(1 + (drawing.isEmpty() ? 0 : Drawing.encodedSize(drawing)));
        out.put((byte) (offHand ? 1 : 0));
        if (!drawing.isEmpty()) Drawing.encode(drawing, out);
        return out.array();
    }

    /** @throws IllegalArgumentException for anything {@link #encode} would not write */
    public static DrawingEdit decode(byte[] data) {
        ByteBuffer in = ByteBuffer.wrap(data);
        try {
            int hand = in.get();
            if (hand != 0 && hand != 1) throw new IllegalArgumentException("hand " + hand);
            DrawingEdit edit = new DrawingEdit(hand == 1, in.hasRemaining() ? Drawing.decode(in) : "");
            if (in.hasRemaining()) throw new IllegalArgumentException(in.remaining() + " bytes too many");
            return edit;
        } catch (BufferUnderflowException e) {
            throw new IllegalArgumentException("truncated drawing", e);
        }
    }
}
