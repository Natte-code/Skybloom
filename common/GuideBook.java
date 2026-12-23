package dev.skybloom;

import dev.skybloom.TableView.Canvas;
import dev.skybloom.TableView.Line;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * The guide: an open book with every recipe, drawn with the same items and rules the recipes use. The
 * loaders only lend a {@link Canvas}. It opens where it was last closed.
 */
public final class GuideBook {
    /** Item id, without the namespace. */
    public static final String ID = "guide";
    public static final int WIDTH = 310, HEIGHT = 200;

    /** Where a page's contents may be. */
    public static final int TEXT_WIDTH = 124, TOP = 13, BOTTOM = 180;
    private static final int PAGE_WIDTH = 140;
    private static final int COVER_X = 20, LEFT = 24, RIGHT = 166, MARGIN = 8, FOOT = 183, CORNER = 10;
    private static final int TAB_Y = 9, TAB_STEP = 20, TAB_HEIGHT = 19;
    private static final int STEP = 20, COLUMNS = 6;

    private static final int COVER = 0xff9c2825, COVER_DARK = 0xff681c22, COPPER = 0xffd69b52, COPPER_LIGHT = 0xfff2c77c;
    private static final int COPPER_DARK = 0xffb37742, RIBBON = 0xff35617a, RIBBON_DARK = 0xff204057;
    private static final int PAPER = 0xfff4e8cd, PAPER_EDGE = 0xffd8c49b, PAPER_LINE = 0xffb9a273;
    private static final int SLOT = 0xffe2d2ab, SLOT_DARK = 0xffb59d6c, SLOT_LIGHT = 0xfffff8e6, CHOSEN = 0xffffdf9a;
    private static final int INK = 0xff43321f, FAINT = 0xff7f6a49, TITLE = 0xff8c3f16, COMMAND = 0xff28508c, FOUND = 0xff3d7a2c;
    private static final int NIGHT = 0xff0b0d1a, WHITE = 0xffffffff, GRAY = 0xffaaaaaa;
    private static final String KEY = "guide.skybloom.";

    public static final int KEY_RIGHT = 262, KEY_LEFT = 263, KEY_PAGE_UP = 266, KEY_PAGE_DOWN = 267;

    /** What a click or key did, for the sound. */
    public enum Heard { NOTHING, CLICK, PAGE }

    /** A tab on the left, with as many spreads of two pages as it needs. */
    enum Chapter {
        START("skybloom:rocket", 1), PATTERNS("skybloom:peony_pattern", 1), EFFECTS("minecraft:amethyst_shard", 1),
        ROCKETS("skybloom:pyrotechnic_table", 2), SHELLS("skybloom:eight_inch_shell", 2), CAKES("skybloom:medium_cake", 1),
        LAUNCHING("skybloom:launch_rack", 1), SHOWS("minecraft:jukebox", 1), VILLAGES("minecraft:bell", 1);

        final String icon;
        final int spreads;

        Chapter(String icon, int spreads) {
            this.icon = icon;
            this.spreads = spreads;
        }

        int first() {
            int first = 0;
            for (Chapter before : values()) if (before.ordinal() < ordinal()) first += before.spreads;
            return first;
        }

        Line title() {
            return Line.of(KEY + "tab." + name().toLowerCase(java.util.Locale.ROOT), WHITE);
        }

        static Chapter at(int spread) {
            Chapter found = START;
            for (Chapter chapter : values()) if (chapter.first() <= spread) found = chapter;
            return found;
        }
    }

    public static final int SPREADS = Chapter.VILLAGES.first() + Chapter.VILLAGES.spreads;

    /** What is on the pages, where the mouse can find it. */
    public sealed interface Part {
        int x();
        int y();
        int width();
        int height();

        default boolean has(int px, int py) {
            return px >= x() && py >= y() && px < x() + width() && py < y() + height();
        }
    }

    public record Text(Line line, int x, int y, int width, int height, boolean middle) implements Part {}

    /** @param items the item, or several that all will do; empty for an empty place in a recipe. {@code x, y} is its border. */
    public record Slot(List<String> items, int count, Line note, int x, int y) implements Part {
        @Override public int width() { return 18; }
        @Override public int height() { return 18; }
    }

    public record Arrow(int x, int y) implements Part {
        @Override public int width() { return 16; }
        @Override public int height() { return 9; }
    }

    /** @param item its picture, or null to show the label */
    public record Choice(String item, int count, Line label, List<Line> says, boolean chosen, boolean faint, boolean marked, Runnable pick, int x, int y) implements Part {
        @Override public int width() { return 18; }
        @Override public int height() { return 18; }
    }

    public record Window(int x, int y, int width, int height) implements Part {}

    // Where the book is open; for as long as the game runs.
    private static int spread, pattern = Shapes.PEONY, modifier, shell = 2;
    private static Cake.Size box = Cake.Size.MEDIUM;
    private static Cake.Aim aim = Cake.Aim.FAN;
    private static Cake.Finale finale = Cake.Finale.BURST;
    private static Rack.Mode mode = Rack.Mode.SEQUENTIAL;
    /** What the player has found, or null until the server has told. */
    private static PatternJournal journal;

    private final GuideStage stage = new GuideStage();
    private List<Part> parts = List.of();
    private int ticks;

    public GuideBook() {
        journal = null;
    }

    /** @param patterns one bit for each, see {@link PatternJournal#bits} */
    public static void found(int patterns) {
        journal = PatternJournal.of(patterns);
    }

    public static int spread() {
        return spread;
    }

    // Content.

    private static Line ink(String key, Object... args) {
        return Line.of(KEY + key, INK, args);
    }

    private static Line in(int color, String key, Object... args) {
        return Line.of(key, color, args);
    }

    private static final List<String> DYES = IntStream.range(0, Dyes.COUNT).mapToObj(Crafting::dyeItem).toList();
    private static final List<String> PLANKS = java.util.stream.Stream.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove",
        "cherry", "bamboo", "crimson", "warped").map(wood -> "minecraft:" + wood + "_planks").toList();
    private static final List<String> NONE = List.of();

    private static List<String> one(String item) {
        return List.of(item);
    }

    /** Fills one page from the top. */
    private final class Page {
        final int x;
        final Canvas canvas;
        int y = TOP;

        Page(int page, Canvas canvas) {
            x = page + MARGIN;
            this.canvas = canvas;
        }

        void heading(Line line) {
            parts.add(new Text(in(TITLE, line.key(), line.args().toArray()), x, y, TEXT_WIDTH, 9, true));
            y += 16;
        }

        void label(String key) {
            parts.add(new Text(in(TITLE, KEY + key), x, y, TEXT_WIDTH, 9, false));
            y += 11;
        }

        void text(Line line) {
            int height = canvas.height(line, TEXT_WIDTH);
            parts.add(new Text(line, x, y, TEXT_WIDTH, height, false));
            y += height + 4;
        }

        void middle(Line line) {
            parts.add(new Text(line, x, y, TEXT_WIDTH, 9, true));
            y += 12;
        }

        void window(int height, Object shows) {
            parts.add(new Window(x, y, TEXT_WIDTH, height));
            stage.show(shows);
            y += height + 6;
        }

        /** A recipe where only what goes in matters. */
        void row(String result, int count, List<List<String>> items) {
            int at = x + (TEXT_WIDTH - items.size() * 18 - 42) / 2;
            for (List<String> item : items) {
                parts.add(new Slot(item, 1, null, at, y));
                at += 18;
            }
            parts.add(new Arrow(at + 4, y + 5));
            parts.add(new Slot(one(result), count, null, at + 24, y));
            y += 23;
        }

        /** A recipe as in the crafting table. */
        void grid(String result, int count, List<List<String>> items) {
            int left = x + (TEXT_WIDTH - 54 - 42) / 2;
            for (int i = 0; i < 9; i++) parts.add(new Slot(i < items.size() ? items.get(i) : NONE, 1, null, left + i % 3 * 18, y + i / 3 * 18));
            parts.add(new Arrow(left + 58, y + 23));
            parts.add(new Slot(one(result), count, null, left + 78, y + 18));
            y += 60;
        }

        /** Things to look at, with a note each. */
        void items(Map<String, Line> notes) {
            int i = 0;
            for (var entry : notes.entrySet()) {
                parts.add(new Slot(one(entry.getKey()), 1, entry.getValue(), x + 3 + i % COLUMNS * STEP, y + i / COLUMNS * STEP));
                i++;
            }
            y += (i + COLUMNS - 1) / COLUMNS * STEP + 3;
        }

        int choices, choiceY;

        void choices(int count) {
            choices = 0;
            choiceY = y;
            y += (count + COLUMNS - 1) / COLUMNS * STEP + 3;
        }

        void choice(String item, int count, Line label, List<Line> says, boolean chosen, boolean faint, boolean marked, Runnable pick) {
            parts.add(new Choice(item, count, label, says, chosen, faint, marked, pick, x + 3 + choices % COLUMNS * STEP, choiceY + choices / COLUMNS * STEP));
            choices++;
        }
    }

    private void write(Canvas canvas) {
        parts = new ArrayList<>();
        stage(new Page(LEFT, canvas), new Page(RIGHT, canvas));
        if (parts.stream().noneMatch(Window.class::isInstance)) stage.show(null);
    }

    private void stage(Page left, Page right) {
        Chapter chapter = Chapter.at(spread);
        boolean second = spread > chapter.first();
        switch (chapter) {
            case START -> start(left, right);
            case PATTERNS -> patterns(left, right);
            case EFFECTS -> effects(left, right);
            case ROCKETS -> {
                if (second) table(left, right);
                else rockets(left, right);
            }
            case SHELLS -> {
                if (second) mortars(left, right);
                else shells(left, right);
            }
            case CAKES -> cakes(left, right);
            case LAUNCHING -> launching(left, right);
            case SHOWS -> shows(left, right);
            case VILLAGES -> villages(left, right);
        }
    }

    private static void start(Page left, Page right) {
        String peony = Patterns.byId(Shapes.PEONY).itemId();
        left.heading(ink("start"));
        left.text(ink("start.text"));
        left.label("start.pattern");
        left.row(peony, 1, List.of(one(Crafting.PAPER), one(Crafting.GUNPOWDER), one(Patterns.byId(Shapes.PEONY).clueItemId())));
        left.label("start.star");
        left.row(Crafting.STAR_ITEM, 1, List.of(one(peony), one(Crafting.GUNPOWDER), DYES));
        left.label("start.rocket");
        left.row(Crafting.ROCKET_ITEM, Crafting.ROCKETS_PER_CRAFT, List.of(one(Crafting.PAPER), one(Crafting.GUNPOWDER), one(Crafting.STAR_ITEM)));
        right.window(66, GuideStage.first());
        right.text(ink("start.light"));
        right.text(ink("start.tabs"));
        right.text(ink("start.lost"));
        right.row("skybloom:" + ID, 1, List.of(one("minecraft:book"), one(Crafting.GUNPOWDER)));
    }

    private static Line shape(int id) {
        return in(WHITE, "shape.skybloom." + Shapes.key(id));
    }

    private static boolean has(Patterns.Pattern pattern) {
        return journal != null && journal.discovered().contains(pattern.key());
    }

    private static void patterns(Page left, Page right) {
        left.heading(ink("patterns"));
        if (journal != null) left.middle(in(FAINT, KEY + "patterns.found", journal.discovered().size(), Patterns.COUNT));
        List<Patterns.Pattern> all = new ArrayList<>(Patterns.ALL);
        all.addAll(Patterns.OWN);
        left.choices(all.size());
        for (Patterns.Pattern p : all) {
            boolean own = Shapes.isWord(p.id()), found = has(p);
            List<Line> says = own || journal == null ? List.of(shape(p.id()))
                : List.of(shape(p.id()), in(GRAY, KEY + (found ? "patterns.known" : "patterns.unknown")));
            left.choice(p.itemId(), 1, null, says, p.id() == pattern, !own && journal != null && !found, found, () -> pattern = p.id());
        }

        Patterns.Pattern p = Patterns.byId(pattern);
        right.heading(shape(p.id()));
        right.window(62, Showcase.star(p.id()));
        right.row(p.itemId(), 1, List.of(one(Crafting.PAPER), one(Crafting.GUNPOWDER), one(p.clueItemId())));
        if (p.id() == Shapes.DRAWING) right.text(ink("patterns.drawing"));
        else if (Shapes.isWord(p.id())) right.text(ink("patterns.letters"));
        else {
            if (PatternJournal.TREASURES.contains(p.id())) right.text(ink("treasure." + p.key()));
            else if (PatternJournal.TRADES.contains(p.id())) right.text(ink("patterns.trade"));
            if (has(p)) right.text(in(FOUND, KEY + "patterns.known"));
        }
        right.text(in(FAINT, KEY + "patterns.keep"));
    }

    private static final Star PLAIN = new Star(Shapes.PEONY, List.of(4, 6, 3), List.of(), Distribution.MIXED, java.util.Set.of());

    private static Star with(Modifier modifier) {
        if (ModifierCatalog.fits(modifier, Shapes.PEONY)) return new Star(PLAIN.shape(), PLAIN.colors(), PLAIN.fades(), PLAIN.distribution(), java.util.Set.of(modifier));
        Star word = Showcase.letters(Shapes.LETTERS, "Hello");
        return new Star(word.shape(), word.colors(), word.fades(), word.distribution(), java.util.Set.of(modifier), word.text());
    }

    private static void effects(Page left, Page right) {
        left.heading(ink("effects"));
        left.text(ink("effects.text"));
        left.choices(Modifier.values().length);
        for (Modifier m : Modifier.values()) {
            left.choice(Table.modifierItem(m), 1, null, List.of(in(WHITE, m.translation()), in(GRAY, "modifier.skybloom." + m.key() + ".hint")),
                m.id() == modifier, false, false, () -> modifier = m.id());
        }

        Modifier m = Modifier.byId(modifier);
        right.heading(in(TITLE, m.translation()));
        right.window(50, with(m));
        right.row(Crafting.STAR_ITEM, 1, List.of(one(Patterns.byId(with(m).shape()).itemId()), one(Crafting.GUNPOWDER), DYES, one(Table.modifierItem(m))));
        right.text(in(INK, "modifier.skybloom." + m.key() + ".hint"));
        if (!ModifierCatalog.fits(m, Shapes.PEONY)) right.text(in(FAINT, "table.skybloom.words_only"));
        if (!ModifierCatalog.fits(m, Shapes.LETTERS)) right.text(in(FAINT, "table.skybloom.shapes_only"));
        Line others = null;
        for (Modifier other : Modifier.values()) {
            if (other == m || ModifierCatalog.compatible(m.key(), other.key())) continue;
            Line name = in(FAINT, other.translation());
            others = others == null ? name : in(FAINT, "table.skybloom.pairs", others, name);
        }
        if (others != null) right.text(in(FAINT, "table.skybloom.not_with", others));
    }

    private static final Rocket TOGETHER = Rocket.single(1, List.of(Showcase.star(Shapes.RING), Showcase.star(Shapes.HEART)));

    private static void rockets(Page left, Page right) {
        String heart = Patterns.byId(Shapes.HEART).itemId();
        left.heading(ink("stars"));
        left.row(Crafting.STAR_ITEM, 1, List.of(one(heart), one(Crafting.GUNPOWDER), DYES));
        left.text(ink("stars.text"));
        left.label("stars.fade");
        left.row(Crafting.STAR_ITEM, 1, List.of(one(Crafting.STAR_ITEM), DYES));
        left.text(ink("stars.fade.text"));
        right.heading(ink("rockets"));
        right.row(Crafting.ROCKET_ITEM, Crafting.ROCKETS_PER_CRAFT, List.of(one(Crafting.PAPER), one(Crafting.GUNPOWDER), one(Crafting.STAR_ITEM)));
        right.text(ink("rockets.stars"));
        right.text(ink("rockets.flight"));
        right.window(52, TOGETHER);
        right.text(ink("rockets.use"));
    }

    private static final List<List<String>> TABLE = List.of(one(Crafting.PAPER), one(Crafting.GUNPOWDER), one(Crafting.PAPER),
        one("minecraft:copper_ingot"), one("minecraft:crafting_table"), one("minecraft:copper_ingot"), PLANKS, PLANKS, PLANKS);

    private static void table(Page left, Page right) {
        left.heading(in(TITLE, "block.skybloom.pyrotechnic_table"));
        left.grid("skybloom:pyrotechnic_table", 1, TABLE);
        left.text(ink("table.text"));
        left.text(ink("table.colors"));
        right.heading(ink("stages"));
        right.window(62, Showcase.FINALE);
        right.text(ink("stages.text"));
        right.label("blueprints");
        right.text(ink("blueprints.text"));
    }

    /** What throws each shell. */
    static List<String> lift(Caliber caliber) {
        return switch (caliber) {
            case THREE_INCH -> List.of(Crafting.GUNPOWDER);
            case FIVE_INCH -> Collections.nCopies(3, Crafting.GUNPOWDER);
            case EIGHT_INCH -> List.of(CakeCrafting.CHARGE);
            case SIXTEEN_INCH -> Collections.nCopies(3, CakeCrafting.CHARGE);
            case THIRTY_TWO_INCH -> List.of(CakeCrafting.CHARGE, CakeCrafting.CHARGE, CakeCrafting.CHARGE, CakeCrafting.CORE);
            default -> throw new IllegalArgumentException(caliber + " is no shell");
        };
    }

    private static void shells(Page left, Page right) {
        Caliber chosen = Caliber.SHELLS.get(shell);
        left.heading(ink("shells"));
        left.text(ink("shells.text"));
        left.choices(Caliber.SHELLS.size());
        for (Caliber caliber : Caliber.SHELLS) {
            left.choice("skybloom:" + caliber.item, 1, null, List.of(in(WHITE, "item.skybloom." + caliber.item)), caliber == chosen, false, false,
                () -> shell = Caliber.SHELLS.indexOf(caliber));
        }
        List<List<String>> recipe = new ArrayList<>(List.of(one(Crafting.PAPER), one(CakeCrafting.FUSE), one(Crafting.STAR_ITEM)));
        lift(chosen).forEach(item -> recipe.add(one(item)));
        left.grid("skybloom:" + chosen.item, new CakeCrafting.Shell(chosen, null).count(), recipe);
        right.heading(in(TITLE, "item.skybloom." + chosen.item));
        right.window(96, GuideStage.shell(chosen));
        right.text(ink("shells.size", chosen.height, chosen.spread % 1 == 0 ? (Object) (int) chosen.spread : chosen.spread));
        right.text(in(FAINT, KEY + (chosen.isLarge() ? "shells.large" : "shells.any")));
    }

    private static void mortars(Page left, Page right) {
        List<String> copper = one("minecraft:copper_ingot"), iron = one("minecraft:iron_ingot"), block = one("minecraft:copper_block");
        left.heading(in(TITLE, "block.skybloom.mortar"));
        left.grid("skybloom:mortar", 1, List.of(copper, NONE, copper, copper, NONE, copper, iron, one("minecraft:smooth_stone"), iron));
        left.text(ink("mortar.text"));
        left.text(ink("mortar.use"));
        right.heading(in(TITLE, "block.skybloom.large_mortar"));
        right.grid("skybloom:large_mortar", 1, List.of(block, NONE, block, block, one("skybloom:mortar"), block, iron, iron, iron));
        right.text(ink("mortar.large"));
        right.text(ink("mortar.safe"));
    }

    private static final List<Star> CAKE_STARS = List.of(Showcase.star(Shapes.PEONY), Showcase.star(Shapes.PALM));

    /** What the cake on the page is made of, stars last. */
    static List<List<String>> cakeRecipe(Cake.Size box, Cake.Aim aim, Cake.Finale finale) {
        List<List<String>> recipe = new ArrayList<>(List.of(one(CakeCrafting.FUSE), one(item(CakeCrafting.BOXES, box))));
        if (aim != Cake.Aim.UP) recipe.add(one(item(CakeCrafting.AIMS, aim)));
        for (int i = 0; i < finale.ordinal(); i++) recipe.add(one(CakeCrafting.POWDER));
        for (int i = 0; i < CAKE_STARS.size(); i++) recipe.add(one(Crafting.STAR_ITEM));
        return recipe;
    }

    private static <T> String item(Map<String, T> items, T wanted) {
        return items.entrySet().stream().filter(entry -> entry.getValue() == wanted).findFirst().orElseThrow().getKey();
    }

    private static void cakes(Page left, Page right) {
        Line nothing = in(FAINT, KEY + "nothing");
        left.heading(ink("cakes"));
        left.text(ink("cakes.text"));
        left.label("cakes.box");
        left.choices(4);
        for (Cake.Size size : Cake.Size.values()) {
            left.choice(item(CakeCrafting.BOXES, size), 1, null, List.of(in(WHITE, "tooltip.skybloom.cake.shots", size.shots)), size == box, false, false, () -> box = size);
        }
        left.label("cakes.aim");
        left.choices(4);
        for (Cake.Aim a : Cake.Aim.values()) {
            left.choice(a == Cake.Aim.UP ? null : item(CakeCrafting.AIMS, a), 1, nothing, List.of(in(WHITE, Cake.key(a))), a == aim, false, false, () -> aim = a);
        }
        left.label("cakes.finale");
        left.choices(3);
        for (Cake.Finale f : Cake.Finale.values()) {
            left.choice(f == Cake.Finale.NONE ? null : CakeCrafting.POWDER, f.ordinal(), nothing, List.of(in(WHITE, Cake.key(f))), f == finale, false, false, () -> finale = f);
        }
        right.heading(in(TITLE, "block.skybloom." + box.id()));
        right.window(58, GuideStage.cake(box, new Cake(CAKE_STARS, aim, finale, Cake.Rarity.COMMON, "")));
        right.grid("skybloom:" + box.id(), 1, cakeRecipe(box, aim, finale));
        right.text(ink("cakes.stars", box.shots));
    }

    private static final List<List<String>> RACK = List.of(one(Crafting.PAPER), one(Crafting.PAPER), one(Crafting.PAPER),
        PLANKS, one("minecraft:redstone"), PLANKS, one("minecraft:copper_ingot"), PLANKS, one("minecraft:copper_ingot"));

    private static void launching(Page left, Page right) {
        left.heading(in(TITLE, "block.skybloom.launch_rack"));
        left.grid("skybloom:" + Rack.ID, 1, RACK);
        left.text(ink("rack.text"));
        left.text(ink("rack.dry"));
        right.heading(ink("rack.order"));
        right.choices(Rack.Mode.values().length);
        for (Rack.Mode m : Rack.Mode.values()) {
            right.choice(null, 1, in(INK, "table.skybloom.number", m.ordinal() + 1), List.of(in(WHITE, Rack.key(m))), m == mode, false, false, () -> mode = m);
        }
        right.window(66, GuideStage.rack(mode));
        right.middle(in(TITLE, Rack.key(mode)));
        right.text(in(INK, Rack.key(mode) + ".hint"));
    }

    private static void shows(Page left, Page right) {
        left.heading(ink("shows"));
        left.text(ink("shows.text"));
        left.text(in(COMMAND, KEY + "shows.all"));
        left.text(ink("shows.all.text"));
        left.text(in(COMMAND, KEY + "shows.play"));
        left.text(ink("shows.play.text"));
        right.heading(ink("shows.own"));
        right.window(48, GuideStage.evening());
        right.text(in(COMMAND, KEY + "shows.create"));
        right.text(ink("shows.create.text"));
        right.text(in(COMMAND, KEY + "shows.edit"));
        right.text(ink("shows.edit.text"));
    }

    /** What a pyrotechnician sells, and from which level. */
    private static final Map<String, Line> SOLD = new java.util.LinkedHashMap<>();
    private static final Map<String, Line> TREASURE = new java.util.LinkedHashMap<>();

    static {
        for (Pyrotechnician.Offer offer : Pyrotechnician.OFFERS) {
            for (Pyrotechnician.Trade trade : offer.choices()) {
                String item = trade.gets().item();
                if (!item.equals(Pyrotechnician.EMERALD) && Patterns.byItemId(item).isEmpty()) SOLD.putIfAbsent(item, in(GRAY, KEY + "village.level", offer.level()));
            }
        }
        for (int id : new java.util.TreeSet<>(PatternJournal.TREASURES)) TREASURE.put(Patterns.byId(id).itemId(), in(GRAY, KEY + "treasure." + Patterns.byId(id).key()));
    }

    private static void villages(Page left, Page right) {
        left.heading(ink("village"));
        left.text(ink("village.buys"));
        left.items(SOLD);
        left.text(ink("village.patterns"));
        left.label("treasure");
        left.items(TREASURE);
        right.heading(ink("party"));
        right.window(72, GuideStage.party());
        right.text(ink("party.text"));
        right.text(ink("party.rest", VillageParty.REST_DAYS));
    }

    // Drawing.

    private static Line name(String item) {
        return TableView.itemName(item);
    }

    private String turn(List<String> items) {
        return items.get(ticks / 20 % items.size());
    }

    public void tick() {
        ticks++;
        stage.tick();
    }

    public void paint(Canvas c, int mouseX, int mouseY, double partial) {
        write(c);
        book(c, mouseX, mouseY);
        for (Part part : parts) {
            int x = part.x(), y = part.y();
            switch (part) {
                case Text text -> {
                    if (text.middle) c.text(text.line, x + (text.width - c.width(text.line)) / 2, y);
                    else c.wrapped(text.line, x, y, text.width);
                }
                case Slot slot -> {
                    slot(c, x, y, SLOT, slot.has(mouseX, mouseY) && !slot.items.isEmpty());
                    if (!slot.items.isEmpty()) c.item(turn(slot.items), slot.count, x + 1, y + 1);
                }
                case Arrow arrow -> {
                    c.fill(x, y + 3, 9, 3, FAINT);
                    for (int i = 0; i < 5; i++) c.fill(x + 9 + i, y + i, 1, 9 - 2 * i, FAINT);
                }
                case Choice choice -> {
                    slot(c, x, y, choice.chosen ? CHOSEN : SLOT, choice.has(mouseX, mouseY) || choice.chosen);
                    if (choice.item == null) c.text(choice.label, x + (18 - c.width(choice.label) + 1) / 2, y + 5);
                    else if (choice.faint) c.ghost(choice.item, x + 1, y + 1);
                    else c.item(choice.item, choice.count, x + 1, y + 1);
                    if (choice.marked) c.fill(x + 1, y + 17, 16, 1, FOUND);
                }
                case Window window -> {
                    c.fill(x, y, window.width, window.height, COPPER);
                    c.fill(x + 1, y + 1, window.width - 2, window.height - 2, COVER_DARK);
                    c.fill(x + 2, y + 2, window.width - 4, window.height - 4, NIGHT);
                    c.batch(() -> stage.paint(c, x + 2, y + 2, window.width - 4, window.height - 4, partial));
                }
            }
        }
    }

    private static void slot(Canvas c, int x, int y, int color, boolean lit) {
        c.fill(x, y, 18, 18, lit ? COPPER : SLOT_DARK);
        if (!lit) {
            c.fill(x + 1, y + 17, 17, 1, SLOT_LIGHT);
            c.fill(x + 17, y + 1, 1, 17, SLOT_LIGHT);
        }
        c.fill(x + 1, y + 1, 16, 16, color);
    }

    private static int tabY(Chapter chapter) {
        return TAB_Y + chapter.ordinal() * TAB_STEP;
    }

    private static boolean overTab(Chapter chapter, int x, int y) {
        return x >= 0 && x < COVER_X && y >= tabY(chapter) && y < tabY(chapter) + TAB_HEIGHT;
    }

    private static boolean overBack(int x, int y) {
        return spread > 0 && x >= LEFT + 4 && x < LEFT + 26 && y >= FOOT - 3 && y < FOOT + 11;
    }

    private static boolean overOn(int x, int y) {
        return spread < SPREADS - 1 && x >= RIGHT + PAGE_WIDTH - 26 && x < RIGHT + PAGE_WIDTH - 4 && y >= FOOT - 3 && y < FOOT + 11;
    }

    private void book(Canvas c, int mouseX, int mouseY) {
        Chapter open = Chapter.at(spread);
        // The cover, with its corners cut and a copper line around the pages.
        c.fill(COVER_X + 1, 0, WIDTH - COVER_X - 2, HEIGHT, COVER_DARK);
        c.fill(COVER_X, 1, WIDTH - COVER_X, HEIGHT - 2, COVER_DARK);
        c.fill(COVER_X + 1, 1, WIDTH - COVER_X - 2, HEIGHT - 2, COVER);
        c.fill(COVER_X + 2, 2, WIDTH - COVER_X - 4, HEIGHT - 4, COPPER);
        c.fill(COVER_X + 3, 3, WIDTH - COVER_X - 6, HEIGHT - 6, COVER_DARK);
        for (Chapter chapter : Chapter.values()) {
            int y = tabY(chapter);
            boolean here = chapter == open, over = overTab(chapter, mouseX, mouseY);
            int x = here ? 0 : 2;
            c.fill(x, y, COVER_X - x, TAB_HEIGHT, here || over ? COPPER : COVER_DARK);
            c.fill(x + 1, y + 1, COVER_X - x - 1, TAB_HEIGHT - 2, here ? PAPER : over ? COPPER_LIGHT : COVER);
            c.item(chapter.icon, 1, x + 2, y + 1);
        }
        for (int page : new int[] {LEFT, RIGHT}) {
            // More pages under this one show at its outer edge and below.
            c.fill(page, 4, PAGE_WIDTH, HEIGHT - 8, PAPER_LINE);
            int outer = page == LEFT ? page + 2 : page;
            c.fill(page == LEFT ? page + 1 : page, 4, PAGE_WIDTH - 1, HEIGHT - 9, PAPER_EDGE);
            c.fill(outer, 4, PAGE_WIDTH - 2, HEIGHT - 10, PAPER);
        }
        c.fill(LEFT + PAGE_WIDTH, 4, RIGHT - LEFT - PAGE_WIDTH, HEIGHT - 8, PAPER_LINE);
        c.batch(() -> {
            for (int i = 0; i < 12; i++) {
                int shade = (12 - i) * 5 << 24 | 0x3a2408;
                c.fill(LEFT + PAGE_WIDTH - 1 - i, 4, 1, HEIGHT - 10, shade);
                c.fill(RIGHT + i, 4, 1, HEIGHT - 10, shade);
            }
        });
        for (int page = 0; page < 2; page++) {
            Line number = in(FAINT, "table.skybloom.number", 2 * spread + page + 1);
            c.text(number, (page == 0 ? LEFT : RIGHT) + (PAGE_WIDTH - c.width(number)) / 2, FOOT);
        }
        // Metal corners and a ribbon between the pages.
        for (int i = 0; i < CORNER; i++) {
            int across = CORNER - i, color = i == 0 ? COPPER_DARK : i == 1 ? COPPER_LIGHT : COPPER;
            for (int y : new int[] {i, HEIGHT - 1 - i}) {
                c.fill(COVER_X + (i == 0 ? 1 : 0), y, across - (i == 0 ? 1 : 0), 1, color);
                c.fill(WIDTH - across, y, across - (i == 0 ? 1 : 0), 1, color);
            }
        }
        c.fill(LEFT + PAGE_WIDTH - 1, HEIGHT - 16, 4, 16, RIBBON);
        c.fill(LEFT + PAGE_WIDTH + 2, HEIGHT - 16, 1, 16, RIBBON_DARK);
        if (spread > 0) turner(c, LEFT + 8, -1, overBack(mouseX, mouseY));
        if (spread < SPREADS - 1) turner(c, RIGHT + PAGE_WIDTH - 22, 1, overOn(mouseX, mouseY));
    }

    private static void turner(Canvas c, int x, int way, boolean over) {
        int color = over ? COPPER : FAINT;
        c.fill(way > 0 ? x : x + 5, FOOT + 3, 9, 2, color);
        for (int i = 0; i < 4; i++) c.fill(way > 0 ? x + 9 + i : x + 4 - i, FOOT + i, 1, 8 - 2 * i, color);
    }

    // Mouse and keys, on what was painted last.

    public List<Line> tooltip(int x, int y) {
        for (Chapter chapter : Chapter.values()) if (overTab(chapter, x, y)) return List.of(chapter.title());
        for (Part part : parts) {
            if (!part.has(x, y)) continue;
            if (part instanceof Choice choice) return choice.says;
            if (!(part instanceof Slot slot) || slot.items.isEmpty()) continue;
            List<Line> lines = new ArrayList<>(List.of(name(turn(slot.items))));
            if (slot.items.size() > 1) lines.add(in(GRAY, KEY + (slot.items == DYES ? "any.dye" : "any.planks")));
            if (slot.note != null) lines.add(slot.note);
            return lines;
        }
        return List.of();
    }

    public Heard press(int x, int y) {
        for (Chapter chapter : Chapter.values()) if (overTab(chapter, x, y)) return open(chapter.first());
        if (overBack(x, y)) return open(spread - 1);
        if (overOn(x, y)) return open(spread + 1);
        for (Part part : parts) {
            if (part instanceof Choice choice && choice.has(x, y) && !choice.chosen) {
                choice.pick.run();
                return Heard.CLICK;
            }
        }
        return Heard.NOTHING;
    }

    public Heard key(int key) {
        return switch (key) {
            case KEY_LEFT, KEY_PAGE_UP -> open(spread - 1);
            case KEY_RIGHT, KEY_PAGE_DOWN -> open(spread + 1);
            default -> Heard.NOTHING;
        };
    }

    /** @param up how far the wheel was turned away from the player */
    public Heard scroll(double up) {
        return up == 0 ? Heard.NOTHING : open(spread + (up > 0 ? -1 : 1));
    }

    /** Turns to these two pages, counted from 0. */
    public Heard open(int wanted) {
        if (wanted < 0 || wanted >= SPREADS || wanted == spread) return Heard.NOTHING;
        spread = wanted;
        parts = List.of();
        return Heard.PAGE;
    }

    /** What is on the open pages, as painted last. */
    public List<Part> parts() {
        return List.copyOf(parts);
    }
}
