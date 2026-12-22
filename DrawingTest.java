import dev.skybloom.*;
import java.nio.ByteBuffer;
import java.util.*;

/** Drawings: how they are stored and sent, how they are made and what the drawing screen does. */
class DrawingTest {
    private static final double[] FRONT = {1, 0, 0, 0, 1, 0, 0, 0, 1};
    private static final int LEFT = DrawingBoard.LEFT_MOUSE, RIGHT = DrawingBoard.RIGHT_MOUSE, MIDDLE = DrawingBoard.MIDDLE_MOUSE;
    private static final int Z = 90, Y = 89;

    static boolean rejected(Runnable task) {
        try {
            task.run();
            return false;
        } catch (IllegalArgumentException | java.nio.BufferUnderflowException e) {
            return true;
        }
    }

    static String random(Random random, int size, double filled) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < size * size; i++) out.append(random.nextDouble() < filled ? "0123456789abcdef".charAt(random.nextInt(16)) : '.');
        out.setCharAt(random.nextInt(size * size), '7');
        return out.toString();
    }

    static String full() {
        return "0123456789abcdef".repeat(64);
    }

    public static void main(String[] args) {
        storage();
        rows();
        messages();
        resizing();
        making();
        table();
        bursts();
        crowded();
        board();
        strokes();
        System.out.println("DrawingTest passed");
    }

    /** Two drawings of one rocket stand exactly on top of each other, whatever is empty around them. */
    private static void rows() {
        Random random = new Random(2);
        for (int i = 0; i < 300; i++) {
            Star[] stars = new Star[2];
            double[] half = new double[2];
            for (int k = 0; k < 2; k++) {
                String drawing = random(random, Drawing.SIZES.get(random.nextInt(3)), Math.pow(random.nextDouble(), 4));
                stars[k] = new Star(Shapes.DRAWING, List.of(1), List.of(), Distribution.MIXED, Set.of(), drawing);
                half[k] = Drawing.dots(drawing).stream().mapToDouble(Drawing.Dot::y).max().orElseThrow();
            }
            var events = Volley.of(Rocket.single(1, List.of(stars)), 0, 100, 0, 0, 0, 0, 0);
            assert Math.abs(events.get(0).y() - events.get(1).y() - half[0] - half[1] - 4) < 1e-9 && events.get(1).y() == 100;
        }
    }

    private static void storage() {
        for (String example : Drawing.EXAMPLES) assert Drawing.isDrawing(example) : example.length();
        for (String bad : List.of("", "x", ".".repeat(64), "1".repeat(63), "1".repeat(65), "g" + ".".repeat(63), "A" + ".".repeat(63), "1".repeat(100)))
            assert !Drawing.isDrawing(bad) : bad;
        Random random = new Random(1);
        int most = 0;
        for (int i = 0; i < 3_000; i++) {
            String drawing = i == 0 ? full() : random(random, Drawing.SIZES.get(i % 3), random.nextDouble());
            Star star = new Star(Shapes.DRAWING, Drawing.colors(drawing), List.of(3), Distribution.MIXED, Set.of(Modifier.TRAIL), drawing);
            ByteBuffer wire = ByteBuffer.allocate(star.encodedSize());
            star.encode(wire);
            byte[] data = wire.array();
            assert !wire.hasRemaining() && data.length <= Star.MAX_ENCODED_SIZE;
            most = Math.max(most, data.length);
            assert Star.decode(ByteBuffer.wrap(data)).equals(star);
            assert rejected(() -> Star.decode(ByteBuffer.wrap(data, 0, data.length - 1)));
        }
        assert most > Star.MAX_ENCODED_SIZE - 16 : most;
        // Only one form of each drawing, whatever arrives.
        for (int i = 0; i < 100_000; i++) {
            byte[] data = new byte[1 + random.nextInt(60)];
            random.nextBytes(data);
            data[0] = (byte) (random.nextBoolean() ? 8 : data[0]);
            try {
                ByteBuffer in = ByteBuffer.wrap(data);
                String drawing = Drawing.decode(in);
                ByteBuffer out = ByteBuffer.allocate(in.position());
                Drawing.encode(drawing, out);
                assert !out.hasRemaining() && Arrays.equals(out.array(), Arrays.copyOf(data, in.position()));
            } catch (IllegalArgumentException | java.nio.BufferUnderflowException expected) {
            }
        }
        assert rejected(() -> new Star(Shapes.DRAWING, List.of(1), List.of(), Distribution.MIXED, Set.of(), "HEJ"));
        assert rejected(() -> new Star(Shapes.LETTERS, List.of(1), List.of(), Distribution.MIXED, Set.of(), Drawing.EXAMPLES.get(0)));
        assert rejected(() -> new Star(0, List.of(1), List.of(), Distribution.MIXED, Set.of(), Drawing.EXAMPLES.get(0)));
        assert Drawing.isDrawing(Star.lenient(Shapes.DRAWING, List.of(1), List.of(), Distribution.MIXED, Set.of(), "HEJ").text());
        assert Drawing.colors("1".repeat(30) + "2".repeat(20) + "3".repeat(8) + "4".repeat(4) + "5.").equals(List.of(1, 2, 3, 4));
    }

    private static void messages() {
        for (boolean offHand : new boolean[] {false, true}) {
            for (String drawing : List.of("", full(), Drawing.EXAMPLES.get(0))) {
                DrawingEdit edit = new DrawingEdit(offHand, drawing);
                assert edit.encode().length <= DrawingEdit.MAX_ENCODED_SIZE && DrawingEdit.decode(edit.encode()).equals(edit);
            }
        }
        byte[] blank = new byte[10];
        blank[1] = 8;
        for (byte[] bad : List.of(new byte[0], new byte[] {2}, new byte[] {0, 8}, new byte[] {0, 9}, blank, new byte[5000]))
            assert rejected(() -> DrawingEdit.decode(bad)) : bad.length;
        byte[] good = new DrawingEdit(false, full()).encode();
        assert rejected(() -> DrawingEdit.decode(Arrays.copyOf(good, good.length + 1)));
    }

    private static void resizing() {
        Random random = new Random(2);
        for (int from : Drawing.SIZES) for (int to : Drawing.SIZES) for (int i = 0; i < 50; i++) {
            String drawing = random(random, from, 0.4), other = Drawing.resize(drawing, to);
            assert Drawing.size(other) == to && Drawing.isDrawing(other);
            if (to >= from) assert Drawing.resize(other, from).equals(drawing) : from + " to " + to;
        }
        // A thin line survives.
        assert Drawing.isDrawing(Drawing.resize("." + "3" + ".".repeat(1022), 8));
    }

    private static List<Crafting.Slot> grid(Crafting.Slot... slots) {
        return List.of(slots);
    }

    private static void making() {
        String heart = Drawing.EXAMPLES.get(0);
        Crafting.Slot pattern = Crafting.Slot.drawing(heart), powder = Crafting.Slot.of(Crafting.GUNPOWDER);
        Star star = Crafting.star(grid(pattern, powder)).orElseThrow();
        assert star.shape() == Shapes.DRAWING && star.text().equals(heart) && star.colors().equals(Drawing.colors(heart));
        assert Crafting.keptSlot(grid(powder, pattern)) == 1;
        String glitter = Crafting.MODIFIER_ITEMS.keySet().iterator().next();
        assert Crafting.star(grid(pattern, powder, Crafting.Slot.of(glitter))).orElseThrow().modifiers().size() == 1;
        Star faded = Crafting.fade(grid(Crafting.Slot.star(star), Crafting.Slot.of("minecraft:red_dye"))).orElseThrow();
        assert faded.text().equals(heart) && faded.fades().equals(List.of(14));
        assert Crafting.rocket(grid(Crafting.Slot.of(Crafting.PAPER), powder, Crafting.Slot.star(faded))).orElseThrow()
            .stages().getFirst().getFirst().equals(faded);
        assert Crafting.star(grid(pattern, powder, Crafting.Slot.of("minecraft:red_dye"))).isEmpty() : "a dye would be wasted";
        assert Crafting.star(grid(pattern)).isEmpty() && Crafting.star(grid(Crafting.Slot.drawing(""), powder)).isEmpty();
        assert Crafting.star(grid(Crafting.Slot.of(Patterns.DRAWING.itemId()), powder)).isEmpty();
        assert Crafting.star(grid(Crafting.Slot.drawing("nonsense"), powder)).isEmpty();
        assert Patterns.byId(Shapes.DRAWING) == Patterns.DRAWING && !Patterns.ALL.contains(Patterns.DRAWING);
    }

    private static void table() {
        String heart = Drawing.EXAMPLES.get(0);
        List<Table.Item> table = new ArrayList<>(Collections.nCopies(Table.INPUTS, Table.Item.EMPTY));
        Table.Settings settings = new Table.Settings(Table.Tab.STARS, Distribution.MIXED, 1);
        table.set(Table.PATTERN, new Table.Item(Patterns.DRAWING.itemId(), 1, null, null, ""));
        assert Table.outcome(table, settings).problem() == Table.Problem.NO_DRAWING;
        table.set(Table.PATTERN, new Table.Item(Patterns.DRAWING.itemId(), 1, null, null, heart));
        assert Table.outcome(table, settings).problem() == Table.Problem.NO_GUNPOWDER;
        table.set(Table.GUNPOWDER, Table.Item.of(Crafting.GUNPOWDER, 5));
        table.set(Table.COLORS, Table.Item.of("minecraft:red_dye", 5));
        table.set(Table.FADES, Table.Item.of("minecraft:blue_dye", 5));
        Table.Outcome made = Table.outcome(table, settings);
        Star star = (Star) made.design();
        assert made.ready() && star.text().equals(heart) && star.fades().size() == 1;
        assert made.cost().get(Table.COLORS) == 0 && made.cost().get(Table.FADES) == 1 && made.cost().get(Table.PATTERN) == 0;
        // A blueprint asks for the pattern with the same drawing, and for the dyes of the fades only.
        List<Table.Item> plan = new ArrayList<>(Collections.nCopies(Table.INPUTS, Table.Item.EMPTY));
        plan.set(Table.BLUEPRINT, new Table.Item(Table.BLUEPRINT_ITEM, 1, star, null));
        List<Table.Item> has = new ArrayList<>(Collections.nCopies(Table.PLAYER_SLOTS, Table.Item.EMPTY));
        has.set(0, new Table.Item(Patterns.DRAWING.itemId(), 1, null, null, Drawing.EXAMPLES.get(1)));
        has.set(1, Table.Item.of(Crafting.GUNPOWDER, 9));
        has.set(2, Table.Item.of("minecraft:blue_dye", 9));
        assert !new TableView.State(plan, has, Table.Settings.DEFAULT).canFill();
        has.set(3, table.get(Table.PATTERN));
        assert Table.needs(plan, has).size() == 3 && new TableView.State(plan, has, Table.Settings.DEFAULT).canFill();
    }

    private static void crowded() {
        // Less room makes a picture coarser, never broken or smaller.
        for (String drawing : List.of(full(), Drawing.resize(Drawing.EXAMPLES.get(2), 32), Drawing.EXAMPLES.get(1))) {
            double wide = Drawing.dots(drawing).stream().mapToDouble(Drawing.Dot::x).max().orElseThrow();
            for (int most : new int[] {2000, 700, 300, 100, 1}) {
                List<Drawing.Dot> dots = Drawing.dots(drawing, most);
                assert dots.size() <= Math.max(most, 64) : dots.size();
                assert Math.abs(dots.stream().mapToDouble(Drawing.Dot::x).max().orElseThrow() - wide) < 2.5;
            }
        }
        // However many burst at once, each of them is whole.
        int[] count = new int[1];
        Sky sky = new Sky(1);
        Sky.Stage stage = new Sky.Stage() {
            @Override public void spark(double x, double y, double z, Sparks.Spark s, float size) { count[0]++; }
            @Override public void flash(double x, double y, double z, int color) {}
            @Override public void sound(BurstSound sound, double x, double y, double z) {}
        };
        Star star = Showcase.drawing(full());
        for (int i = 0; i < 40; i++) {
            count[0] = 0;
            sky.burst(Shapes.DRAWING, star, Caliber.ROCKET, 0, 100, 0, 10, new Sky.Eye(0, 100, 40, 180), stage);
            assert count[0] == 1024 || count[0] == 256 || count[0] == 64 : i + ": " + count[0];
        }
        // A line one spark high still takes a row of its own.
        Star line = Showcase.drawing("3".repeat(32) + ".".repeat(992));
        assert Volley.of(Rocket.single(1, List.of(line, line, line)), 0, 80, 0, 0, 0, 0, 0).stream().mapToDouble(LaunchEvent::y).distinct().count() == 3;
    }

    private static void bursts() {
        Random random = new Random(3);
        List<String> drawings = new ArrayList<>(Drawing.EXAMPLES);
        drawings.add(full());
        for (int size : Drawing.SIZES) drawings.add(random(random, size, 0.5));
        for (String drawing : drawings) {
            Star star = Showcase.drawing(drawing);
            List<Sparks.Spark> sparks = Sparks.of(star.shape(), star, FRONT, 5);
            assert !sparks.isEmpty() && sparks.size() <= 1024 : sparks.size();
            Set<Integer> wanted = new HashSet<>(), seen = new HashSet<>();
            for (char c : drawing.toCharArray()) if (c != '.') wanted.add(Dyes.glow(Character.digit(c, 16)));
            for (Sparks.Spark s : sparks) {
                seen.add(s.color());
                assert s.gravity() == sparks.getFirst().gravity() : "a picture falls as one";
            }
            assert seen.equals(wanted) : "every color of the drawing and no other";
        }
        // Up is up and left is left.
        String corner = "1" + ".".repeat(62) + "2";
        List<Drawing.Dot> dots = Drawing.dots(corner);
        assert dots.getFirst().dye() == 1 && dots.getFirst().x() < 0 && dots.getFirst().y() > 0;
        assert dots.getLast().dye() == 2 && dots.getLast().x() > 0 && dots.getLast().y() < 0;
        // Two drawings in one rocket do not cover each other.
        Star heart = Showcase.drawing(Drawing.EXAMPLES.get(0));
        List<LaunchEvent> two = Volley.of(Rocket.single(1, List.of(heart, heart)), 0, 80, 0, 0.1, 1.5, 0, 100);
        double high = Drawing.dots(heart.text()).stream().mapToDouble(Drawing.Dot::y).max().orElseThrow();
        assert two.getLast().y() == 80 && two.getFirst().y() - 80 > 2 * high : two;
    }

    /** The middle of a pixel on the screen. */
    private static int at(int start, int size, int pixel) {
        return start + (2 * pixel + 1) * 128 / size / 2;
    }

    private static void click(DrawingBoard board, int size, int x, int y, int mouse) {
        assert !board.press(at(8, size, x), at(20, size, y), mouse);
        board.release();
    }

    private static void button(DrawingBoard board, int x, int y) {
        assert board.press(x, y, LEFT) : "no button at " + x + " " + y;
        board.release();
    }

    private static long filled(DrawingBoard board) {
        return board.drawing().chars().filter(c -> c != '.').count();
    }

    private static void board() {
        DrawingBoard board = new DrawingBoard("");
        assert board.drawing().isEmpty() && !board.done();
        click(board, 16, 3, 2, LEFT);
        assert board.drawing().charAt(2 * 16 + 3) == 'e' && filled(board) == 1;
        click(board, 16, 3, 2, RIGHT);
        assert board.drawing().isEmpty();
        assert board.key(Z, true, false) && filled(board) == 1;
        assert board.key(Y, true, false) && board.drawing().isEmpty();
        assert board.key(Z, true, false) && board.key(Z, true, false) && board.drawing().isEmpty();
        assert board.key(Z, true, true) && filled(board) == 1;
        assert !board.key(Z, false, false);
        // The palette, then the bucket.
        button(board, 146 + 3 * 12, 22);
        button(board, 144 + 32 + 5, 55);
        click(board, 16, 0, 0, LEFT);
        assert filled(board) == 256 && board.drawing().chars().filter(c -> c == '3').count() == 255;
        click(board, 16, 3, 2, MIDDLE);
        click(board, 16, 0, 0, LEFT);
        assert board.drawing().equals("e".repeat(256)) : "picked the color";
        // Other sizes, and back.
        for (int[] size : new int[][] {{12, 8}, {54, 32}, {33, 16}}) {
            button(board, size[0], 158);
            assert Drawing.size(board.drawing()) == size[1];
        }
        button(board, 150, 158);
        assert board.drawing().isEmpty();
        assert !board.press(150, 158, LEFT) : "nothing to clear";
        for (String example : Drawing.EXAMPLES) {
            button(board, 80, 158);
            assert board.drawing().equals(example);
        }
        button(board, 200, 158);
        assert board.done() && board.drawing().equals(Drawing.EXAMPLES.getLast());
        assert new DrawingBoard("broken").drawing().isEmpty();
    }

    private static void strokes() {
        DrawingBoard board = new DrawingBoard("");
        board.press(at(8, 16, 0), at(20, 16, 0), LEFT);
        board.drag(at(8, 16, 15), at(20, 16, 15));
        board.drag(5000, -5000);
        assert !board.key(Y, true, false) || filled(board) >= 16;
        board.release();
        for (int i = 0; i < 16; i++) assert board.drawing().charAt(i * 17) != '.' : "a gap at " + i;
        board.key(Z, true, false);
        assert board.drawing().isEmpty() : "one stroke is one step";
        board.drag(50, 50);
        assert board.drawing().isEmpty() : "no button is down";
        // Mirrored.
        button(board, 144 + 48 + 5, 55);
        click(board, 16, 2, 5, LEFT);
        assert board.drawing().charAt(5 * 16 + 2) == 'e' && board.drawing().charAt(5 * 16 + 13) == 'e' && filled(board) == 2;
        // Anything a player can do leaves something that can be saved.
        Random random = new Random(4);
        for (int i = 0; i < 20_000; i++) {
            int x = random.nextInt(280) - 16, y = random.nextInt(200) - 13;
            switch (random.nextInt(5)) {
                case 0, 1 -> board.press(x, y, random.nextInt(4));
                case 2 -> board.drag(x, y);
                case 3 -> board.release();
                default -> board.key(random.nextBoolean() ? Z : Y, true, random.nextBoolean());
            }
            String drawing = board.drawing();
            assert drawing.isEmpty() || Drawing.isDrawing(drawing);
            if (i % 100 == 0) board.tick();
        }
    }
}
