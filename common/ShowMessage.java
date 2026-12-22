package dev.skybloom;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * What the show editor and the server tell each other. The bytes are only trusted after
 * {@link #decode}: version (1), kind (1), name length (1), name, tick (4), change count (2), then per
 * change its kind (1), event id (4) and, unless removed, the {@link ShowPlan.Event}.
 *
 * @param tick where to start for {@link Kind#PERFORM}, otherwise 0
 */
public record ShowMessage(Kind kind, String show, int tick, List<ShowDraft.Change> changes) {
    public enum Kind {
        /** From the server: open the editor with these events. */
        OPEN,
        /** From the server: the events are these now, whatever the editor thought. */
        RESET,
        /** Both ways: events someone changed. */
        CHANGE,
        /** From the server: there is nothing to edit any more. From the editor: the player left. */
        CLOSE,
        /** From the editor: play it in the world, or stop. */
        PERFORM, STOP
    }

    public static final int VERSION = 1;
    private static final int HEADER = 3 + Integer.BYTES + Short.BYTES;
    public static final int MAX_FROM_SERVER = HEADER + ShowNames.MAX_LENGTH + ShowPlan.MAX_EVENTS * 5 + ShowPlan.MAX_BYTES;
    /** The game drops players who send more than 32767 bytes at once. */
    public static final int MAX_FROM_EDITOR = 30_000;

    public ShowMessage {
        if (!ShowNames.isName(show)) throw new IllegalArgumentException("bad show name");
        if (tick < 0 || tick > ShowPlan.MAX_TICK) throw new IllegalArgumentException("tick " + tick);
        changes = List.copyOf(changes);
        if (changes.size() > ShowPlan.MAX_EVENTS) throw new IllegalArgumentException("too many changes");
    }

    public ShowMessage(Kind kind, String show) {
        this(kind, show, 0, List.of());
    }

    public byte[] encode() {
        byte[] name = show.getBytes(StandardCharsets.US_ASCII);
        int size = HEADER + name.length;
        for (ShowDraft.Change change : changes) size += 5 + (change.event() == null ? 0 : change.event().encodedSize());
        ByteBuffer out = ByteBuffer.allocate(size);
        out.put((byte) VERSION).put((byte) kind.ordinal()).put((byte) name.length).put(name).putInt(tick).putShort((short) changes.size());
        for (ShowDraft.Change change : changes) {
            out.put((byte) change.kind().ordinal()).putInt(change.id());
            if (change.event() != null) change.event().encode(out);
        }
        return out.array();
    }

    /** @throws IllegalArgumentException for anything {@link #encode} would not write, or longer than {@code most} */
    public static ShowMessage decode(byte[] data, int most) {
        if (data.length > most) throw new IllegalArgumentException("too long: " + data.length);
        ByteBuffer in = ByteBuffer.wrap(data);
        try {
            int version = in.get();
            if (version != VERSION) throw new IllegalArgumentException("unsupported version " + version);
            Kind kind = constant(Kind.values(), in.get());
            byte[] name = new byte[in.get() & 0xFF];
            in.get(name);
            int tick = in.getInt(), count = in.getShort() & 0xFFFF;
            if (count > ShowPlan.MAX_EVENTS) throw new IllegalArgumentException("too many changes");
            List<ShowDraft.Change> changes = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                ShowDraft.Kind what = constant(ShowDraft.Kind.values(), in.get());
                changes.add(new ShowDraft.Change(what, in.getInt(), what == ShowDraft.Kind.REMOVE ? null : ShowPlan.Event.decode(in)));
            }
            if (in.hasRemaining()) throw new IllegalArgumentException(in.remaining() + " bytes too many");
            return new ShowMessage(kind, new String(name, StandardCharsets.US_ASCII), tick, changes);
        } catch (BufferUnderflowException e) {
            throw new IllegalArgumentException("truncated message", e);
        }
    }

    private static <E> E constant(E[] values, int index) {
        if (index < 0 || index >= values.length) throw new IllegalArgumentException("unknown kind " + index);
        return values[index];
    }
}
