package dev.skybloom;

import java.util.ArrayList;
import java.util.List;

/**
 * Where everything in the Pyrotechnic Table's screen is, and how it is drawn. The loaders only lend
 * a {@link Canvas}, so the screen looks and reads the same on both.
 */
public final class TableView {
    /** What a loader's screen can draw. Colors are {@code 0xAARRGGBB}. */
    public interface Canvas {
        void fill(int x, int y, int width, int height, int color);

        /** One line of translated text without a shadow. */
        void text(Line line, int x, int y);

        /** Translated text broken into lines of at most this width. */
        void wrapped(Line line, int x, int y, int width);

        int width(Line line);

        /** A faint item picture. */
        void ghost(String id, int x, int y);

        /** An item picture, with the number on it if there are several. */
        default void item(String id, int count, int x, int y) {
            ghost(id, x, y);
        }

        /** Pixels {@link #wrapped} takes downwards. */
        default int height(Line line, int width) {
            return 9;
        }

        /** Draws many small fills at once. */
        void batch(Runnable fills);
    }

    /** A translation key, its arguments (numbers or other lines) and a color. */
    public record Line(String key, int color, List<Object> args) {
        public static Line of(String key, int color, Object... args) {
            return new Line(key, color, List.of(args));
        }
    }

    /** Tries things out on the rules' own items. */
    private static final TableWork<Table.Item> DRY_RUN = new TableWork<>(new TableWork.Stacks<>() {
        @Override public Table.Item look(Table.Item stack) {
            return stack;
        }

        @Override public int max(Table.Item stack) {
            return Patterns.byItemId(stack.id()).isPresent() ? 1 : 64;
        }

        @Override public boolean same(Table.Item a, Table.Item b) {
            return a.id().equals(b.id()) && java.util.Objects.equals(a.star(), b.star()) && a.text().equals(b.text());
        }

        @Override public Table.Item copy(Table.Item stack, int count) {
            return count == 0 ? Table.Item.EMPTY : new Table.Item(stack.id(), count, stack.star(), stack.rocket(), stack.text());
        }

        @Override public Table.Item empty() {
            return Table.Item.EMPTY;
        }
    }, design -> Table.Item.EMPTY, design -> Table.Item.EMPTY);

    /** Everything the screen shows besides the items themselves. */
    public record State(List<Table.Item> table, List<Table.Item> player, Table.Settings settings) {
        List<Table.Need> needs() {
            List<Table.Item> all = new ArrayList<>(table.subList(0, Table.INPUTS));
            all.addAll(player);
            return Table.needs(table, all);
        }

        public boolean canFill() {
            return DRY_RUN.fill(new ArrayList<>(table.subList(0, Table.INPUTS)), new ArrayList<>(player), settings) != null;
        }
    }

    public static final int WIDTH = 248;
    public static final int HEIGHT = 226;

    private static final int WINDOW_X = 150, WINDOW_Y = 24, WINDOW_WIDTH = 90, WINDOW_HEIGHT = 78;
    private static final int INVENTORY_X = 43, INVENTORY_Y = 144;

    private static final int PANEL = 0xffc6c6c6, LIGHT = 0xffffffff, SHADE = 0xff555555, EDGE = 0xff000000;
    private static final int SLOT = 0xff8b8b8b, SLOT_DARK = 0xff373737;
    private static final int COPPER = 0xffb36c43, NIGHT = 0xff0b0d1a;
    private static final int TEXT = 0xff404040, FAINT = 0xff6a6a6a, BAD = 0xffa02020, WHITE = 0xffffffff;
    private static final int GRAY = 0xffaaaaaa, RED = 0xffff5555, GREEN = 0xff55ff55, GOLD = 0xffffaa00;

    /** The items on our screens that the game names as blocks. */
    private static final java.util.Set<String> BLOCKS = java.util.Set.of("minecraft:iron_block", "minecraft:repeater", "minecraft:comparator",
        "minecraft:redstone_lamp", "minecraft:gravel", "minecraft:scaffolding", "minecraft:lily_pad", "minecraft:sand", "minecraft:white_wool", "minecraft:tnt",
        "minecraft:vine", "minecraft:sugar_cane", "minecraft:peony", "minecraft:chain", "minecraft:twisting_vines", "minecraft:oxeye_daisy",
        "minecraft:pointed_dripstone", "minecraft:dandelion", "minecraft:pink_petals", "minecraft:kelp", "minecraft:sunflower", "minecraft:lilac",
        "minecraft:glass", "minecraft:spruce_sapling", "minecraft:calcite", "minecraft:lightning_rod", "minecraft:magma_block",
        "minecraft:crafting_table", "minecraft:smooth_stone", "minecraft:copper_block", "skybloom:pyrotechnic_table", "skybloom:launch_rack",
        "skybloom:mortar", "skybloom:large_mortar");

    /** Sample dyes for the color pattern buttons. */
    private static final int[] SAMPLE = {0xffb3312c, 0xffdecf2a, 0xff6689d3};

    private record Box(int button, int x, int y, int width, int height) {
        boolean has(int px, int py) {
            return px >= x && py >= y && px < x + width && py < y + height;
        }
    }

    private TableView() {}

    public static int slotX(int slot) {
        if (slot >= Table.PLAYER) return INVENTORY_X + (slot - Table.PLAYER) % 9 * 18;
        if (slot == Table.COPY) return 52;
        if (slot == Table.RESULT) return 220;
        if (slot >= Table.STARS) return 26 + (slot - Table.STARS) % 3 * 18;
        return switch (slot) {
            case Table.PATTERN, Table.INK -> 8;
            case Table.GUNPOWDER -> 30;
            case Table.PAPER -> 52;
            case Table.BLUEPRINT -> 86;
            default -> slot >= Table.MODIFIERS ? 86 + (slot - Table.MODIFIERS) * 18
                : 8 + (slot - Table.COLORS) % 4 * 18;
        };
    }

    public static int slotY(int slot) {
        if (slot >= Table.PLAYER + 27) return INVENTORY_Y + 58;
        if (slot >= Table.PLAYER) return INVENTORY_Y + (slot - Table.PLAYER) / 9 * 18;
        if (slot == Table.RESULT) return 112;
        if (slot >= Table.STARS && slot < Table.INPUTS) return 58 + (slot - Table.STARS) / 3 * 18;
        return switch (slot) {
            case Table.PATTERN, Table.GUNPOWDER, Table.PAPER -> 25;
            case Table.INK, Table.COPY, Table.BLUEPRINT -> 118;
            default -> slot >= Table.FADES && slot < Table.MODIFIERS ? 91 : 58;
        };
    }

    private static List<Box> boxes(Table.Tab tab) {
        List<Box> boxes = new ArrayList<>();
        for (Table.Tab t : Table.Tab.values()) boxes.add(new Box(Table.BUTTON_TAB + t.ordinal(), 8 + t.ordinal() * 60, 5, 58, 14));
        if (tab == Table.Tab.STARS) {
            for (Distribution d : Distribution.values()) {
                boxes.add(new Box(Table.BUTTON_DISTRIBUTION + d.id(), 86 + d.id() % 4 * 15, 90 + d.id() / 4 * 11, 14, 10));
            }
        } else {
            for (int flight = Rocket.MIN_FLIGHT; flight <= Rocket.MAX_FLIGHT; flight++) {
                boxes.add(new Box(Table.BUTTON_FLIGHT + flight, 86 + (flight - 1) * 18, 58, 17, 14));
            }
        }
        boxes.add(new Box(Table.BUTTON_FILL, 105, 119, 38, 14));
        return boxes;
    }

    /** The button at this place inside the screen, or -1. */
    public static int buttonAt(Table.Settings settings, int x, int y) {
        for (Box box : boxes(settings.tab())) {
            if (box.has(x, y)) return box.button();
        }
        return -1;
    }

    /** Draws everything behind the items. {@code mouseX} and {@code mouseY} are inside the screen. */
    public static void paint(Canvas c, State state, TablePreview preview, int mouseX, int mouseY, double partial) {
        Table.Tab tab = state.settings().tab();
        c.fill(1, 0, WIDTH - 2, HEIGHT, EDGE);
        c.fill(0, 1, WIDTH, HEIGHT - 2, EDGE);
        c.fill(1, 1, WIDTH - 2, HEIGHT - 2, SHADE);
        c.fill(1, 1, WIDTH - 4, HEIGHT - 4, LIGHT);
        c.fill(3, 3, WIDTH - 6, HEIGHT - 6, PANEL);
        c.fill(4, 20, WIDTH - 8, 1, COPPER);
        c.fill(4, 138, WIDTH - 8, 1, COPPER);

        for (Box box : boxes(tab)) button(c, state, box, box.has(mouseX, mouseY));
        for (int slot = 0; slot < Table.PLAYER + Table.PLAYER_SLOTS; slot++) {
            if (slot < Table.PLAYER && !Table.shown(slot, tab)) continue;
            slot(c, slotX(slot), slotY(slot));
            if (slot < Table.INPUTS && state.table().get(slot).isEmpty() && example(slot) != null) {
                c.ghost(example(slot), slotX(slot), slotY(slot));
            }
        }
        if (tab == Table.Tab.STARS) {
            c.text(Line.of("table.skybloom.colors", TEXT), 8, 47);
            c.text(Line.of("table.skybloom.fades", TEXT), 8, 80);
            c.text(Line.of("table.skybloom.modifiers", TEXT), 86, 47);
            c.text(Line.of("table.skybloom.distribution", TEXT), 86, 80);
        } else {
            c.text(Line.of("table.skybloom.stages", TEXT), 8, 47);
            c.text(Line.of("table.skybloom.flight", TEXT), 86, 47);
            for (int row = 0; row < Rocket.MAX_STAGES; row++) c.text(Line.of("table.skybloom.number", FAINT, row + 1), 14, 62 + row * 18);
            c.wrapped(Line.of("table.skybloom.stages.hint", FAINT), 86, 77, 58);
        }
        // Ink and paper become a blueprint.
        arrow(c, 32, 123);

        c.fill(WINDOW_X - 1, WINDOW_Y - 1, WINDOW_WIDTH + 2, WINDOW_HEIGHT + 2, SLOT_DARK);
        c.fill(WINDOW_X, WINDOW_Y, WINDOW_WIDTH, WINDOW_HEIGHT, NIGHT);
        c.batch(() -> preview.paint(c, WINDOW_X, WINDOW_Y, WINDOW_WIDTH, WINDOW_HEIGHT, partial));

        Line status = status(state);
        if (status != null) c.wrapped(status, WINDOW_X, 106, 64);
    }

    /** Why there is no result, or null if there is one. */
    static Line status(State state) {
        Table.Outcome outcome = Table.outcome(state.table(), state.settings());
        if (outcome.ready()) return null;
        if (outcome.design() == null && state.table().get(Table.BLUEPRINT).blueprint() != null) {
            return state.canFill() ? Line.of("table.skybloom.blueprint.ready", TEXT) : Line.of("table.skybloom.blueprint.missing", BAD);
        }
        return Line.of(outcome.problem().key(), BAD);
    }

    private static void button(Canvas c, State state, Box box, boolean hover) {
        Table.Settings settings = state.settings();
        int b = box.button();
        boolean on = b == Table.BUTTON_TAB + settings.tab().ordinal()
            || b == Table.BUTTON_DISTRIBUTION + settings.distribution().id()
            || b == Table.BUTTON_FLIGHT + settings.flight();
        boolean usable = b != Table.BUTTON_FILL || state.canFill();
        c.fill(box.x(), box.y(), box.width(), box.height(), on ? COPPER : hover && usable ? LIGHT : SHADE);
        c.fill(box.x() + 1, box.y() + 1, box.width() - 2, box.height() - 2, on ? 0xffe6d3c3 : usable ? 0xffb4b4b4 : 0xff9a9a9a);
        if (b >= Table.BUTTON_DISTRIBUTION && b < Table.BUTTON_FLIGHT) {
            sample(c, Distribution.byId(b - Table.BUTTON_DISTRIBUTION), box.x() + 1, box.y() + 1);
            return;
        }
        Line label = switch (b) {
            case Table.BUTTON_TAB -> Line.of("table.skybloom.tab.stars", TEXT);
            case Table.BUTTON_TAB + 1 -> Line.of("table.skybloom.tab.rockets", TEXT);
            case Table.BUTTON_FILL -> Line.of("table.skybloom.fill", usable ? TEXT : FAINT);
            default -> Line.of("table.skybloom.number", TEXT, b - Table.BUTTON_FLIGHT);
        };
        c.text(label, box.x() + (box.width() - c.width(label) + 1) / 2, box.y() + 3);
    }

    /** A 12 by 8 picture of how the colors spread. */
    private static void sample(Canvas c, Distribution distribution, int x, int y) {
        int[] picture = SAMPLES[distribution.ordinal()];
        for (int i = 0; i < picture.length; i++) c.fill(x + i % 15, y + i / 15, 1, 1, picture[i]);
    }

    /** Drawn once, for they are shown in every frame. */
    private static final int[][] SAMPLES = java.util.Arrays.stream(Distribution.values()).map(TableView::sample).toArray(int[][]::new);

    private static int[] sample(Distribution distribution) {
        int[] picture = new int[15 * 8];
        for (int py = 0; py < 8; py++) {
            for (int px = 0; px < 12; px++) {
                double dx = (px - 5.5) / 6, dy = (py - 3.5) / 4;
                int color = switch (distribution) {
                    case MIXED -> SAMPLE[(px * 7 + py * 5 + px * py) % 3];
                    case ALTERNATING -> SAMPLE[px / 2 % 3];
                    case GRADIENT -> 0xff000000 | Colors.gradient(new int[] {SAMPLE[0] & 0xffffff, SAMPLE[1] & 0xffffff, SAMPLE[2] & 0xffffff}, px / 11.0);
                    case RADIAL -> SAMPLE[Math.min(2, (int) ((Math.atan2(dy, dx) / (2 * Math.PI) + 0.5) * 3))];
                    case LAYERED -> SAMPLE[py * 3 / 8];
                    case CORE -> dx * dx * 4 + dy * dy * 2.5 < 1 ? SAMPLE[0] : SAMPLE[1 + (px + py) % 2];
                    case SPLIT -> SAMPLE[px / 4];
                    case SPIRAL -> SAMPLE[Math.floorMod((int) Math.floor(3 * (Math.atan2(dy, dx) / Math.PI + 1.1 * Math.hypot(dx, dy))), 3)];
                };
                picture[py * 15 + px] = color;
            }
        }
        return picture;
    }

    static void slot(Canvas c, int x, int y) {
        c.fill(x - 1, y - 1, 18, 18, SLOT_DARK);
        c.fill(x, y, 17, 17, LIGHT);
        c.fill(x, y, 16, 16, SLOT);
    }

    /** What to picture in an empty slot, or null. */
    private static String example(int slot) {
        if (slot == Table.PATTERN) return Patterns.byId(Shapes.WILLOW).itemId();
        if (slot == Table.GUNPOWDER) return Crafting.GUNPOWDER;
        if (slot == Table.COLORS) return Crafting.dyeItem(4);
        if (slot == Table.FADES) return Crafting.dyeItem(14);
        if (slot == Table.MODIFIERS) return Table.modifierItem(Modifier.TRAIL);
        if (slot == Table.PAPER) return Crafting.PAPER;
        if (slot == Table.INK) return Table.INK_ITEM;
        if (slot == Table.BLUEPRINT) return Table.BLUEPRINT_ITEM;
        return slot == Table.STARS ? Crafting.STAR_ITEM : null;
    }

    private static void arrow(Canvas c, int x, int y) {
        c.fill(x, y + 2, 9, 2, FAINT);
        for (int i = 0; i < 3; i++) c.fill(x + 9 + i, y + i, 1, 6 - 2 * i, FAINT);
    }

    /**
     * What to say about the place under the mouse, or an empty list.
     *
     * @param slot the empty slot under the mouse, or -1; a filled slot shows its item's own tooltip
     */
    public static List<Line> tooltip(State state, int slot, int mouseX, int mouseY) {
        List<Line> lines = new ArrayList<>();
        if (slot >= 0 && slot < Table.PLAYER) {
            String name = slot == Table.PATTERN ? "pattern" : slot == Table.GUNPOWDER ? "gunpowder" : slot < Table.FADES && slot >= Table.COLORS ? "color"
                : slot >= Table.FADES && slot < Table.MODIFIERS ? "fade" : slot >= Table.MODIFIERS && slot < Table.PAPER ? "modifier"
                : slot == Table.PAPER ? "paper" : slot == Table.INK ? "ink" : slot == Table.BLUEPRINT ? "blueprint"
                : slot == Table.COPY ? "copy" : slot == Table.RESULT ? "result" : "star";
            lines.add(Line.of("table.skybloom.slot." + name, WHITE));
            if (name.equals("modifier")) {
                // Two in each line, so that the list fits on small screens.
                Modifier[] all = Modifier.values();
                for (int i = 0; i < all.length; i += 2) {
                    Line first = pair(all[i]);
                    lines.add(i + 1 < all.length ? Line.of("table.skybloom.pairs", GRAY, first, pair(all[i + 1])) : first);
                }
            }
            return lines;
        }
        int button = buttonAt(state.settings(), mouseX, mouseY);
        if (button >= Table.BUTTON_DISTRIBUTION && button < Table.BUTTON_FLIGHT) {
            String key = key(Distribution.byId(button - Table.BUTTON_DISTRIBUTION));
            lines.add(Line.of(key, WHITE));
            lines.add(Line.of(key + ".hint", GRAY));
        } else if (button > Table.BUTTON_FLIGHT && button < Table.BUTTON_FILL) {
            lines.add(Line.of("table.skybloom.flight.hint", WHITE, button - Table.BUTTON_FLIGHT));
        } else if (button == Table.BUTTON_FILL) {
            lines.add(Line.of("table.skybloom.fill.hint", WHITE));
            for (Table.Need need : state.needs()) {
                Object name = need.star() == null ? itemName(need.itemId())
                    : Line.of("table.skybloom.star_of", WHITE, Line.of("shape.skybloom." + Shapes.key(need.star().shape()), WHITE));
                lines.add(Line.of("table.skybloom.need", need.missing() ? RED : GREEN, name, need.have(), need.needed()));
            }
        }
        return lines;
    }

    private static Line pair(Modifier modifier) {
        return Line.of("table.skybloom.pair", GRAY, itemName(Table.modifierItem(modifier)), Line.of(modifier.translation(), WHITE));
    }

    /** What to add to an item's own tooltip while the table is open: what it does to a star. Empty for most items. */
    public static List<Line> modifierTooltip(String itemId) {
        Modifier modifier = Crafting.MODIFIER_ITEMS.get(itemId);
        if (modifier == null) return List.of();
        List<Line> lines = new ArrayList<>();
        lines.add(Line.of("table.skybloom.modifier", GOLD, Line.of(modifier.translation(), GOLD)));
        lines.add(Line.of("modifier.skybloom." + modifier.key() + ".hint", GRAY));
        if (!ModifierCatalog.fits(modifier, Shapes.LETTERS)) lines.add(Line.of("table.skybloom.shapes_only", GRAY));
        if (!ModifierCatalog.fits(modifier, Shapes.PEONY)) lines.add(Line.of("table.skybloom.words_only", GRAY));
        // One line for each two, as above.
        List<Line> not = java.util.Arrays.stream(Modifier.values()).filter(m -> m != modifier && !ModifierCatalog.compatible(m.key(), modifier.key()))
            .map(m -> Line.of(m.translation(), RED)).toList();
        for (int i = 0; i < not.size(); i += 2) {
            lines.add(i + 1 < not.size() ? Line.of("table.skybloom.not_with.two", GRAY, not.get(i), not.get(i + 1)) : Line.of("table.skybloom.not_with", GRAY, not.get(i)));
        }
        return lines;
    }

    /** Translation key of a color pattern. */
    public static String key(Distribution distribution) {
        return "distribution.skybloom." + distribution.name().toLowerCase(java.util.Locale.ROOT);
    }

    static Line itemName(String id) {
        return Line.of((BLOCKS.contains(id) || id.endsWith("_planks") || id.endsWith("_cake") ? "block." : "item.") + id.replace(':', '.'), WHITE);
    }
}
