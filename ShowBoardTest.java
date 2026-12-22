import dev.skybloom.*;
import java.util.*;

/** The show editor's screen without a game: what the mouse and keys do, and that it draws inside itself. */
class ShowBoardTest {
    static Object held;

    static void check(boolean condition, Object what) {
        if (!condition) throw new AssertionError(what);
    }

    static ShowBoard board(ShowPlan plan) {
        return new ShowBoard(new ShowMessage(ShowMessage.Kind.OPEN, "test", 0, new ShowDraft(plan).all()), () -> held);
    }

    static void click(ShowBoard board, int x, int y) {
        board.press(x, y, 0, false);
        board.release();
    }

    static final int[] PLAY = {30, 128}, UNDO = {46, 128}, REDO = {62, 128}, ADD = {120, 128}, PERFORM = {200, 128}, DELETE = {270, 110}, COPY = {200, 110};

    static void click(ShowBoard board, int[] at) {
        click(board, at[0], at[1]);
    }

    static ShowPlan.Event only(ShowBoard board) {
        check(board.plan().events().size() == 1, "one event but " + board.plan().events().size());
        return board.plan().events().get(0);
    }

    static final class Canvas implements TableView.Canvas {
        final Set<String> keys = new TreeSet<>();
        int fills;

        public void fill(int x, int y, int w, int h, int color) {
            fills++;
            check(w > 0 && h > 0 && x >= 0 && y >= 0 && x + w <= ShowBoard.WIDTH && y + h <= ShowBoard.HEIGHT, "outside: " + x + " " + y + " " + w + " " + h);
        }
        public void text(TableView.Line line, int x, int y) {
            keys.add(line.key());
            check(x >= 0 && y >= 0 && y + 8 <= ShowBoard.HEIGHT, "text outside: " + line);
        }
        public void wrapped(TableView.Line line, int x, int y, int width) { keys.add(line.key()); }
        public int width(TableView.Line line) { return 30; }
        public void ghost(String id, int x, int y) {}
        public void batch(Runnable fills) { fills.run(); }
    }

    static void editing() {
        held = null;
        ShowBoard board = board(ShowPlan.EMPTY);
        click(board, ADD);
        click(board, PLAY);
        click(board, DELETE);
        click(board, UNDO);
        check(board.plan().events().isEmpty() && board.outbox().isEmpty(), "nothing in the hand, nothing to do");
        held = Showcase.star(Shapes.HEART);
        click(board, 52 + 80, 170);
        click(board, ADD);
        check(only(board).tick() == 40 && only(board).act() instanceof ShowPlan.Burst, "added at the cursor: " + only(board));
        var sent = board.outbox();
        check(sent.size() == 1 && sent.get(0).changes().get(0).kind() == ShowDraft.Kind.ADD && board.outbox().isEmpty(), "sent once");

        // Drag along the axis: half a tick per pixel at this zoom.
        int markX = 52 + 80 + 2, markY = 151 + 18 + 2;
        board.press(markX, markY, 0, false);
        board.drag(markX + 1, markY);
        board.release();
        check(only(board).tick() == 40 && board.outbox().isEmpty(), "a trembling click");
        board.press(markX, markY, 0, false);
        board.drag(markX + 10, markY);
        board.drag(markX + 40, markY);
        check(board.outbox().isEmpty(), "nothing is sent while dragging");
        board.release();
        check(only(board).tick() == 60 && board.outbox().size() == 1, "moved: " + only(board));
        click(board, UNDO);
        check(only(board).tick() == 40, "undo");
        click(board, REDO);
        check(only(board).tick() == 60, "redo");
        board.press(markX + 40, markY, 0, false);
        board.drag(-10_000, markY);
        board.release();
        check(only(board).tick() == 0, "never before the start");

        // Typing into the fields.
        type(board, 0, "12,5");
        check(only(board).tick() == 250, "time in seconds: " + only(board));
        type(board, 1, "-20");
        type(board, 2, "999");
        type(board, 3, "4.25");
        check(only(board).right() == -20 && only(board).up() == ShowPlan.MAX_DISTANCE && only(board).forward() == 4.25, "places: " + only(board));
        type(board, 1, "--1.2.");
        type(board, 1, "");
        check(only(board).right() == -20, "rubbish changes nothing");
        board.scroll(250, 42, 1, false, true);
        check(only(board).tick() == 270, "scrolling over a field");
        click(board, 250, 42);
        board.type('9');
        check(board.key(256, false, false) && only(board).tick() == 270, "escape leaves the field");
        check(!board.key(256, false, false), "and the next one the screen");

        // In the window.
        type(board, 1, "0");
        type(board, 2, "25");
        ShowPlan.Event before = only(board);
        boolean moved = false;
        for (int y = 19; y < 117 && !moved; y += 2) {
            board.press(96, y, 0, false);
            board.drag(116, y);
            board.release();
            moved = !only(board).equals(before);
        }
        check(moved && only(board).right() > 5 && only(board).up() == 25 && only(board).tick() == before.tick(), "dragged in the window: " + only(board));

        click(board, COPY);
        check(board.plan().events().size() == 2 && board.plan().events().get(1).tick() == 280, "copied");
        board.key(261, false, false);
        check(only(board).tick() == 270, "the copy was chosen and is gone");
        held = Showcase.FINALE;
        click(board, ADD);
        ShowPlan.Event rocket = board.plan().events().stream().filter(e -> e.act() instanceof ShowPlan.Launch).findFirst().orElseThrow();
        check(rocket.up() == 0 && ((ShowPlan.Launch) rocket.act()).straightUp(), "a rocket starts on the ground");
        type(board, 4, "-90");
        check(board.plan().events().stream().anyMatch(e -> e.act() instanceof ShowPlan.Launch l && l.lean() == -60), "leans as far as allowed");
        type(board, 4, "0");
        check(board.plan().events().stream().anyMatch(e -> e.act() instanceof ShowPlan.Launch l && l.straightUp()), "and straight again");
        held = new ShowPlan.Shell(Caliber.SIXTEEN_INCH, Rocket.single(3, List.of(Showcase.star(Shapes.PEONY))), 0);
        click(board, ADD);
        ShowPlan.Event shell = board.plan().events().stream().filter(e -> e.act() instanceof ShowPlan.Shell).findFirst().orElseThrow();
        check(shell.up() == 0 && ((ShowPlan.Shell) shell.act()).caliber() == Caliber.SIXTEEN_INCH, "a shell starts on the ground: " + shell);
        type(board, 4, "35");
        check(board.plan().events().stream().anyMatch(e -> e.act() instanceof ShowPlan.Shell s && s.lean() == 35 && s.caliber() == Caliber.SIXTEEN_INCH), "and can lean");
        while (!board.plan().events().isEmpty()) {
            int size = board.plan().events().size();
            click(board, UNDO);
            check(board.plan().events().size() <= size + 1, "undo");
        }
        board.outbox().forEach(message -> check(message.encode().length < ShowMessage.MAX_FROM_EDITOR, "small enough"));
    }

    static void type(ShowBoard board, int field, String text) {
        click(board, 250, 42 + field * 13);
        for (char c : text.toCharArray()) check(board.type(c), "in a field");
        board.key(257, false, false);
        check(!board.type('1'), "done typing");
    }

    /** Five at the same moment on three lanes: every one can be reached by clicking. */
    static void stacked() {
        List<ShowPlan.Event> events = new ArrayList<>();
        for (int i = 0; i < 9; i++) events.add(new ShowPlan.Event(40, i * 10 - 40, 25, 30, new ShowPlan.Burst(Showcase.star(Shapes.PEONY))));
        ShowBoard board = board(new ShowPlan(events));
        for (int lane = 0; lane < 3; lane++) for (int i = 0; i < 8; i++) {
            click(board, 52 + 80 + 2, 151 + 18 + 2 + lane * 6);
            board.scroll(250, 42 + 2 * 13, 1, false, false);
        }
        check(board.plan().events().stream().noneMatch(e -> e.up() == 25), "all reached: " + board.plan().events().stream().map(ShowPlan.Event::up).toList());
    }

    static void playing() {
        ShowBoard board = board(ShowResources.SHOWS.get("grand_finale"));
        Canvas canvas = new Canvas();
        board.paint(canvas, 0, 0, 0);
        int still = canvas.fills;
        board.key(32, false, false);
        int most = 0;
        for (int i = 0; i < board.plan().length() + 100; i++) {
            board.tick();
            canvas.fills = 0;
            board.paint(canvas, i % ShowBoard.WIDTH, i % ShowBoard.HEIGHT, 0.5);
            most = Math.max(most, canvas.fills);
        }
        check(most > still + 200, "the preview shows something");
        check(most < still + 9000, "but not too much for a frame: " + most);
        click(board, PERFORM);
        check(board.outbox().get(0).tick() == 0, "from the start after the end");
        check(board.plan().equals(ShowResources.SHOWS.get("grand_finale")), "watching changes nothing");
    }

    /** Anything a player might do, with a server's answers in between. */
    static void monkey() {
        Random random = new Random(11);
        Canvas canvas = new Canvas();
        List<Object> hands = Arrays.asList(null, Showcase.star(Shapes.PEONY), Showcase.WORD, Showcase.FINALE, new ShowPlan.Shell(Caliber.THIRTY_TWO_INCH, Showcase.FINALE, 20), Showcase.drawing(Drawing.EXAMPLES.get(0)), new Rocket(1, List.of()));
        for (var show : ShowResources.SHOWS.values()) {
            ShowBoard board = board(show);
            for (int i = 0; i < 6000; i++) {
                int x = random.nextInt(ShowBoard.WIDTH + 40) - 20, y = random.nextInt(ShowBoard.HEIGHT + 40) - 20;
                held = hands.get(random.nextInt(hands.size()));
                switch (random.nextInt(9)) {
                    case 0, 1, 2 -> board.press(x, y, random.nextInt(8) == 0 ? 1 : 0, random.nextBoolean());
                    case 3 -> board.drag(x, y);
                    case 4 -> board.release();
                    case 5 -> board.scroll(x, y, random.nextInt(3) - 1, random.nextBoolean(), random.nextBoolean());
                    case 6 -> board.key(new int[] {32, 68, 89, 90, 256, 257, 259, 261, 262, 263, 268, 269}[random.nextInt(12)], random.nextBoolean(), random.nextBoolean());
                    case 7 -> board.type("0123456789.-x".charAt(random.nextInt(13)));
                    default -> board.tick();
                }
                if (random.nextInt(200) == 0) board.receive(new ShowMessage(ShowMessage.Kind.RESET, "test", 0, new ShowDraft(show).all()));
                if (random.nextInt(200) == 0) board.receive(new ShowMessage(ShowMessage.Kind.RESET, "test"));
                if (i % 5 == 0) board.paint(canvas, x, y, random.nextDouble());
                board.tooltip(x, y);
                board.outbox();
            }
        }
        check(canvas.keys.contains("show.skybloom.none") && canvas.keys.contains("show.skybloom.empty") && canvas.keys.contains("show.skybloom.kind.words") && canvas.keys.contains("item.skybloom.thirty_two_inch_shell"), canvas.keys);
    }

    public static void main(String[] args) {
        editing();
        stacked();
        playing();
        monkey();
    }
}
