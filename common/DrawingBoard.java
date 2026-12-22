package dev.skybloom;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * The screen where a player draws on a drawing pattern: what is on it, where everything is and what
 * the mouse and keys do. Drawn through {@link TableView.Canvas}, so both loaders show the same.
 */
public final class DrawingBoard {
    public static final int WIDTH = 248, HEIGHT = 174;
    public static final int LEFT_MOUSE = 0, RIGHT_MOUSE = 1, MIDDLE_MOUSE = 2;
    private static final int GRID_X = 8, GRID_Y = 20, GRID = 128;
    private static final int SIDE_X = 144, WINDOW_Y = 72, WINDOW_WIDTH = 96, WINDOW_HEIGHT = 76;
    private static final int MAX_UNDO = 100;
    /** The game's key codes for the letters, which are also the letters themselves. */
    private static final int KEY_Y = 89, KEY_Z = 90;

    private static final int PANEL = 0xffc6c6c6, LIGHT = 0xffffffff, SHADE = 0xff555555, EDGE = 0xff000000;
    private static final int DARK = 0xff373737, COPPER = 0xffb36c43, ON = 0xffe6d3c3, OFF = 0xffb4b4b4, UNUSABLE = 0xff9a9a9a;
    private static final int NIGHT = 0xff0b0d1a, NIGHT_LIGHTER = 0xff151a2e, TEXT = 0xff404040, FAINT = 0xff6a6a6a;

    enum Button {
        PENCIL(SIDE_X, 50, 16, 16), ERASER(SIDE_X + 16, 50, 16, 16), FILL(SIDE_X + 32, 50, 16, 16), MIRROR(SIDE_X + 48, 50, 16, 16),
        UNDO(SIDE_X + 64, 50, 16, 16), REDO(SIDE_X + 80, 50, 16, 16),
        SIZE_8(8, 153, 20, 14), SIZE_16(29, 153, 20, 14), SIZE_32(50, 153, 20, 14),
        EXAMPLE(76, 153, 60, 14), CLEAR(SIDE_X, 153, 46, 14), DONE(SIDE_X + 50, 153, 46, 14);

        final int x, y, width, height;

        Button(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }

        boolean has(int px, int py) {
            return px >= x && py >= y && px < x + width && py < y + height;
        }

        /** The grid this button chooses, or 0. */
        int size() {
            return this == SIZE_8 ? 8 : this == SIZE_16 ? 16 : this == SIZE_32 ? 32 : 0;
        }

        String key() {
            return "drawing.skybloom." + (size() > 0 ? "size" : name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    private static final String[][] ICONS = {
        {".......##.", "......####", ".....##.##", "....##.##.", "...##.##..", "..##.##...", ".##.##....", ".####.....", ".###......", ".........."},
        {"..........", ".....###..", "....#...#.", "...#.....#", "..##....#.", ".#..#..#..", "#....##...", ".#...#....", "..###.....", "##########"},
        {"...#......", "...##.....", "..#..#....", ".#....#...", "#......#..", "##########", ".#######.#", "..#####..#", "...###...#", "....#....#"},
        {"....#.....", ".#..#..#..", ".##.#.##..", ".##...##..", ".##.#.##..", ".##.#.##..", ".##...##..", ".##.#.##..", ".#..#..#..", "....#....."},
        {"..........", "...#......", "..##......", ".######...", "..##...#..", "...#....#.", "........#.", "........#.", ".......#..", "...####..."},
        {"..........", "......#...", "......##..", "...######.", "..#...##..", ".#....#...", ".#........", ".#........", "..#.......", "...####..."}};

    private final TablePreview preview = new TablePreview();
    private final Deque<String> before = new ArrayDeque<>(), after = new ArrayDeque<>();
    private String drawing;
    private int dye = 14;
    private boolean erase, fill, mirror, done;
    /** The dye of the stroke being drawn, -1 while erasing; {@link #NO_STROKE} between strokes. */
    private int stroke = NO_STROKE;
    private static final int NO_STROKE = -2;
    private int lastX, lastY;
    private int example;

    /** @param drawing what is on the pattern; anything else than a drawing starts an empty one */
    public DrawingBoard(String drawing) {
        this.drawing = Drawing.isDrawing(drawing) ? drawing : Drawing.blank(16);
        show();
    }

    /** What to save: a drawing, or an empty text if nothing is drawn. */
    public String drawing() {
        return Drawing.isDrawing(drawing) ? drawing : "";
    }

    /** Whether there is something to save: a finished stroke that is not in {@code saved}. */
    public boolean changed(String saved) {
        return stroke == NO_STROKE && !drawing().equals(saved);
    }

    /** Whether the player pressed Done. */
    public boolean done() {
        return done;
    }

    public void tick() {
        preview.tick();
    }

    private void show() {
        preview.show(Drawing.isDrawing(drawing) ? Showcase.drawing(drawing) : null);
    }

    /** Remembers how it looks now, for undo. */
    private void remember() {
        before.push(drawing);
        if (before.size() > MAX_UNDO) before.removeLast();
        after.clear();
    }

    private void replace(String next) {
        if (next.equals(drawing)) return;
        remember();
        drawing = next;
        show();
    }

    private void step(Deque<String> from, Deque<String> to) {
        if (from.isEmpty() || stroke != NO_STROKE) return;
        to.push(drawing);
        drawing = from.pop();
        show();
    }

    /**
     * @param code what the key says on the player's keyboard, not where it is
     * @return whether the key did something
     */
    public boolean key(int code, boolean control, boolean shift) {
        if (!control || code != KEY_Z && code != KEY_Y) return false;
        if (code == KEY_Z && !shift) step(before, after);
        else step(after, before);
        return true;
    }

    /** @return whether a button was pressed, which should make a sound */
    public boolean press(int x, int y, int mouse) {
        if (stroke != NO_STROKE) return false;
        int size = Drawing.size(drawing);
        if (inGrid(x, y)) {
            int px = (x - GRID_X) * size / GRID, py = (y - GRID_Y) * size / GRID;
            if (mouse == MIDDLE_MOUSE) {
                pick(Drawing.dye(drawing, py * size + px));
            } else if (mouse == LEFT_MOUSE || mouse == RIGHT_MOUSE) {
                int color = erase || mouse == RIGHT_MOUSE ? -1 : dye;
                if (fill) {
                    char[] pixels = drawing.toCharArray();
                    flood(pixels, size, px, py, Drawing.pixel(color));
                    if (mirror) flood(pixels, size, size - 1 - px, py, Drawing.pixel(color));
                    replace(new String(pixels));
                } else {
                    remember();
                    stroke = color;
                    lastX = px;
                    lastY = py;
                    line(px, py);
                }
            }
            return false;
        }
        if (mouse != LEFT_MOUSE) return false;
        int color = dyeAt(x, y);
        if (color >= 0) {
            pick(color);
            return true;
        }
        for (Button button : Button.values()) {
            if (button.has(x, y) && usable(button)) {
                press(button);
                return true;
            }
        }
        return false;
    }

    private void pick(int color) {
        erase = color < 0;
        if (color >= 0) dye = color;
    }

    private void press(Button button) {
        switch (button) {
            case PENCIL -> fill = erase = false;
            case ERASER -> erase = !erase;
            case FILL -> fill = !fill;
            case MIRROR -> mirror = !mirror;
            case UNDO -> step(before, after);
            case REDO -> step(after, before);
            case EXAMPLE -> replace(Drawing.EXAMPLES.get(example++ % Drawing.EXAMPLES.size()));
            case CLEAR -> replace(Drawing.blank(Drawing.size(drawing)));
            case DONE -> done = true;
            default -> replace(Drawing.resize(drawing, button.size()));
        }
    }

    private boolean usable(Button button) {
        return button == Button.UNDO ? !before.isEmpty() : button == Button.REDO ? !after.isEmpty()
            : button != Button.CLEAR || Drawing.isDrawing(drawing);
    }

    /** The mouse moved with a button down. */
    public void drag(int x, int y) {
        if (stroke == NO_STROKE) return;
        int size = Drawing.size(drawing);
        // Outside the grid too, so that a quick stroke over the edge reaches it.
        line(Math.floorDiv((x - GRID_X) * size, GRID), Math.floorDiv((y - GRID_Y) * size, GRID));
    }

    public void release() {
        if (stroke == NO_STROKE) return;
        stroke = NO_STROKE;
        if (drawing.equals(before.peek())) before.pop();
        show();
    }

    /** From where the stroke was, so that a quick one has no gaps. */
    private void line(int x, int y) {
        int size = Drawing.size(drawing), steps = Math.max(1, Math.max(Math.abs(x - lastX), Math.abs(y - lastY)));
        char[] pixels = drawing.toCharArray();
        for (int i = 0; i <= steps; i++) {
            int px = (int) Math.round(lastX + (x - lastX) * (double) i / steps), py = (int) Math.round(lastY + (y - lastY) * (double) i / steps);
            if (px < 0 || py < 0 || px >= size || py >= size) continue;
            pixels[py * size + px] = Drawing.pixel(stroke);
            if (mirror) pixels[py * size + size - 1 - px] = Drawing.pixel(stroke);
        }
        drawing = new String(pixels);
        lastX = x;
        lastY = y;
    }

    private static void flood(char[] pixels, int size, int x, int y, char color) {
        char old = pixels[y * size + x];
        if (old == color) return;
        Deque<Integer> open = new ArrayDeque<>(List.of(y * size + x));
        while (!open.isEmpty()) {
            int at = open.pop();
            if (pixels[at] != old) continue;
            pixels[at] = color;
            if (at % size > 0) open.push(at - 1);
            if (at % size < size - 1) open.push(at + 1);
            if (at >= size) open.push(at - size);
            if (at < size * (size - 1)) open.push(at + size);
        }
    }

    private static boolean inGrid(int x, int y) {
        return x >= GRID_X && y >= GRID_Y && x < GRID_X + GRID && y < GRID_Y + GRID;
    }

    /** The color in the palette there, or -1. */
    private static int dyeAt(int x, int y) {
        if (x < SIDE_X || y < GRID_Y || x >= SIDE_X + 96 || y >= GRID_Y + 24) return -1;
        return (y - GRID_Y) / 12 * 8 + (x - SIDE_X) / 12;
    }

    public void paint(TableView.Canvas c, int mouseX, int mouseY, double partial) {
        c.fill(1, 0, WIDTH - 2, HEIGHT, EDGE);
        c.fill(0, 1, WIDTH, HEIGHT - 2, EDGE);
        c.fill(1, 1, WIDTH - 2, HEIGHT - 2, SHADE);
        c.fill(1, 1, WIDTH - 4, HEIGHT - 4, LIGHT);
        c.fill(3, 3, WIDTH - 6, HEIGHT - 6, PANEL);
        c.text(TableView.Line.of("drawing.skybloom.title", TEXT), 8, 7);
        c.batch(() -> grid(c, mouseX, mouseY));
        c.batch(() -> controls(c, mouseX, mouseY));
        for (Button button : Button.values()) label(c, button);
        c.fill(SIDE_X - 1, WINDOW_Y - 1, WINDOW_WIDTH + 2, WINDOW_HEIGHT + 2, DARK);
        c.fill(SIDE_X, WINDOW_Y, WINDOW_WIDTH, WINDOW_HEIGHT, NIGHT);
        c.batch(() -> preview.paint(c, SIDE_X, WINDOW_Y, WINDOW_WIDTH, WINDOW_HEIGHT, partial));
    }

    private void controls(TableView.Canvas c, int mouseX, int mouseY) {
        for (int i = 0; i < Dyes.COUNT; i++) {
            int x = SIDE_X + i % 8 * 12, y = GRID_Y + i / 8 * 12;
            boolean chosen = i == dye && !erase;
            c.fill(x, y, 12, 12, chosen ? LIGHT : dyeAt(mouseX, mouseY) == i ? COPPER : DARK);
            c.fill(x + 1, y + 1, 10, 10, chosen ? EDGE : DARK);
            c.fill(x + (chosen ? 2 : 1), y + (chosen ? 2 : 1), chosen ? 8 : 10, chosen ? 8 : 10, 0xff000000 | Dyes.glow(i));
        }
        for (Button button : Button.values()) paint(c, button, button.has(mouseX, mouseY));
    }

    private void grid(TableView.Canvas c, int mouseX, int mouseY) {
        int size = Drawing.size(drawing), pixel = GRID / size;
        c.fill(GRID_X - 1, GRID_Y - 1, GRID + 2, GRID + 2, DARK);
        c.fill(GRID_X, GRID_Y, GRID, GRID, NIGHT);
        for (int i = 0; i < drawing.length(); i++) {
            int x = i % size, y = i / size, color = Drawing.dye(drawing, i);
            if (color >= 0) c.fill(GRID_X + x * pixel, GRID_Y + y * pixel, pixel, pixel, 0xff000000 | Dyes.glow(color));
            else if ((x + y) % 2 == 0) c.fill(GRID_X + x * pixel, GRID_Y + y * pixel, pixel, pixel, NIGHT_LIGHTER);
        }
        if (mirror) for (int y = 0; y < GRID; y += 4) c.fill(GRID_X + GRID / 2, GRID_Y + y, 1, 2, COPPER);
        if (inGrid(mouseX, mouseY)) {
            int x = GRID_X + (mouseX - GRID_X) / pixel * pixel, y = GRID_Y + (mouseY - GRID_Y) / pixel * pixel;
            outline(c, x, y, pixel);
            if (mirror) outline(c, 2 * GRID_X + GRID - pixel - x, y, pixel);
        }
    }

    private static void outline(TableView.Canvas c, int x, int y, int size) {
        c.fill(x, y, size, 1, LIGHT);
        c.fill(x, y + size - 1, size, 1, LIGHT);
        c.fill(x, y, 1, size, LIGHT);
        c.fill(x + size - 1, y, 1, size, LIGHT);
    }

    private void paint(TableView.Canvas c, Button b, boolean hover) {
        boolean usable = usable(b), on = switch (b) {
            case PENCIL -> !fill && !erase;
            case ERASER -> erase;
            case FILL -> fill;
            case MIRROR -> mirror;
            default -> b.size() == Drawing.size(drawing);
        };
        c.fill(b.x, b.y, b.width, b.height, on ? COPPER : hover && usable ? LIGHT : SHADE);
        c.fill(b.x + 1, b.y + 1, b.width - 2, b.height - 2, on ? ON : usable ? OFF : UNUSABLE);
        if (b.ordinal() < ICONS.length) {
            String[] icon = ICONS[b.ordinal()];
            for (int y = 0; y < icon.length; y++) {
                for (int x = 0; x < icon[y].length(); x++) if (icon[y].charAt(x) == '#') c.fill(b.x + 3 + x, b.y + 3 + y, 1, 1, usable ? TEXT : FAINT);
            }
        }
    }

    private void label(TableView.Canvas c, Button b) {
        if (b.ordinal() < ICONS.length) return;
        int color = usable(b) ? TEXT : FAINT;
        TableView.Line label = b.size() > 0 ? TableView.Line.of("table.skybloom.number", color, b.size()) : TableView.Line.of(b.key(), color);
        c.text(label, b.x + (b.width - c.width(label) + 1) / 2, b.y + 3);
    }

    /** What to say about the place under the mouse, or an empty list. */
    public List<TableView.Line> tooltip(int mouseX, int mouseY) {
        List<TableView.Line> lines = new ArrayList<>();
        if (stroke != NO_STROKE) return lines;
        if (dyeAt(mouseX, mouseY) >= 0) {
            lines.add(TableView.Line.of("item.minecraft.firework_star." + Dyes.name(dyeAt(mouseX, mouseY)), LIGHT));
        }
        for (Button b : Button.values()) {
            if (!b.has(mouseX, mouseY)) continue;
            lines.add(b.size() > 0 ? TableView.Line.of(b.key() + ".hint", LIGHT, b.size(), b.size()) : TableView.Line.of(b.key() + ".hint", LIGHT));
        }
        return lines;
    }
}
