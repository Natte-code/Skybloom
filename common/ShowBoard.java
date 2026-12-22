package dev.skybloom;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The show editor: tracks along a time axis, the whole show in a small window, and the details of
 * the chosen event. Drawn through {@link TableView.Canvas}, so both loaders show the same. A change
 * is made here at once and waits in {@link #outbox} for the server, which has the last word.
 */
public final class ShowBoard {
    public static final int WIDTH = 312, HEIGHT = 212;
    private static final int WINDOW_X = 8, WINDOW_Y = 19, WINDOW_WIDTH = 176, WINDOW_HEIGHT = 98;
    private static final int SIDE_X = 190, FIELD_Y = 38, FIELD_STEP = 13, VALUE_X = SIDE_X + 54, VALUE_WIDTH = 46;
    private static final int AXIS_X = 52, AXIS_WIDTH = 252, RULER_Y = 140, RULER_HEIGHT = 11, TRACK_Y = RULER_Y + RULER_HEIGHT;
    private static final int LANES = 3, LANE_HEIGHT = 6, TRACK_HEIGHT = LANES * LANE_HEIGHT, MARK = 5;
    private static final String[] TRACKS = {"launches", "bursts", "words"};
    /** Ticks per pixel. */
    private static final double[] ZOOMS = {0.25, 0.5, 1, 2, 4, 8, 16, 32, 50};
    private static final int MAX_UNDO = 200, COPY_LATER = 10;
    /** The game's key codes; for letters what the key says, not where it is. */
    private static final int KEY_SPACE = 32, KEY_D = 68, KEY_Y = 89, KEY_Z = 90, KEY_ESCAPE = 256, KEY_ENTER = 257, KEY_BACKSPACE = 259,
        KEY_DELETE = 261, KEY_RIGHT = 262, KEY_LEFT = 263, KEY_HOME = 268, KEY_END = 269, KEY_PAD_ENTER = 335;

    private static final int PANEL = 0xffc6c6c6, LIGHT = 0xffffffff, SHADE = 0xff555555, EDGE = 0xff000000;
    private static final int DARK = 0xff373737, COPPER = 0xffb36c43, ON = 0xffe6d3c3, OFF = 0xffb4b4b4, UNUSABLE = 0xff9a9a9a;
    private static final int NIGHT = 0xff0b0d1a, NIGHT_LIGHTER = 0xff151a2e, NIGHT_LINE = 0xff2a3150, TEXT = 0xff404040, FAINT = 0xff6a6a6a;

    enum Button {
        START(8, 121, 16), PLAY(24, 121, 16), UNDO(40, 121, 16), REDO(56, 121, 16), ZOOM_OUT(72, 121, 16), ZOOM_IN(88, 121, 16),
        ADD(108, 121, 58), PERFORM(170, 121, 82), STOP(256, 121, 48), COPY(SIDE_X, 103, 55), DELETE(SIDE_X + 59, 103, 55);

        final int x, y, width, height;

        Button(int x, int y, int width) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = width == 16 ? 16 : y == 103 ? 14 : 16;
        }

        boolean has(int px, int py) {
            return px >= x && py >= y && px < x + width && py < y + height;
        }

        String key() {
            return "show.skybloom." + name().toLowerCase(Locale.ROOT);
        }
    }

    private static final String[][] ICONS = {
        {"..........", ".#......#.", ".#....###.", ".#..#####.", ".########.", ".########.", ".#..#####.", ".#....###.", ".#......#.", ".........."},
        {"..........", "..##......", "..####....", "..######..", "..########", "..########", "..######..", "..####....", "..##......", ".........."},
        {"..........", "...#......", "..##......", ".######...", "..##...#..", "...#....#.", "........#.", "........#.", ".......#..", "...####..."},
        {"..........", "......#...", "......##..", "...######.", "..#...##..", ".#....#...", ".#........", ".#........", "..#.......", "...####..."},
        {"...###....", "..#...#...", ".#.....#..", ".#.###.#..", ".#.....#..", "..#...#...", "...####...", "......##..", ".......##.", "........#."},
        {"...###....", "..#...#...", ".#..#..#..", ".#.###.#..", ".#..#..#..", "..#...#...", "...####...", "......##..", ".......##.", "........#."}};
    private static final String[] PAUSE = {"..........", "..##..##..", "..##..##..", "..##..##..", "..##..##..", "..##..##..", "..##..##..", "..##..##..", "..##..##..", ".........."};

    enum Field { TIME, RIGHT, UP, FORWARD, LEAN }

    private enum Drag { NONE, CURSOR, TIME, PLACE }

    private record Mark(int id, int x, int y, ShowPlan.Event event) {
        boolean has(int px, int py) {
            return px >= x - 1 && py >= y && px <= x + MARK && py <= y + MARK;
        }
    }

    private final String name;
    private final Supplier<Object> held;
    private final ShowPreview preview = new ShowPreview();
    private final Deque<ShowDraft.Change> before = new ArrayDeque<>(), after = new ArrayDeque<>();
    private final List<ShowMessage> outbox = new ArrayList<>();
    /** Changes made here that the server has not repeated yet, by event and in order. */
    private final Map<Integer, Deque<ShowDraft.Change>> unconfirmed = new HashMap<>();
    private ShowDraft draft = new ShowDraft(ShowPlan.EMPTY);
    private Integer chosen;
    private int cursor, zoom = 1;
    private double scroll;
    private boolean playing, closed;
    private Drag drag = Drag.NONE;
    /** The chosen event as it is being dragged; only sent when let go. */
    private ShowPlan.Event moved;
    private int dragX, dragY;
    /** Whether the mark that was clicked already was the chosen one. */
    private boolean again;
    private Field typing;
    private String typed = "";

    /** @param held the design in the player's hand: a {@link Star}, a {@link Rocket}, a {@link ShowPlan.Shell} or null */
    public ShowBoard(ShowMessage open, Supplier<Object> held) {
        name = open.show();
        this.held = held;
        reset(open);
        while (zoom < ZOOMS.length - 1 && draft.plan().length() / ZOOMS[zoom] > AXIS_WIDTH) zoom++;
    }

    // Talking to the server.

    /** What to send now. */
    public List<ShowMessage> outbox() {
        List<ShowMessage> messages = List.copyOf(outbox);
        outbox.clear();
        return messages;
    }

    public void receive(ShowMessage message) {
        if (!message.show().equals(name)) return;
        switch (message.kind()) {
            case OPEN, RESET -> reset(message);
            case CHANGE -> {
                message.changes().forEach(this::follow);
                refresh();
            }
            case CLOSE -> closed = true;
            default -> { }
        }
    }

    /**
     * While changes made here are on their way, what the server says about the same event is older
     * than they are: they will replace it there as they did here, or the server sends a reset.
     */
    private void follow(ShowDraft.Change change) {
        Deque<ShowDraft.Change> mine = unconfirmed.get(change.id());
        if (mine == null) draft.follow(change);
        else if (change.equals(mine.peek())) {
            mine.remove();
            if (mine.isEmpty()) unconfirmed.remove(change.id());
        }
    }

    private void reset(ShowMessage message) {
        unconfirmed.clear();
        draft = new ShowDraft(ShowPlan.EMPTY);
        message.changes().forEach(draft::follow);
        refresh();
    }

    private void refresh() {
        if (chosen != null && draft.get(chosen) == null) choose(null);
        preview.frame(draft.plan());
    }

    /** Whether the server has ended the editing. */
    public boolean closed() {
        return closed;
    }

    public ShowPlan plan() {
        return draft.plan();
    }

    public String name() {
        return name;
    }

    // Changing the show.

    private boolean edit(ShowDraft.Change change) {
        ShowDraft.Change undo = draft.fits(change) ? draft.inverse(change) : null;
        if (!draft.apply(change)) return false;
        before.push(undo);
        if (before.size() > MAX_UNDO) before.removeLast();
        after.clear();
        sent(change);
        return true;
    }

    private void sent(ShowDraft.Change change) {
        unconfirmed.computeIfAbsent(change.id(), id -> new ArrayDeque<>()).add(change);
        outbox.add(new ShowMessage(ShowMessage.Kind.CHANGE, name, 0, List.of(change)));
        refresh();
    }

    private void step(Deque<ShowDraft.Change> from, Deque<ShowDraft.Change> to) {
        // Someone else may have deleted what the change was about; then the one before it is next.
        while (!from.isEmpty()) {
            ShowDraft.Change change = from.pop();
            if (!draft.fits(change)) continue;
            ShowDraft.Change back = draft.inverse(change);
            if (!draft.apply(change)) continue;
            to.push(back);
            sent(change);
            if (change.event() != null) choose(change.id());
            return;
        }
    }

    private void replace(ShowPlan.Event event) {
        if (chosen != null && !event.equals(draft.get(chosen))) edit(new ShowDraft.Change(ShowDraft.Kind.CHANGE, chosen, event));
    }

    private void add(ShowPlan.Event event) {
        ShowDraft.Change change = new ShowDraft.Change(ShowDraft.Kind.ADD, draft.newId(), event);
        if (edit(change)) choose(change.id());
    }

    private void addHeld() {
        ShowPlan.Act act = act(held.get());
        if (act == null) return;
        ShowPlan.Event near = chosen == null ? null : draft.get(chosen);
        // The next one usually belongs close to the last, but rockets and shells start on the ground.
        boolean same = near != null && near.act().getClass() == act.getClass();
        double up = same ? near.up() : act instanceof ShowPlan.Burst ? 25 : 0;
        add(new ShowPlan.Event(Math.min(cursor, ShowPlan.MAX_TICK), same ? near.right() : 0, up, same ? near.forward() : 30, act));
    }

    /** What a design does in a show, or null if it is none. */
    public static ShowPlan.Act act(Object design) {
        if (design instanceof ShowPlan.Shell shell) return shell;
        if (design instanceof Star star) return new ShowPlan.Burst(star);
        return design instanceof Rocket rocket && !rocket.stages().isEmpty() ? new ShowPlan.Launch(rocket) : null;
    }

    private void choose(Integer id) {
        chosen = id;
        moved = null;
        typing = null;
        if (drag == Drag.TIME || drag == Drag.PLACE) drag = Drag.NONE;
    }

    // Time.

    public void tick() {
        preview.tick();
        if (!playing) return;
        for (ShowPlan.Event event : draft.plan().events()) if (event.tick() == cursor) preview.start(event);
        if (++cursor >= draft.plan().length()) playing = false;
        else if (cursor - scroll > AXIS_WIDTH * ZOOMS[zoom]) scroll = cursor;
    }

    private void moveCursor(int tick) {
        cursor = clamp(tick, ShowPlan.MAX_TICK);
        preview.clear();
        reveal(cursor);
    }

    private void reveal(int tick) {
        double wide = AXIS_WIDTH * ZOOMS[zoom];
        if (tick < scroll) scroll = tick;
        else if (tick > scroll + wide) scroll = tick - wide;
    }

    private void togglePlay() {
        if (!playing && cursor >= draft.plan().length()) moveCursor(0);
        playing = !playing && draft.plan().length() > 0;
    }

    /** Keeps the tick under this pixel where it is. */
    private void zoom(int by, int x) {
        double at = scroll + (x - AXIS_X) * ZOOMS[zoom];
        zoom = clamp(zoom + by, ZOOMS.length - 1);
        scrollTo(at - (x - AXIS_X) * ZOOMS[zoom]);
    }

    private void scrollTo(double tick) {
        scroll = Math.max(0, Math.min(ShowPlan.MAX_TICK, tick));
    }

    private int tickAt(int x) {
        return clamp((int) Math.round(scroll + (x - AXIS_X) * ZOOMS[zoom]), ShowPlan.MAX_TICK);
    }

    private int xAt(int tick) {
        return AXIS_X + (int) Math.floor((tick - scroll) / ZOOMS[zoom]);
    }

    private static int clamp(int value, int most) {
        return Math.max(0, Math.min(most, value));
    }

    // Mouse and keys.

    private static boolean inAxis(int x, int y) {
        return x >= AXIS_X && x < AXIS_X + AXIS_WIDTH && y >= RULER_Y && y < TRACK_Y + TRACKS.length * TRACK_HEIGHT;
    }

    private static boolean inWindow(int x, int y) {
        return x >= WINDOW_X && y >= WINDOW_Y && x < WINDOW_X + WINDOW_WIDTH && y < WINDOW_Y + WINDOW_HEIGHT;
    }

    /** @return whether a button was pressed, which should make a sound */
    public boolean press(int x, int y, int mouse, boolean shift) {
        if (mouse != 0 || drag != Drag.NONE) return false;
        finishTyping();
        dragX = x;
        dragY = y;
        if (inAxis(x, y)) {
            Integer hit = y < TRACK_Y ? null : hit(marks(), x, y);
            if (hit == null) {
                if (y >= TRACK_Y) choose(null);
                playing = false;
                moveCursor(tickAt(x));
                drag = Drag.CURSOR;
            } else {
                again = hit.equals(chosen);
                choose(hit);
                drag = Drag.TIME;
            }
            return false;
        }
        if (inWindow(x, y)) {
            Integer hit = nearest(x, y);
            if (hit != null) choose(hit);
            if (hit != null) drag = Drag.PLACE;
            return false;
        }
        for (Button button : Button.values()) {
            if (button.has(x, y) && usable(button)) {
                press(button);
                return true;
            }
        }
        for (Field field : fields()) {
            int part = part(field, x, y);
            if (part == 0) {
                typing = field;
                typed = "";
            } else if (part != NOWHERE) {
                nudge(field, part, shift);
                return true;
            }
        }
        return false;
    }

    private void press(Button button) {
        switch (button) {
            case START -> {
                playing = false;
                moveCursor(0);
            }
            case PLAY -> togglePlay();
            case UNDO -> step(before, after);
            case REDO -> step(after, before);
            case ZOOM_OUT -> zoom(1, AXIS_X + AXIS_WIDTH / 2);
            case ZOOM_IN -> zoom(-1, AXIS_X + AXIS_WIDTH / 2);
            case ADD -> addHeld();
            case PERFORM -> outbox.add(new ShowMessage(ShowMessage.Kind.PERFORM, name, cursor < draft.plan().length() ? Math.min(cursor, ShowPlan.MAX_TICK) : 0, List.of()));
            case STOP -> outbox.add(new ShowMessage(ShowMessage.Kind.STOP, name));
            case COPY -> copy();
            case DELETE -> delete();
        }
    }

    private void copy() {
        ShowPlan.Event event = draft.get(chosen);
        add(event.at(clamp(event.tick() + COPY_LATER, ShowPlan.MAX_TICK)));
    }

    private void delete() {
        edit(new ShowDraft.Change(ShowDraft.Kind.REMOVE, chosen, null));
    }

    private boolean usable(Button button) {
        return switch (button) {
            case UNDO -> !before.isEmpty();
            case REDO -> !after.isEmpty();
            case ADD -> act(held.get()) != null;
            case PLAY, PERFORM -> draft.plan().length() > 0;
            case COPY, DELETE -> chosen != null;
            case ZOOM_IN -> zoom > 0;
            case ZOOM_OUT -> zoom < ZOOMS.length - 1;
            default -> true;
        };
    }

    public void drag(int x, int y) {
        if (drag == Drag.CURSOR) moveCursor(tickAt(x));
        if (drag != Drag.TIME && drag != Drag.PLACE) return;
        ShowPlan.Event event = draft.get(chosen);
        // A click that trembles does not move anything.
        if (moved == null && Math.abs(x - dragX) + Math.abs(y - dragY) < 2) return;
        if (drag == Drag.TIME) {
            moved = event.at(clamp((int) Math.round(event.tick() + (x - dragX) * ZOOMS[zoom]), ShowPlan.MAX_TICK));
        } else {
            double scale = preview.scale(WINDOW_WIDTH, WINDOW_HEIGHT);
            moved = event.at(limit(Math.round(event.right() + (x - dragX) / scale), ShowPlan.MAX_DISTANCE),
                limit(Math.round(event.up() - (y - dragY) / scale), ShowPlan.MAX_DISTANCE), event.forward());
        }
    }

    public void release() {
        ShowPlan.Event event = moved;
        if (drag == Drag.TIME && event == null && again) chooseBelow();
        drag = Drag.NONE;
        moved = null;
        if (event != null) replace(event);
    }

    /** @param up how far the wheel turned away from the player */
    public void scroll(int x, int y, double up, boolean control, boolean shift) {
        int direction = up > 0 ? 1 : -1;
        if (up == 0 || drag != Drag.NONE) return;
        if (inAxis(x, y)) {
            if (control) zoom(-direction, x);
            else scrollTo(scroll - direction * 24 * ZOOMS[zoom]);
            return;
        }
        for (Field field : fields()) if (part(field, x, y) != NOWHERE) nudge(field, direction, shift);
    }

    /** @return whether the key did something */
    public boolean key(int code, boolean control, boolean shift) {
        if (typing != null) {
            switch (code) {
                case KEY_ENTER, KEY_PAD_ENTER -> finishTyping();
                case KEY_ESCAPE -> typing = null;
                case KEY_BACKSPACE -> typed = typed.isEmpty() ? "" : typed.substring(0, typed.length() - 1);
                default -> { }
            }
            return true;
        }
        if (drag != Drag.NONE) return code != KEY_ESCAPE;
        if (control) {
            if (code == KEY_Z && !shift) step(before, after);
            else if (code == KEY_Y || code == KEY_Z) step(after, before);
            else if (code == KEY_D && chosen != null) copy();
            else return false;
            return true;
        }
        switch (code) {
            case KEY_SPACE -> togglePlay();
            case KEY_HOME -> press(Button.START);
            case KEY_END -> {
                playing = false;
                moveCursor(draft.plan().events().isEmpty() ? 0 : draft.plan().events().getLast().tick());
            }
            case KEY_LEFT, KEY_RIGHT -> {
                int by = code == KEY_LEFT ? -1 : 1;
                if (chosen != null) nudge(Field.TIME, by, shift);
                else moveCursor(cursor + by * (shift ? 20 : 1));
            }
            case KEY_DELETE, KEY_BACKSPACE -> {
                if (chosen == null) return false;
                delete();
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** @return whether the character went into a field */
    public boolean type(char c) {
        if (typing == null) return false;
        if ((c >= '0' && c <= '9' || c == '.' || c == ',' || c == '-') && typed.length() < 7) typed += c == ',' ? '.' : c;
        return true;
    }

    private void finishTyping() {
        Field field = typing;
        typing = null;
        if (field == null || chosen == null || typed.isEmpty()) return;
        try {
            double value = Double.parseDouble(typed);
            set(field, field == Field.TIME ? value * 20 : value);
        } catch (NumberFormatException notANumber) {
            // The old value stays.
        }
    }

    // The chosen event.

    private ShowPlan.Event shown() {
        return moved != null ? moved : chosen == null ? null : draft.get(chosen);
    }

    private List<Field> fields() {
        ShowPlan.Event event = shown();
        if (event == null) return List.of();
        return event.act() instanceof ShowPlan.Burst ? List.of(Field.TIME, Field.RIGHT, Field.UP, Field.FORWARD) : List.of(Field.values());
    }

    private static double value(Field field, ShowPlan.Event event) {
        return switch (field) {
            case TIME -> event.tick();
            case RIGHT -> event.right();
            case UP -> event.up();
            case FORWARD -> event.forward();
            case LEAN -> event.act() instanceof ShowPlan.Shell shell ? shell.lean() : ((ShowPlan.Launch) event.act()).lean();
        };
    }

    private void nudge(Field field, int by, boolean much) {
        int step = field == Field.LEAN ? much ? 15 : 5 : much ? field == Field.TIME ? 20 : 5 : 1;
        if (chosen != null) set(field, value(field, draft.get(chosen)) + by * step);
    }

    private void set(Field field, double value) {
        ShowPlan.Event event = draft.get(chosen);
        double near = limit(value, ShowPlan.MAX_DISTANCE);
        replace(switch (field) {
            case TIME -> event.at(clamp((int) Math.round(value), ShowPlan.MAX_TICK));
            case RIGHT -> event.at(near, event.up(), event.forward());
            case UP -> event.at(event.right(), near, event.forward());
            case FORWARD -> event.at(event.right(), event.up(), near);
            case LEAN -> event.with(leaning(event.act(), (int) Math.round(limit(value, ShowPlan.MAX_LEAN))));
        });
        if (field == Field.TIME) reveal(draft.get(chosen).tick());
    }

    private static ShowPlan.Act leaning(ShowPlan.Act act, int degrees) {
        return act instanceof ShowPlan.Shell shell ? new ShowPlan.Shell(shell.caliber(), shell.rocket(), degrees)
            : ShowPlan.Launch.leaning(((ShowPlan.Launch) act).rocket(), degrees);
    }

    private static double limit(double value, double most) {
        return Math.max(-most, Math.min(most, value));
    }

    private static final int NOWHERE = -2;

    /** Which part of a field is there: -1 less, 0 the value, 1 more, or {@link #NOWHERE}. */
    private static int part(Field field, int x, int y) {
        int top = FIELD_Y + field.ordinal() * FIELD_STEP;
        if (y < top || y >= top + 12 || x < VALUE_X - 12 || x >= VALUE_X + VALUE_WIDTH + 12) return NOWHERE;
        return x < VALUE_X ? -1 : x < VALUE_X + VALUE_WIDTH ? 0 : 1;
    }

    // The tracks.

    private static int track(ShowPlan.Event event) {
        return !(event.act() instanceof ShowPlan.Burst) ? 0 : Shapes.isWord(event.face().shape()) ? 2 : 1;
    }

    /** Every event in view. Those close together in time lie below each other. */
    private List<Mark> marks() {
        int[][] ends = new int[TRACKS.length][LANES];
        for (int[] lanes : ends) java.util.Arrays.fill(lanes, Integer.MIN_VALUE);
        List<Mark> marks = new ArrayList<>();
        for (int id : draft.ids()) {
            ShowPlan.Event event = moved != null && id == chosen ? moved : draft.get(id);
            int x = xAt(event.tick()), track = track(event), lane = 0;
            for (int i = 1; i < LANES; i++) if (ends[track][lane] >= x && ends[track][i] < ends[track][lane]) lane = i;
            ends[track][lane] = x + MARK;
            if (x >= AXIS_X && x + MARK <= AXIS_X + AXIS_WIDTH) marks.add(new Mark(id, x, TRACK_Y + track * TRACK_HEIGHT + lane * LANE_HEIGHT, event));
        }
        return marks;
    }

    /** Clicking a mark once more goes on to one that lies hidden under it. */
    private void chooseBelow() {
        List<Integer> here = marks().stream().filter(mark -> mark.has(dragX, dragY)).map(Mark::id).toList();
        if (here.contains(chosen)) choose(here.get((here.indexOf(chosen) + here.size() - 1) % here.size()));
    }

    /** The chosen mark lies on top. */
    private Integer hit(List<Mark> marks, int x, int y) {
        for (Mark mark : marks) if (chosen != null && mark.id() == chosen && mark.has(x, y)) return chosen;
        for (int i = marks.size() - 1; i >= 0; i--) if (marks.get(i).has(x, y)) return marks.get(i).id();
        return null;
    }

    /** The event closest to a place in the window, the chosen one first. */
    private Integer nearest(int x, int y) {
        Integer best = null;
        double least = 5;
        for (int id : draft.ids()) {
            double[] at = preview.pixel(draft.get(id).right(), draft.get(id).up(), WINDOW_WIDTH, WINDOW_HEIGHT);
            double far = Math.hypot(at[0] - (x - WINDOW_X), at[1] - (y - WINDOW_Y)) - (chosen != null && chosen == id ? 2 : 0);
            if (far < least) {
                least = far;
                best = id;
            }
        }
        return best;
    }

    // Drawing.

    public void paint(TableView.Canvas c, int mouseX, int mouseY, double partial) {
        c.fill(1, 0, WIDTH - 2, HEIGHT, EDGE);
        c.fill(0, 1, WIDTH, HEIGHT - 2, EDGE);
        c.fill(1, 1, WIDTH - 2, HEIGHT - 2, SHADE);
        c.fill(1, 1, WIDTH - 4, HEIGHT - 4, LIGHT);
        c.fill(3, 3, WIDTH - 6, HEIGHT - 6, PANEL);
        c.text(TableView.Line.of("show.skybloom.title", TEXT, name), 8, 7);
        TableView.Line time = TableView.Line.of("show.skybloom.time", TEXT, clock(cursor), clock(draft.plan().length()));
        c.text(time, WIDTH - 8 - c.width(time), 7);

        c.batch(() -> window(c, partial));
        c.batch(() -> buttons(c, mouseX, mouseY));
        for (Button button : Button.values()) {
            if (button.ordinal() < ICONS.length) continue;
            TableView.Line label = TableView.Line.of(button.key(), usable(button) ? TEXT : FAINT);
            c.text(label, button.x + (button.width - c.width(label) + 1) / 2, button.y + (button.height - 8) / 2);
        }
        details(c);
        c.batch(() -> tracks(c, mouseX, mouseY));
        for (int i = 0; i < TRACKS.length; i++) c.text(TableView.Line.of("show.skybloom.track." + TRACKS[i], TEXT), 8, TRACK_Y + i * TRACK_HEIGHT + 5);
        int step = labelStep();
        for (int tick = (int) Math.ceil(scroll / step) * step; xAt(tick) < AXIS_X + AXIS_WIDTH - 24; tick += step) {
            c.text(literal(clock(tick), 0xffaab0c8), xAt(tick) + 2, RULER_Y + 2);
        }
    }

    private static TableView.Line literal(String text, int color) {
        return TableView.Line.of("table.skybloom.number", color, text);
    }

    /** Whole seconds between two times on the ruler, so that they have room. */
    private int labelStep() {
        for (int seconds : new int[] {1, 2, 5, 10, 20, 30, 60, 120}) if (seconds * 20 / ZOOMS[zoom] >= 34) return seconds * 20;
        return 300 * 20;
    }

    static String clock(int ticks) {
        return String.format(Locale.ROOT, "%d:%02d", ticks / 1200, ticks / 20 % 60) + (ticks % 20 == 0 ? "" : String.format(Locale.ROOT, ".%02d", ticks % 20 * 5));
    }

    private void window(TableView.Canvas c, double partial) {
        c.fill(WINDOW_X - 1, WINDOW_Y - 1, WINDOW_WIDTH + 2, WINDOW_HEIGHT + 2, DARK);
        c.fill(WINDOW_X, WINDOW_Y, WINDOW_WIDTH, WINDOW_HEIGHT, NIGHT);
        preview.paint(c, WINDOW_X, WINDOW_Y, WINDOW_WIDTH, WINDOW_HEIGHT, partial);
        // Where things are, faint so that they do not look like sparks.
        for (int id : draft.ids()) if (chosen == null || id != chosen) spot(c, draft.get(id), 1, 0x50000000);
        if (shown() != null) {
            spot(c, shown(), 3, 0xffffffff);
            spot(c, shown(), 1, 0xff000000);
        }
    }

    private void spot(TableView.Canvas c, ShowPlan.Event event, int size, int alpha) {
        double[] at = preview.pixel(event.right(), event.up(), WINDOW_WIDTH, WINDOW_HEIGHT);
        int x = (int) Math.round(at[0]) - size / 2, y = (int) Math.round(at[1]) - size / 2;
        if (x < 0 || y < 0 || x + size > WINDOW_WIDTH || y + size > WINDOW_HEIGHT) return;
        c.fill(WINDOW_X + x, WINDOW_Y + y, size, size, alpha | Dyes.glow(event.face().colors().getFirst()));
    }

    private void buttons(TableView.Canvas c, int mouseX, int mouseY) {
        for (Button b : Button.values()) {
            boolean usable = usable(b), on = b == Button.PLAY && playing;
            c.fill(b.x, b.y, b.width, b.height, on ? COPPER : b.has(mouseX, mouseY) && usable ? LIGHT : SHADE);
            c.fill(b.x + 1, b.y + 1, b.width - 2, b.height - 2, on ? ON : usable ? OFF : UNUSABLE);
            if (b.ordinal() >= ICONS.length) continue;
            String[] icon = on ? PAUSE : ICONS[b.ordinal()];
            for (int y = 0; y < icon.length; y++) {
                for (int x = 0; x < icon[y].length(); x++) if (icon[y].charAt(x) == '#') c.fill(b.x + 3 + x, b.y + 3 + y, 1, 1, usable ? TEXT : FAINT);
            }
        }
        for (Field field : fields()) {
            int y = FIELD_Y + field.ordinal() * FIELD_STEP, over = part(field, mouseX, mouseY);
            for (int side = -1; side <= 1; side += 2) {
                int x = side < 0 ? VALUE_X - 12 : VALUE_X + VALUE_WIDTH;
                c.fill(x, y, 12, 12, over == side ? LIGHT : SHADE);
                c.fill(x + 1, y + 1, 10, 10, OFF);
                c.fill(x + 4, y + 5, 5, 1, TEXT);
                if (side > 0) c.fill(x + 6, y + 3, 1, 5, TEXT);
            }
            c.fill(VALUE_X, y, VALUE_WIDTH, 12, typing == field ? COPPER : DARK);
            c.fill(VALUE_X + 1, y + 1, VALUE_WIDTH - 2, 10, EDGE);
        }
    }

    private void details(TableView.Canvas c) {
        ShowPlan.Event event = shown();
        if (event == null) {
            c.wrapped(TableView.Line.of(draft.events().isEmpty() ? "show.skybloom.empty" : "show.skybloom.none", FAINT), SIDE_X, WINDOW_Y + 1, WIDTH - 8 - SIDE_X);
            return;
        }
        Star face = event.face();
        c.text(TableView.Line.of(event.act() instanceof ShowPlan.Shell shell ? "item.skybloom." + shell.caliber().item : "show.skybloom.kind." + TRACKS[track(event)], FAINT), SIDE_X, WINDOW_Y);
        c.text(Shapes.isWord(face.shape()) && face.shape() != Shapes.DRAWING ? literal(face.text(), TEXT)
            : TableView.Line.of("shape.skybloom." + Shapes.key(face.shape()), TEXT), SIDE_X, WINDOW_Y + 9);
        for (Field field : fields()) {
            int y = FIELD_Y + field.ordinal() * FIELD_STEP + 2;
            c.text(TableView.Line.of("show.skybloom.field." + field.name().toLowerCase(Locale.ROOT), TEXT), SIDE_X, y);
            double value = value(field, event);
            c.text(literal(typing == field ? typed + "_" : field == Field.TIME ? String.format(Locale.ROOT, "%.2f", value / 20) : ShowLibrary.number(value), LIGHT), VALUE_X + 3, y);
        }
    }

    private void tracks(TableView.Canvas c, int mouseX, int mouseY) {
        int bottom = TRACK_Y + TRACKS.length * TRACK_HEIGHT;
        c.fill(AXIS_X - 1, RULER_Y - 1, AXIS_WIDTH + 2, bottom - RULER_Y + 2, DARK);
        c.fill(AXIS_X, RULER_Y, AXIS_WIDTH, RULER_HEIGHT, EDGE);
        for (int i = 0; i < TRACKS.length; i++) c.fill(AXIS_X, TRACK_Y + i * TRACK_HEIGHT, AXIS_WIDTH, TRACK_HEIGHT, i % 2 == 0 ? NIGHT : NIGHT_LIGHTER);
        int step = labelStep();
        for (int tick = (int) Math.ceil(scroll / step) * step; xAt(tick) < AXIS_X + AXIS_WIDTH; tick += step) c.fill(xAt(tick), RULER_Y, 1, bottom - RULER_Y, NIGHT_LINE);
        List<Mark> marks = new ArrayList<>(marks());
        if (chosen != null) marks.sort(java.util.Comparator.comparing(mark -> mark.id() == chosen));
        Integer over = inAxis(mouseX, mouseY) ? hit(marks, mouseX, mouseY) : null;
        for (Mark mark : marks) {
            boolean lit = chosen != null && mark.id() == chosen;
            if (lit || over != null && over == mark.id()) c.fill(mark.x() - (mark.x() > AXIS_X ? 1 : 0), mark.y(), MARK + 1, MARK + 1, lit ? LIGHT : COPPER);
            c.fill(mark.x(), mark.y() + 1, MARK - 1, MARK - 1, 0xff000000 | Dyes.glow(mark.event().face().colors().getFirst()));
        }
        int x = xAt(cursor);
        if (x >= AXIS_X && x < AXIS_X + AXIS_WIDTH) c.fill(x, RULER_Y, 1, bottom - RULER_Y, COPPER);
    }

    /** What to say about the place under the mouse, or an empty list. */
    public List<TableView.Line> tooltip(int mouseX, int mouseY) {
        List<TableView.Line> lines = new ArrayList<>();
        if (drag == Drag.TIME && moved != null) lines.add(literal(clock(moved.tick()), LIGHT));
        if (drag != Drag.NONE) return lines;
        for (Button b : Button.values()) if (b.has(mouseX, mouseY)) lines.add(TableView.Line.of(b.key() + ".hint", LIGHT));
        for (Field field : fields()) {
            if (mouseX >= SIDE_X && mouseX < VALUE_X - 12 && part(field, VALUE_X, mouseY) == 0 || part(field, mouseX, mouseY) != NOWHERE) {
                lines.add(TableView.Line.of("show.skybloom.field." + field.name().toLowerCase(Locale.ROOT) + ".hint", LIGHT));
            }
        }
        if (!inAxis(mouseX, mouseY)) return lines;
        List<Mark> marks = marks();
        Integer hit = hit(marks, mouseX, mouseY);
        if (hit == null) return lines;
        ShowPlan.Event event = draft.get(hit);
        lines.add(literal(clock(event.tick()), LIGHT));
        if (event.act() instanceof ShowPlan.Shell shell) lines.add(TableView.Line.of("item.skybloom." + shell.caliber().item, LIGHT));
        for (Star star : event.act().all()) lines.add(TableView.Line.of("shape.skybloom." + Shapes.key(star.shape()), 0xffaaaaaa));
        return lines;
    }
}
