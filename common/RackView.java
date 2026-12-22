package dev.skybloom;

import dev.skybloom.TableView.Canvas;
import dev.skybloom.TableView.Line;

import java.util.List;

/**
 * Where everything in the Launch Rack's screen is, and how it is drawn, through {@link TableView.Canvas}
 * so both loaders show the same. The title and the word "Inventory" are vanilla's own.
 */
public final class RackView {
    /** @param waterproof whether the rack has been treated with honeycomb */
    public record State(Rack.Settings settings, boolean waterproof) {
        private static final int WATERPROOF = 1 << 7;

        /** As one number, for the menu's synced data. */
        public int pack() {
            return settings.pack() | (waterproof ? WATERPROOF : 0);
        }

        public static State unpack(int data) {
            return new State(Rack.Settings.unpack(data), (data & WATERPROOF) != 0);
        }
    }

    public static final int WIDTH = 176, HEIGHT = 192;
    /** Where vanilla's two labels go. */
    public static final int LABEL_X = 8, TITLE_Y = 6, INVENTORY_LABEL_Y = HEIGHT - 94;
    /** First of the player's 27 + 9 slots; the tubes come before. */
    public static final int PLAYER = Rack.TUBES, PLAYER_SLOTS = 36;

    private static final int GRID_X = 9, GRID_Y = 22, SIDE_X = 74;
    private static final int MODE_Y = 34, FUSE_Y = 54, ANGLE_Y = 70, SMALL_X = 116;
    private static final int PANEL = 0xffc6c6c6, LIGHT = 0xffffffff, SHADE = 0xff555555, EDGE = 0xff000000;
    private static final int COPPER = 0xffb36c43, ON = 0xffe6d3c3, OFF = 0xffb4b4b4;
    private static final int TEXT = 0xff404040, FAINT = 0xff6a6a6a, WHITE = 0xffffffff, GRAY = 0xffaaaaaa;
    /** A tube in a mode's picture, from the first to fire to the last. */
    private static final int[] ORDER = {0xffa02020, 0xffc4572a, 0xffd98f3c, 0xffe3bd6a, 0xff8f8f8f};

    private record Box(int button, int x, int y, int width, int height) {
        boolean has(int px, int py) {
            return px >= x && py >= y && px < x + width && py < y + height;
        }
    }

    private static final List<Box> BOXES = boxes();

    private RackView() {}

    private static List<Box> boxes() {
        List<Box> boxes = new java.util.ArrayList<>();
        for (Rack.Mode m : Rack.Mode.values()) boxes.add(new Box(Rack.BUTTON_MODE + m.ordinal(), SIDE_X + m.ordinal() * 16, MODE_Y, 15, 15));
        for (Rack.Fuse f : Rack.Fuse.values()) boxes.add(new Box(Rack.BUTTON_FUSE + f.ordinal(), SMALL_X + f.ordinal() * 18, FUSE_Y, 17, 13));
        for (Rack.Angle a : Rack.Angle.values()) boxes.add(new Box(Rack.BUTTON_ANGLE + a.ordinal(), SMALL_X + a.ordinal() * 18, ANGLE_Y, 17, 13));
        return List.copyOf(boxes);
    }

    public static int slotX(int slot) {
        return slot < PLAYER ? GRID_X + slot % 3 * 18 : 8 + (slot - PLAYER) % 9 * 18;
    }

    public static int slotY(int slot) {
        if (slot < PLAYER) return GRID_Y + slot / 3 * 18;
        return slot >= PLAYER + 27 ? HEIGHT - 24 : HEIGHT - 82 + (slot - PLAYER) / 9 * 18;
    }

    /** The button at this place inside the screen, or -1. */
    public static int buttonAt(int x, int y) {
        for (Box box : BOXES) if (box.has(x, y)) return box.button();
        return -1;
    }

    /** Draws everything behind the items. {@code mouseX} and {@code mouseY} are inside the screen. */
    public static void paint(Canvas c, State state, int mouseX, int mouseY) {
        c.fill(1, 0, WIDTH - 2, HEIGHT, EDGE);
        c.fill(0, 1, WIDTH, HEIGHT - 2, EDGE);
        c.fill(1, 1, WIDTH - 2, HEIGHT - 2, SHADE);
        c.fill(1, 1, WIDTH - 4, HEIGHT - 4, LIGHT);
        c.fill(3, 3, WIDTH - 6, HEIGHT - 6, PANEL);
        for (int slot = 0; slot < PLAYER + PLAYER_SLOTS; slot++) {
            TableView.slot(c, slotX(slot), slotY(slot));
            // The signal that fires the tube; a rocket covers it.
            if (slot < Rack.TUBES) number(c, slot);
        }
        Rack.Settings settings = state.settings();
        c.text(Line.of(Rack.key(settings.mode()), TEXT), SIDE_X, GRID_Y);
        c.text(Line.of("rack.skybloom.fuse", TEXT), SIDE_X, FUSE_Y + 3);
        c.text(Line.of("rack.skybloom.angle", TEXT), SIDE_X, ANGLE_Y + 3);
        for (Box box : BOXES) button(c, settings, box, box.has(mouseX, mouseY));
        c.text(Line.of(state.waterproof() ? "rack.skybloom.waterproof" : "rack.skybloom.not_waterproof", FAINT), LABEL_X, 86);
    }

    private static void number(Canvas c, int tube) {
        Line line = Line.of("table.skybloom.number", FAINT, tube + 1);
        c.text(line, slotX(tube) + (17 - c.width(line)) / 2, slotY(tube) + 4);
    }

    private static void button(Canvas c, Rack.Settings settings, Box box, boolean hover) {
        // A button that changes nothing is the chosen one.
        boolean on = settings.equals(settings.press(box.button()));
        c.fill(box.x(), box.y(), box.width(), box.height(), on ? COPPER : hover ? LIGHT : SHADE);
        c.fill(box.x() + 1, box.y() + 1, box.width() - 2, box.height() - 2, on ? ON : OFF);
        int x = box.x() + 1, y = box.y() + 1, b = box.button();
        if (b >= Rack.BUTTON_ANGLE) {
            double[] lean = Rack.direction(Rack.Angle.values()[b - Rack.BUTTON_ANGLE], 1, 0);
            for (int i = 0; i < 9; i++) c.fill(x + 5 + (int) Math.round(lean[0] * i), y + 9 - (int) Math.round(lean[1] * i), 2, 1, i > 6 ? ORDER[0] : TEXT);
        } else if (b >= Rack.BUTTON_FUSE) {
            // Shots on a line of time.
            int gap = switch (Rack.Fuse.values()[b - Rack.BUTTON_FUSE]) {
                case SLOW -> 10;
                case STANDARD -> 5;
                case FAST -> 2;
            };
            c.fill(x + 1, y + 8, 13, 1, FAINT);
            for (int at = 2; at < 13; at += gap) c.fill(x + at, y + 3, 1, 5, ORDER[0]);
        } else {
            mode(c, Rack.Mode.values()[b - Rack.BUTTON_MODE], x + 2, y + 2);
        }
    }

    /** The nine tubes, redder the sooner they fire. */
    private static void mode(Canvas c, Rack.Mode mode, int x, int y) {
        // For a signal the picture shows one chosen tube, for random an order that looks like none.
        List<Integer> steps = Rack.steps(mode, Rack.ALL, 6, 5);
        for (int tube = 0; tube < Rack.TUBES; tube++) {
            int step = 0;
            while (step < steps.size() && (steps.get(step) >> tube & 1) == 0) step++;
            int color = step == steps.size() ? ORDER[4] : ORDER[steps.size() < 2 ? 0 : step * 3 / (steps.size() - 1)];
            c.fill(x + tube % 3 * 3, y + tube / 3 * 3, 2, 2, color);
        }
    }

    /**
     * What to say about the place under the mouse, or an empty list.
     *
     * @param slot the empty slot under the mouse, or -1; a filled slot shows its item's own tooltip
     */
    public static List<Line> tooltip(int slot, int mouseX, int mouseY) {
        if (slot >= 0 && slot < Rack.TUBES) {
            return List.of(Line.of("rack.skybloom.tube", WHITE, slot + 1), Line.of("rack.skybloom.tube.hint", GRAY));
        }
        int b = buttonAt(mouseX, mouseY);
        if (b < 0) return List.of();
        Enum<?> choice = b >= Rack.BUTTON_ANGLE ? Rack.Angle.values()[b - Rack.BUTTON_ANGLE]
            : b >= Rack.BUTTON_FUSE ? Rack.Fuse.values()[b - Rack.BUTTON_FUSE] : Rack.Mode.values()[b - Rack.BUTTON_MODE];
        return List.of(Line.of(Rack.key(choice), WHITE), Line.of(Rack.key(choice) + ".hint", GRAY));
    }
}
