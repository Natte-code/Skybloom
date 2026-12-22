package dev.skybloom;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The rules of the Pyrotechnic Table: what each slot accepts, what the contents make, why they make
 * nothing, and what it costs. Both the server, which decides, and the client, which explains, use
 * these methods. {@link TableWork} moves the actual items.
 */
public final class Table {
    /** Id of the block, its item, its recipe and its menu. */
    public static final String ID = "pyrotechnic_table";
    public static final String BLUEPRINT_ITEM = "skybloom:blueprint";
    public static final String INK_ITEM = "minecraft:ink_sac";
    public static final String VANILLA_STAR_ITEM = "minecraft:firework_star";

    // Slots of the menu, in order. Everything below INPUTS holds the player's items.
    public static final int PATTERN = 0;
    public static final int GUNPOWDER = 1;
    public static final int COLORS = 2;
    public static final int FADES = COLORS + Star.MAX_COLORS;
    public static final int MODIFIERS = FADES + Star.MAX_FADES;
    public static final int PAPER = MODIFIERS + Star.MAX_MODIFIERS;
    public static final int INK = PAPER + 1;
    public static final int BLUEPRINT = INK + 1;
    /** Three rows of three; each row is one stage. */
    public static final int STARS = BLUEPRINT + 1;
    public static final int INPUTS = STARS + Rocket.MAX_STAGES * Rocket.MAX_STARS_PER_STAGE;
    /** The star or the rockets. */
    public static final int RESULT = INPUTS;
    /** A new blueprint. */
    public static final int COPY = RESULT + 1;
    /** First of the player's 27 + 9 slots. */
    public static final int PLAYER = COPY + 1;
    public static final int PLAYER_SLOTS = 36;

    // Buttons, sent as the menu's button number.
    public static final int BUTTON_TAB = 0;
    public static final int BUTTON_DISTRIBUTION = 10;
    /** Plus the flight, 1 to 3. */
    public static final int BUTTON_FLIGHT = 20;
    public static final int BUTTON_FILL = 30;

    public enum Tab { STARS, ROCKETS }

    /** What the player has chosen besides the items. */
    public record Settings(Tab tab, Distribution distribution, int flight) {
        public static final Settings DEFAULT = new Settings(Tab.STARS, Distribution.MIXED, 1);

        /** The settings after this button, or null if the button changes none. */
        public Settings press(int button) {
            for (Tab t : Tab.values()) {
                if (button == BUTTON_TAB + t.ordinal()) return new Settings(t, distribution, flight);
            }
            for (Distribution d : Distribution.values()) {
                if (button == BUTTON_DISTRIBUTION + d.id()) return new Settings(tab, d, flight);
            }
            int time = button - BUTTON_FLIGHT;
            return time >= Rocket.MIN_FLIGHT && time <= Rocket.MAX_FLIGHT ? new Settings(tab, distribution, time) : null;
        }

        /** Settings as one number, for the menu's synced data. */
        public int pack() {
            return tab.ordinal() | distribution.id() << 1 | flight << 6;
        }

        /** Never throws: anything unknown becomes the default. */
        public static Settings unpack(int data) {
            try {
                int flight = data >> 6;
                if (flight < Rocket.MIN_FLIGHT || flight > Rocket.MAX_FLIGHT) return DEFAULT;
                return new Settings(Tab.values()[data & 1], Distribution.byId(data >> 1 & 31), flight);
            } catch (IllegalArgumentException e) {
                return DEFAULT;
            }
        }
    }

    /**
     * A stack as these rules see it.
     *
     * @param star   the design in a Skybloom star or a star blueprint, or a vanilla star converted by
     *               {@link #vanillaStar}; otherwise null
     * @param rocket the design in a rocket blueprint, otherwise null
     * @param text   what a letters pattern writes, see {@link Letters#clean}, or what is on a drawing pattern; otherwise empty
     */
    public record Item(String id, int count, Star star, Rocket rocket, String text) {
        public Item(String id, int count, Star star, Rocket rocket) {
            this(id, count, star, rocket, "");
        }

        public static final Item EMPTY = new Item("minecraft:air", 0, null, null);

        public static Item of(String id, int count) {
            return new Item(id, count, null, null);
        }

        public boolean isEmpty() {
            return count <= 0;
        }

        boolean isStar() {
            return id.equals(Crafting.STAR_ITEM) || id.equals(VANILLA_STAR_ITEM);
        }

        /** The {@link Star} or {@link Rocket} of a blueprint, or null. */
        public Object blueprint() {
            return isEmpty() || !id.equals(BLUEPRINT_ITEM) ? null : star != null ? star : rocket;
        }
    }

    /** Why the table makes nothing. The names are part of the translation keys. */
    public enum Problem {
        NO_PATTERN, NO_TEXT, NO_DRAWING, NO_COLOR, SAME_MODIFIER, MODIFIERS_CLASH, SHAPES_ONLY, WORDS_ONLY, NO_STAR, BAD_STAR, NO_PAPER, NO_GUNPOWDER;

        public String key() {
            return "table.skybloom.problem." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /**
     * What the contents make.
     *
     * @param design  the {@link Star} or {@link Rocket}, free to preview, or null if there is none yet
     * @param problem why it cannot be taken, or null if it can
     * @param cost    items taken from each input slot; all zero while there is a problem
     */
    public record Outcome(Object design, Problem problem, List<Integer> cost) {
        public boolean ready() {
            return problem == null;
        }
    }

    /** One line of a blueprint's shopping list. {@code star} is set when a certain star is needed. */
    public record Need(String itemId, Star star, int needed, int have) {
        public boolean missing() {
            return have < needed;
        }
    }

    private Table() {}

    /** Whether the slot belongs to the tab. Shared slots belong to both. */
    public static boolean shown(int slot, Tab tab) {
        if (slot >= STARS && slot < INPUTS) return tab == Tab.ROCKETS;
        if (slot == PATTERN || slot >= COLORS && slot < PAPER) return tab == Tab.STARS;
        return true;
    }

    /** Whether an input slot takes this item. Never true for the two result slots. */
    public static boolean accepts(int slot, Item item) {
        if (item.isEmpty() || slot < 0 || slot >= INPUTS) return false;
        String id = item.id();
        if (slot == PATTERN) return Patterns.byItemId(id).isPresent();
        if (slot == GUNPOWDER) return id.equals(Crafting.GUNPOWDER);
        if (slot < MODIFIERS) return Crafting.dyeId(id) >= 0;
        if (slot < PAPER) return Crafting.MODIFIER_ITEMS.containsKey(id);
        if (slot == PAPER) return id.equals(Crafting.PAPER);
        if (slot == INK) return id.equals(INK_ITEM);
        if (slot == BLUEPRINT) return item.blueprint() != null;
        return item.isStar();
    }

    /** @param table at least {@link #INPUTS} items */
    public static Outcome outcome(List<Item> table, Settings settings) {
        return settings.tab() == Tab.STARS ? star(table, settings) : rocket(table, settings);
    }

    private static Outcome star(List<Item> table, Settings settings) {
        int[] cost = new int[INPUTS];
        Optional<Patterns.Pattern> pattern = Patterns.byItemId(table.get(PATTERN).isEmpty() ? null : table.get(PATTERN).id());
        if (pattern.isEmpty()) return failed(null, Problem.NO_PATTERN);
        if (Patterns.WORDS.contains(pattern.get()) && table.get(PATTERN).text().isEmpty()) return failed(null, Problem.NO_TEXT);
        boolean drawn = pattern.get() == Patterns.DRAWING;
        if (drawn && table.get(PATTERN).text().isEmpty()) return failed(null, Problem.NO_DRAWING);
        // A drawing has its own colors, so dyes for the color slots are left alone.
        List<Integer> colors = drawn ? Drawing.colors(table.get(PATTERN).text()) : dyes(table, COLORS, Star.MAX_COLORS, cost);
        if (colors.isEmpty()) return failed(null, Problem.NO_COLOR);
        List<Integer> fades = dyes(table, FADES, Star.MAX_FADES, cost);
        Set<Modifier> modifiers = EnumSet.noneOf(Modifier.class);
        for (int slot = MODIFIERS; slot < MODIFIERS + Star.MAX_MODIFIERS; slot++) {
            Modifier modifier = table.get(slot).isEmpty() ? null : Crafting.MODIFIER_ITEMS.get(table.get(slot).id());
            if (modifier == null) continue;
            if (!modifiers.add(modifier)) return failed(null, Problem.SAME_MODIFIER);
            if (!Modifier.compatible(modifiers)) return failed(null, Problem.MODIFIERS_CLASH);
            if (!ModifierCatalog.fits(modifier, pattern.get().id())) {
                return failed(null, Shapes.isWord(pattern.get().id()) ? Problem.SHAPES_ONLY : Problem.WORDS_ONLY);
            }
            cost[slot] = 1;
        }
        Star star = new Star(pattern.get().id(), colors, fades, drawn ? Distribution.MIXED : settings.distribution(), modifiers, table.get(PATTERN).text());
        if (table.get(GUNPOWDER).count() < 1) return failed(star, Problem.NO_GUNPOWDER);
        cost[GUNPOWDER] = 1;
        return made(star, cost);
    }

    private static List<Integer> dyes(List<Item> table, int first, int count, int[] cost) {
        List<Integer> dyes = new ArrayList<>();
        for (int slot = first; slot < first + count; slot++) {
            int dye = table.get(slot).isEmpty() ? -1 : Crafting.dyeId(table.get(slot).id());
            if (dye < 0) continue;
            dyes.add(dye);
            cost[slot] = 1;
        }
        return dyes;
    }

    /** Rows without stars are skipped, so a gap costs no time in the air. */
    private static Outcome rocket(List<Item> table, Settings settings) {
        int[] cost = new int[INPUTS];
        List<List<Star>> stages = new ArrayList<>();
        for (int row = 0; row < Rocket.MAX_STAGES; row++) {
            List<Star> stage = new ArrayList<>();
            for (int i = 0; i < Rocket.MAX_STARS_PER_STAGE; i++) {
                int slot = STARS + row * Rocket.MAX_STARS_PER_STAGE + i;
                Item item = table.get(slot);
                if (item.isEmpty()) continue;
                if (item.star() == null) return failed(null, Problem.BAD_STAR);
                stage.add(item.star());
                cost[slot] = 1;
            }
            if (!stage.isEmpty()) stages.add(stage);
        }
        if (stages.isEmpty()) return failed(null, Problem.NO_STAR);
        Rocket rocket = new Rocket(settings.flight(), stages);
        if (table.get(PAPER).count() < 1) return failed(rocket, Problem.NO_PAPER);
        if (table.get(GUNPOWDER).count() < settings.flight()) return failed(rocket, Problem.NO_GUNPOWDER);
        cost[PAPER] = 1;
        cost[GUNPOWDER] = settings.flight();
        return made(rocket, cost);
    }

    private static Outcome failed(Object design, Problem problem) {
        return new Outcome(design, problem, list(new int[INPUTS]));
    }

    private static Outcome made(Object design, int[] cost) {
        return new Outcome(design, null, list(cost));
    }

    private static List<Integer> list(int[] values) {
        return java.util.Arrays.stream(values).boxed().toList();
    }

    /** What the preview shows: the contents, or the blueprint while they make nothing. Null for neither. */
    public static Object design(List<Item> table, Settings settings) {
        Object made = outcome(table, settings).design();
        return made != null ? made : table.get(BLUEPRINT).blueprint();
    }

    /**
     * Saving {@link #design} on paper with ink, which also copies a blueprint. Drawing costs no
     * fireworks, so the design only has to be complete, not paid for.
     */
    public static Outcome copy(List<Item> table, Settings settings) {
        Object design = design(table, settings);
        if (design == null) return failed(null, outcome(table, settings).problem());
        if (table.get(PAPER).count() < 1 || table.get(INK).count() < 1) return failed(design, Problem.NO_PAPER);
        int[] cost = new int[INPUTS];
        cost[PAPER] = 1;
        cost[INK] = 1;
        return made(design, cost);
    }

    /**
     * What the blueprint in the table needs for one craft, against everything the player has.
     *
     * @param available the player's items and the table's inputs
     * @return empty without a blueprint
     */
    public static List<Need> needs(List<Item> table, List<Item> available) {
        List<Need> needs = new ArrayList<>();
        Object design = table.get(BLUEPRINT).blueprint();
        if (design instanceof Star star) {
            int patterns = (int) available.stream().filter(item -> isPattern(item, star)).count();
            needs.add(new Need(Patterns.byId(star.shape()).itemId(), null, 1, patterns));
            need(needs, available, Crafting.GUNPOWDER, null, 1);
            for (int dye : dyesFor(star)) need(needs, available, Crafting.dyeItem(dye), null, 1);
            for (int dye : star.fades()) need(needs, available, Crafting.dyeItem(dye), null, 1);
            for (Modifier modifier : star.modifiers()) need(needs, available, modifierItem(modifier), null, 1);
        } else if (design instanceof Rocket rocket) {
            need(needs, available, Crafting.PAPER, null, 1);
            need(needs, available, Crafting.GUNPOWDER, null, rocket.flight());
            for (List<Star> stage : rocket.stages()) {
                for (Star star : stage) need(needs, available, Crafting.STAR_ITEM, star, 1);
            }
        }
        return List.copyOf(needs);
    }

    private static void need(List<Need> needs, List<Item> available, String id, Star star, int count) {
        for (int i = 0; i < needs.size(); i++) {
            Need n = needs.get(i);
            if (n.itemId().equals(id) && java.util.Objects.equals(n.star(), star)) {
                needs.set(i, new Need(id, star, n.needed() + count, n.have()));
                return;
            }
        }
        int have = 0;
        for (Item item : available) {
            if (is(item, id, star)) have += item.count();
        }
        needs.add(new Need(id, star, count, have));
    }

    /** Whether the item is this one; a vanilla star counts as the Skybloom star it turns into. */
    static boolean is(Item item, String id, Star star) {
        if (item.isEmpty()) return false;
        return star == null ? item.id().equals(id) : item.isStar() && star.equals(item.star());
    }

    /** The dyes that go into the color slots for this star. */
    static List<Integer> dyesFor(Star star) {
        return star.shape() == Shapes.DRAWING ? List.of() : star.colors();
    }

    /** Whether this is the pattern the star is made with; it must have the same text or drawing. */
    static boolean isPattern(Item item, Star star) {
        return is(item, Patterns.byId(star.shape()).itemId(), null) && item.text().equals(star.text());
    }

    /** The item that adds this modifier. */
    static String modifierItem(Modifier modifier) {
        for (var entry : Crafting.MODIFIER_ITEMS.entrySet()) {
            if (entry.getValue() == modifier) return entry.getKey();
        }
        throw new IllegalArgumentException("no item adds " + modifier);
    }

    /**
     * A vanilla star as a Skybloom star. Vanilla's creeper face has no pattern here, and Skybloom
     * stars hold at most four different colors, so some have no counterpart.
     *
     * @param shape  vanilla's name, e.g. {@code "large_ball"}
     * @param colors vanilla's firework colors, {@code 0xRRGGBB}
     */
    public static Optional<Star> vanillaStar(String shape, List<Integer> colors, List<Integer> fades,
                                             boolean trail, boolean twinkle) {
        int id = switch (shape) {
            case "small_ball", "large_ball" -> Shapes.PEONY;
            case "star" -> Shapes.STAR;
            case "burst" -> Shapes.PALM;
            default -> -1;
        };
        List<Integer> base = dyesOf(colors), fade = dyesOf(fades);
        if (id < 0 || base == null || fade == null || base.isEmpty()
            || base.size() > Star.MAX_COLORS || fade.size() > Star.MAX_FADES) return Optional.empty();
        Set<Modifier> modifiers = EnumSet.noneOf(Modifier.class);
        if (trail) modifiers.add(Modifier.TRAIL);
        if (twinkle) modifiers.add(Modifier.TWINKLE);
        return Optional.of(new Star(id, base, fade, Distribution.MIXED, modifiers));
    }

    /** Dye ids without repeats, or null if a color is not a dye's. */
    private static List<Integer> dyesOf(List<Integer> colors) {
        List<Integer> dyes = new ArrayList<>();
        for (int color : colors) {
            int dye = -1;
            for (int i = 0; i < Dyes.COUNT; i++) {
                if (Dyes.rgb(i) == (color & 0xffffff)) dye = i;
            }
            if (dye < 0) return null;
            if (!dyes.contains(dye)) dyes.add(dye);
        }
        return dyes;
    }
}
