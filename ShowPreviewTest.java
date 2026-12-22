import dev.skybloom.*;

import java.util.*;

/** The show editor's window with more bursts than it can draw: fewer sparks, but none that blinks. */
class ShowPreviewTest {
    /** The sparks drawn in one frame. */
    private static Set<Long> frame(ShowBoard board, double partial) {
        Set<Long> dots = new HashSet<>();
        board.paint(new TableView.Canvas() {
            public void fill(int x, int y, int w, int h, int color) {
                // Faint ones are about to go out.
                if (w == 1 && h == 1 && color >>> 24 > 150) dots.add((long) x << 32 | y);
            }
            public void text(TableView.Line line, int x, int y) {}
            public void wrapped(TableView.Line line, int x, int y, int width) {}
            public int width(TableView.Line line) { return 30; }
            public void ghost(String id, int x, int y) {}
            public void batch(Runnable fills) { fills.run(); }
        }, 0, 0, partial);
        return dots;
    }

    public static void main(String[] args) {
        for (int bursts : new int[] {1, 4, 12}) {
            List<ShowPlan.Event> events = new ArrayList<>();
            Star star = new Star(Shapes.PEONY, List.of(14), List.of(), Distribution.MIXED, Set.of(Modifier.TRAIL));
            for (int i = 0; i < bursts; i++) events.add(new ShowPlan.Event(0, 12 * i - 6 * bursts, 25 + i % 3 * 8, 30, new ShowPlan.Burst(star)));
            events.add(new ShowPlan.Event(100, 0, 25, 30, new ShowPlan.Burst(star)));
            ShowBoard board = new ShowBoard(new ShowMessage(ShowMessage.Kind.OPEN, "test", 0, new ShowDraft(new ShowPlan(events)).all()), () -> null);
            board.key(32, false, false);
            for (int t = 0; t < 4; t++) board.tick();
            int gone = 0, all = 0;
            for (int t = 0; t < 22; t++) {
                // The last frame of a tick and the first one of the next show the same moment.
                Set<Long> before = frame(board, 1);
                board.tick();
                Set<Long> after = frame(board, 0);
                all += before.size();
                before.removeAll(after);
                gone += before.size();
            }
            assert all > 22 * 60 && gone < 0.03 * all : bursts + " bursts: " + gone + " of " + all + " squares blink";
        }
        System.out.println("ShowPreviewTest passed");
    }
}
