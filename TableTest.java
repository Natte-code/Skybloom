import dev.skybloom.*;
import java.util.*;
import java.util.function.Consumer;

/**
 * The Pyrotechnic Table: what makes what, what it costs, and that no order of clicks, shift-clicks,
 * fills and closings creates or loses an item.
 */
public final class TableTest {
    private static final Table.Item EMPTY = Table.Item.EMPTY;
    private static final Table.Settings STARS = Table.Settings.DEFAULT;
    private static final Table.Settings ROCKETS = new Table.Settings(Table.Tab.ROCKETS, Distribution.MIXED, 2);
    private static final Star RED = new Star(Shapes.PEONY, List.of(14), List.of(), Distribution.MIXED, Set.of());
    private static final Star BLUE = new Star(Shapes.RING, List.of(11), List.of(), Distribution.CORE, Set.of());

    private static final TableWork.Stacks<Table.Item> STACKS = new TableWork.Stacks<>() {
        public Table.Item look(Table.Item stack) { return stack; }
        public int max(Table.Item stack) { return limit(stack.id()); }
        public boolean same(Table.Item a, Table.Item b) {
            return a.id().equals(b.id()) && Objects.equals(a.star(), b.star()) && Objects.equals(a.rocket(), b.rocket());
        }
        public Table.Item copy(Table.Item s, int count) {
            return count == 0 ? EMPTY : new Table.Item(s.id(), count, s.star(), s.rocket(), s.text());
        }
        public Table.Item empty() { return EMPTY; }
    };
    private static final TableWork<Table.Item> WORK = new TableWork<>(STACKS, TableTest::made, TableTest::drawn);

    /** The stack limits of the real items. */
    private static int limit(String id) {
        return id.endsWith("_pattern") ? 1 : id.equals(Table.BLUEPRINT_ITEM) ? 16 : 64;
    }

    private static Table.Item made(Object design) {
        return design instanceof Star s ? star(s, 1) : new Table.Item(Crafting.ROCKET_ITEM, Crafting.ROCKETS_PER_CRAFT, null, (Rocket) design);
    }

    private static Table.Item drawn(Object design) {
        return new Table.Item(Table.BLUEPRINT_ITEM, 1, design instanceof Star s ? s : null, design instanceof Rocket r ? r : null);
    }

    private static Table.Item star(Star star, int count) {
        return new Table.Item(Crafting.STAR_ITEM, count, star, null);
    }

    private static Table.Item item(String id, int count) {
        return Table.Item.of(id, count);
    }

    private static List<Table.Item> empty(int size) {
        return new ArrayList<>(Collections.nCopies(size, EMPTY));
    }

    private static List<Table.Item> starTable(int dyes, int powder) {
        List<Table.Item> t = empty(Table.INPUTS);
        t.set(Table.PATTERN, item("skybloom:willow_pattern", 1));
        t.set(Table.GUNPOWDER, item(Crafting.GUNPOWDER, powder));
        t.set(Table.COLORS, item("minecraft:red_dye", dyes));
        t.set(Table.COLORS + 2, item("minecraft:blue_dye", dyes));
        t.set(Table.FADES + 3, item("minecraft:white_dye", dyes));
        t.set(Table.MODIFIERS + 1, item("minecraft:diamond", dyes));
        return t;
    }

    private static List<Table.Item> rocketTable(int count) {
        List<Table.Item> t = empty(Table.INPUTS);
        t.set(Table.PAPER, item(Crafting.PAPER, count));
        t.set(Table.GUNPOWDER, item(Crafting.GUNPOWDER, 2 * count));
        t.set(Table.STARS, star(RED, count));
        t.set(Table.STARS + 1, star(RED, count));
        t.set(Table.STARS + 8, star(BLUE, count));
        return t;
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) {
        stars();
        rockets();
        slots();
        settings();
        shiftClick();
        blueprints();
        fill();
        limits();
        fillAndPreviewDetails();
        calmPops();
        vanillaStars();
        distributions();
        preview();
        view();
        for (long seed = 0; seed < 400; seed++) randomClicks(seed);
        System.out.println("TableTest: all tests passed");
    }

    private static void problem(List<Table.Item> t, Table.Settings s, Table.Problem p) {
        Table.Outcome o = Table.outcome(t, s);
        check(o.problem() == p, "expected " + p + ", got " + o.problem());
        check(o.cost().stream().allMatch(c -> c == 0), p + " costs nothing");
        List<Table.Item> before = List.copyOf(t);
        check(!WORK.pay(t, s, false) && t.equals(before), p + " takes nothing");
        check(WORK.result(t, s).isEmpty(), p + " gives nothing");
    }

    private static void stars() {
        List<Table.Item> t = starTable(2, 2);
        Star star = (Star) Table.outcome(t, STARS).design();
        check(star.equals(new Star(Shapes.WILLOW, List.of(14, 11), List.of(0), Distribution.MIXED, Set.of(Modifier.TRAIL))), "star " + star);
        check(WORK.pay(t, STARS, false), "paid");
        check(t.get(Table.PATTERN).count() == 1, "pattern stays");
        for (int s : new int[] {Table.GUNPOWDER, Table.COLORS, Table.COLORS + 2, Table.FADES + 3, Table.MODIFIERS + 1}) {
            check(t.get(s).count() == 1, "one from slot " + s);
        }
        problem(starTable(1, 0), STARS, Table.Problem.NO_GUNPOWDER);
        check(Table.outcome(starTable(1, 0), STARS).design() != null, "preview needs no gunpowder");
        problem(empty(Table.INPUTS), STARS, Table.Problem.NO_PATTERN);
        t = starTable(1, 1);
        t.set(Table.COLORS, EMPTY);
        t.set(Table.COLORS + 2, EMPTY);
        problem(t, STARS, Table.Problem.NO_COLOR);
        t = starTable(1, 1);
        t.set(Table.MODIFIERS, item("minecraft:diamond", 1));
        problem(t, STARS, Table.Problem.SAME_MODIFIER);
        t.set(Table.MODIFIERS, item("minecraft:glowstone_dust", 1));
        check(((Star) Table.outcome(t, STARS).design()).modifiers().size() == 2, "different modifiers combine");
        for (Distribution d : Distribution.values()) {
            check(((Star) Table.outcome(t, STARS.press(Table.BUTTON_DISTRIBUTION + d.id())).design()).distribution() == d, "uses " + d);
        }
    }

    private static void rockets() {
        List<Table.Item> t = rocketTable(2);
        Rocket rocket = (Rocket) Table.outcome(t, ROCKETS).design();
        check(rocket.flight() == 2 && rocket.stages().equals(List.of(List.of(RED, RED), List.of(BLUE))), "rows become stages " + rocket);
        check(WORK.result(t, ROCKETS).count() == 3, "three rockets");
        check(WORK.pay(t, ROCKETS, false) && t.get(Table.GUNPOWDER).count() == 2 && t.get(Table.PAPER).count() == 1, "flight costs gunpowder");
        t.set(Table.GUNPOWDER, item(Crafting.GUNPOWDER, 1));
        problem(t, ROCKETS, Table.Problem.NO_GUNPOWDER);
        t.set(Table.PAPER, EMPTY);
        problem(t, ROCKETS, Table.Problem.NO_PAPER);
        problem(empty(Table.INPUTS), ROCKETS, Table.Problem.NO_STAR);
        t = rocketTable(1);
        t.set(Table.STARS + 4, item(Table.VANILLA_STAR_ITEM, 1));
        problem(t, ROCKETS, Table.Problem.BAD_STAR);
        for (int i = 0; i < 9; i++) t.set(Table.STARS + i, star(BLUE, 1));
        Rocket full = (Rocket) Table.outcome(t, ROCKETS.press(Table.BUTTON_FLIGHT + 1)).design();
        check(full.stages().stream().mapToInt(List::size).sum() == 9 && full.damage() == rocket.damage() && full.damage() == 7, "damage does not grow with stars");
        check(new Rocket(1, List.of()).damage() == 0, "an empty rocket is harmless");
    }

    private static void slots() {
        List<String> ids = new ArrayList<>(List.of(Crafting.GUNPOWDER, Crafting.PAPER, Table.INK_ITEM, "minecraft:red_dye",
            "minecraft:diamond", "minecraft:glowstone_dust", "skybloom:ring_pattern", "minecraft:dirt", Table.VANILLA_STAR_ITEM));
        for (String id : ids) {
            for (int slot = -1; slot < Table.PLAYER + 40; slot++) {
                boolean want = slot == Table.PATTERN ? id.endsWith("_pattern") : slot == Table.GUNPOWDER ? id.equals(Crafting.GUNPOWDER)
                    : slot >= Table.COLORS && slot < Table.MODIFIERS ? id.endsWith("_dye")
                    : slot >= Table.MODIFIERS && slot < Table.PAPER ? id.endsWith("diamond") || id.endsWith("_dust")
                    : slot == Table.PAPER ? id.equals(Crafting.PAPER) : slot == Table.INK ? id.equals(Table.INK_ITEM)
                    : slot >= Table.STARS && slot < Table.INPUTS && id.equals(Table.VANILLA_STAR_ITEM);
                check(Table.accepts(slot, item(id, 1)) == want, "slot " + slot + " and " + id);
                check(!Table.accepts(slot, EMPTY), "nothing is not an item");
            }
        }
        check(Table.accepts(Table.BLUEPRINT, drawn(RED)) && !Table.accepts(Table.BLUEPRINT, item(Table.BLUEPRINT_ITEM, 1)), "only drawn blueprints");
    }

    private static void settings() {
        for (Table.Tab tab : Table.Tab.values()) for (Distribution d : Distribution.values()) for (int f = 1; f <= 3; f++) {
            Table.Settings s = new Table.Settings(tab, d, f);
            check(Table.Settings.unpack(s.pack()).equals(s), "round trip " + s);
        }
        for (int data = -300; data < 1000; data++) Table.Settings.unpack(data);
        for (int button = -50; button < 200; button++) {
            Table.Settings s = STARS.press(button);
            boolean known = button == 0 || button == 1 || button >= 10 && button < 18 || button > 20 && button <= 23;
            check(s != null == known, "button " + button);
        }
    }

    private static void shiftClick() {
        List<Table.Item> t = starTable(5, 3), inv = empty(36);
        check(WORK.craftAll(t, inv, STARS) == 3 && count(inv, Crafting.STAR_ITEM) == 3, "stops when gunpowder runs out");
        check(t.get(Table.COLORS).count() == 2, "paid three");

        List<Table.Item> mine = empty(36);
        mine.set(0, item("minecraft:diamond", 9));
        List<Table.Item> used = starTable(60, 1);
        check(WORK.moveIn(used, mine, 0, STARS) && used.get(Table.MODIFIERS + 1).count() == 64 && mine.get(0).count() == 5, "tops up");
        check(!WORK.moveIn(used, mine, 0, STARS), "no second slot for the same modifier");
        check(!WORK.moveIn(used, mine, 0, ROCKETS), "not into a hidden slot");

        t = starTable(5, 9);
        t.set(Table.COLORS, item("minecraft:red_dye", 2));
        check(WORK.craftAll(t, inv, STARS) == 2, "a missing color does not change the star");

        inv = new ArrayList<>(Collections.nCopies(36, item("minecraft:dirt", 64)));
        List<Table.Item> before = List.copyOf(inv);
        t = rocketTable(4);
        List<Table.Item> table = List.copyOf(t);
        check(WORK.craftAll(t, inv, ROCKETS) == 0 && t.equals(table) && inv.equals(before), "full inventory costs nothing");
        Table.Item rockets = WORK.result(t, ROCKETS);
        inv.set(7, STACKS.copy(rockets, 60));
        check(WORK.craftAll(t, inv, ROCKETS) == 1 && inv.get(7).count() == 63, "a batch that only half fits is not made");
        check(t.get(Table.PAPER).count() == 3, "paid for the one that fit");
    }

    private static void blueprints() {
        List<Table.Item> t = starTable(1, 0), inv = empty(36);
        check(!WORK.copyOne(t, inv, STARS), "needs paper and ink");
        t.set(Table.PAPER, item(Crafting.PAPER, 2));
        t.set(Table.INK, item(Table.INK_ITEM, 2));
        check(WORK.copyOne(t, inv, STARS) && count(inv, Table.BLUEPRINT_ITEM) == 1, "drawn without gunpowder");
        check(t.get(Table.PAPER).count() == 1 && t.get(Table.INK).count() == 1 && t.get(Table.COLORS).count() == 1, "costs paper and ink only");
        List<Table.Item> copy = empty(Table.INPUTS);
        copy.set(Table.PAPER, item(Crafting.PAPER, 1));
        copy.set(Table.INK, item(Table.INK_ITEM, 1));
        copy.set(Table.BLUEPRINT, inv.get(0));
        check(WORK.blueprint(copy, STARS).equals(inv.get(0)), "a blueprint can be copied");
        check(WORK.pay(copy, STARS, true) && copy.get(Table.BLUEPRINT).count() == 1, "the original stays");
        check(WORK.result(copy, STARS).isEmpty(), "a blueprint alone makes nothing");
    }

    private static void fill() {
        List<Table.Item> t = empty(Table.INPUTS), inv = empty(36);
        check(WORK.fill(t, inv, STARS) == null, "nothing to fill from");
        Star star = new Star(Shapes.WILLOW, List.of(14, 14), List.of(0), Distribution.RADIAL, Set.of(Modifier.TWINKLE));
        t.set(Table.BLUEPRINT, drawn(star));
        t.set(Table.PATTERN, item("skybloom:ring_pattern", 1));
        inv.set(0, item("skybloom:willow_pattern", 1));
        inv.set(1, item("minecraft:red_dye", 3));
        inv.set(2, item("minecraft:white_dye", 5));
        inv.set(3, item("minecraft:glowstone_dust", 5));
        List<Table.Item> all = new ArrayList<>(t);
        all.addAll(inv);
        List<Table.Need> needs = Table.needs(t, all);
        check(needs.stream().filter(Table.Need::missing).map(Table.Need::itemId).toList().equals(List.of(Crafting.GUNPOWDER)), "gunpowder missing " + needs);
        check(needs.stream().anyMatch(n -> n.itemId().equals("minecraft:red_dye") && n.needed() == 2 && n.have() == 3), "two of the same dye");
        List<Table.Item> t0 = List.copyOf(t), i0 = List.copyOf(inv);
        check(WORK.fill(t, inv, STARS) == null && t.equals(t0) && inv.equals(i0), "missing items move nothing");
        inv.set(4, item(Crafting.GUNPOWDER, 9));
        Table.Settings s = WORK.fill(t, inv, ROCKETS);
        check(s != null && s.tab() == Table.Tab.STARS && s.distribution() == Distribution.RADIAL, "settings follow");
        check(star.equals(Table.outcome(t, s).design()) && Table.outcome(t, s).ready(), "ready to craft");
        check(count(inv, "skybloom:ring_pattern") == 1, "the old pattern came back");
        check(WORK.fill(t, inv, s) == null, "no dye for a second set");
        inv.set(1, item("minecraft:red_dye", 2));
        check(WORK.fill(t, inv, s) != null && WORK.craftAll(t, inv, s) == 2, "repeat crafting is paid with real items");

        Rocket rocket = new Rocket(3, List.of(List.of(RED, BLUE), List.of(RED)));
        t = empty(Table.INPUTS);
        inv = empty(36);
        t.set(Table.BLUEPRINT, drawn(rocket));
        inv.set(0, star(RED, 4));
        inv.set(1, star(BLUE, 1));
        inv.set(2, item(Crafting.GUNPOWDER, 3));
        inv.set(3, item(Crafting.PAPER, 1));
        s = WORK.fill(t, inv, STARS);
        check(s != null && rocket.equals(Table.outcome(t, s).design()) && WORK.craftAll(t, inv, s) == 1, "rocket blueprint");
        check(count(inv, Crafting.STAR_ITEM) == 2, "one red left in each stack");

        // A plain drawing takes only gunpowder, whatever dyes lie in the color slots.
        String heart = Drawing.EXAMPLES.getFirst();
        t = empty(Table.INPUTS);
        inv = empty(36);
        t.set(Table.BLUEPRINT, drawn(Showcase.drawing(heart)));
        t.set(Table.COLORS, item("minecraft:red_dye", 1));
        inv.set(0, new Table.Item(Patterns.DRAWING.itemId(), 1, null, null, heart));
        inv.set(1, item(Crafting.GUNPOWDER, 3));
        s = WORK.fill(t, inv, ROCKETS);
        check(s != null && Showcase.drawing(heart).equals(Table.outcome(t, s).design()) && t.get(Table.GUNPOWDER).count() == 1, "one drawing");
        t.set(Table.COLORS, item("minecraft:red_dye", 1));
        check(WORK.fill(t, inv, s) != null && t.get(Table.GUNPOWDER).count() == 2, "and one more");
        check(WORK.craftAll(t, inv, s) == 2 && t.get(Table.COLORS).count() == 1, "the dye is not used");
    }

    /** Full and overfull stacks, and things already lying in the shared slots. */
    private static void limits() {
        List<Table.Item> t = starTable(64, 64), inv = empty(36);
        inv.set(0, item("skybloom:willow_pattern", 1));
        check(!WORK.moveIn(t, inv, 0, STARS) && inv.get(0).count() == 1, "one pattern at a time");
        check(WORK.craftAll(t, inv, STARS) == 64 && count(inv, Crafting.STAR_ITEM) == 64, "a whole stack at once");
        check(t.get(Table.PATTERN).count() == 1, "the pattern outlives them all");

        t = empty(Table.INPUTS);
        t.set(Table.BLUEPRINT, STACKS.copy(drawn(RED), 16));
        inv = new ArrayList<>(Collections.nCopies(36, item("minecraft:dirt", 64)));
        inv.set(3, STACKS.copy(drawn(RED), 16));
        t.set(Table.PAPER, item(Crafting.PAPER, 1));
        t.set(Table.INK, item(Table.INK_ITEM, 1));
        check(!WORK.moveIn(t, inv, 3, STARS), "blueprints stop at 16");
        check(!WORK.copyOne(t, inv, STARS) && t.get(Table.INK).count() == 1, "no room for a 17th, nothing paid");

        inv = empty(36);
        inv.set(0, item(Crafting.PAPER, 99));
        t.set(Table.PAPER, item(Crafting.PAPER, 80));
        check(!WORK.moveIn(t, inv, 0, STARS), "an overfull slot takes no more");
        t.set(Table.PAPER, EMPTY);
        check(WORK.moveIn(t, inv, 0, STARS) && inv.get(0).count() == 35, "an overfull stack is split");

        // Leftover gunpowder is used first, and what lies in the other tab stays.
        t = rocketTable(1);
        t.set(Table.BLUEPRINT, drawn(RED));
        t.set(Table.GUNPOWDER, item(Crafting.GUNPOWDER, 5));
        inv = empty(36);
        inv.set(0, item("skybloom:peony_pattern", 1));
        inv.set(1, item("minecraft:red_dye", 1));
        Table.Settings s = WORK.fill(t, inv, ROCKETS);
        check(s != null && t.get(Table.GUNPOWDER).count() == 5 && t.get(Table.STARS).count() == 1, "leftovers are kept");

        t.set(Table.BLUEPRINT, drawn(new Rocket(1, List.of())));
        List<Table.Item> before = List.copyOf(t);
        check(WORK.fill(t, inv, STARS) == null && t.equals(before), "an empty rocket cannot be laid out");
    }

    private static void vanillaStars() {
        Star s = Table.vanillaStar("star", List.of(Dyes.rgb(14), Dyes.rgb(14)), List.of(Dyes.rgb(4)), true, false).orElseThrow();
        check(s.equals(new Star(Shapes.STAR, List.of(14), List.of(4), Distribution.MIXED, Set.of(Modifier.TRAIL))), "converted " + s);
        check(Table.vanillaStar("creeper", List.of(Dyes.rgb(1)), List.of(), false, false).isEmpty(), "no creeper face");
        check(Table.vanillaStar("burst", List.of(), List.of(), false, false).isEmpty(), "no color");
        check(Table.vanillaStar("burst", List.of(0x123456), List.of(), false, false).isEmpty(), "unknown color");
        List<Integer> five = new ArrayList<>();
        for (int i = 0; i < 5; i++) five.add(Dyes.rgb(i));
        check(Table.vanillaStar("burst", five, List.of(), false, false).isEmpty(), "too many colors");
    }

    /** The color a spark of this dye starts with. */
    private static int glow(int dye) {
        return StarPalette.of(new Star(0, List.of(dye), List.of(), Distribution.MIXED, Set.of())).color(0, 1, 0);
    }

    /** Colors must follow where the sparks go, in every shape. */
    private static void distributions() {
        double[] basis = {1, 0, 0, 0, 1, 0, 0, 0, 1};
        for (var pattern : Patterns.ALL) {
            for (Distribution d : Distribution.values()) {
                Star star = new Star(pattern.id(), List.of(14, 4, 11), List.of(), d, Set.of());
                List<Sparks.Spark> sparks = Sparks.of(pattern.id(), star, basis, 5);
                int first = glow(14), last = glow(11);
                Set<Integer> seen = new HashSet<>();
                double top = 0, bottom = 0;
                int tops = 0, bottoms = 0;
                for (Sparks.Spark s : sparks) {
                    seen.add(s.color());
                    if (s.color() == first) { top += s.vy(); tops++; }
                    if (s.color() == last) { bottom += s.vy(); bottoms++; }
                }
                check(seen.size() >= 2, pattern.key() + " " + d + " shows its colors");
                if (d == Distribution.LAYERED && !Shapes.isFlat(pattern.id())) {
                    check(tops > 0 && bottoms > 0, "all layers");
                    check(top / tops > bottom / bottoms, pattern.key() + " has its first color on top");
                }
            }
        }
        for (Distribution d : Distribution.values()) {
            check(!Sparks.of(0, new Star(0, List.of(3), List.of(5), d, Set.of()), basis, 1).isEmpty(), "one color works with " + d);
        }
        Star core = new Star(Shapes.PEONY, List.of(14, 4), List.of(), Distribution.CORE, Set.of());
        double inner = 0, outer = 0;
        int in = 0, out = 0;
        for (Sparks.Spark s : Sparks.of(Shapes.PEONY, core, basis, 5)) {
            double speed = Math.sqrt(s.vx() * s.vx() + s.vy() * s.vy() + s.vz() * s.vz());
            if (s.color() == glow(14)) { inner += speed; in++; } else { outer += speed; out++; }
        }
        check(in > 0 && inner / in < 0.6 * outer / out, "the core is smaller");
    }

    private static void preview() {
        TablePreview p = new TablePreview();
        p.tick();
        check(p.count() == 0, "nothing to show");
        List<List<Star>> stages = Collections.nCopies(3, Collections.nCopies(3,
            new Star(Shapes.CROSSETTE, List.of(1), List.of(2), Distribution.CORE, Set.of(Modifier.TRAIL, Modifier.TWINKLE))));
        p.show(new Rocket(3, stages));
        int[] outside = {0};
        int most = 0;
        for (int i = 0; i < 400; i++) {
            p.tick();
            most = Math.max(most, p.count());
            p.paint(new Recorder((x, y) -> { if (x < 10 || y < 20 || x >= 100 || y >= 98) outside[0]++; }), 10, 20, 90, 78, 0.5);
        }
        check(most > 100 && most < 6000, "largest rocket shows " + most + " sparks");
        check(outside[0] == 0, "stays in its window");
        p.show(null);
        check(p.count() == 0, "clears");
    }

    private static void fillAndPreviewDetails() {
        // The button is only offered when it will do something.
        List<Table.Item> t = empty(Table.INPUTS), inv = empty(36);
        t.set(Table.BLUEPRINT, drawn(RED));
        inv.set(0, item("skybloom:peony_pattern", 1));
        inv.set(1, item("minecraft:red_dye", 1));
        inv.set(2, item(Crafting.GUNPOWDER, 5));
        check(new TableView.State(t, inv, STARS).canFill(), "everything is there");
        Table.Settings s = WORK.fill(t, inv, STARS);
        check(s != null && !new TableView.State(t, inv, s).canFill(), "no second red dye");

        // Flight 3 for 30 sets needs more gunpowder than a slot holds.
        Rocket rocket = new Rocket(3, List.of(List.of(RED)));
        t = empty(Table.INPUTS);
        inv = empty(36);
        t.set(Table.BLUEPRINT, drawn(rocket));
        t.set(Table.STARS, star(RED, 30));
        inv.set(0, star(RED, 1));
        inv.set(1, item(Crafting.GUNPOWDER, 64));
        inv.set(2, item(Crafting.GUNPOWDER, 64));
        inv.set(3, item(Crafting.PAPER, 64));
        s = WORK.fill(t, inv, ROCKETS.press(Table.BUTTON_FLIGHT + 3));
        check(s != null && t.get(Table.GUNPOWDER).count() == 64 && t.get(Table.STARS).count() == 31, "filled as far as the slot goes");

        // Large rockets are thinned without losing a color.
        for (Distribution d : Distribution.values()) {
            Star star = new Star(Shapes.PEONY, List.of(14, 11), List.of(), d, Set.of());
            TablePreview p = new TablePreview();
            p.show(new Rocket(1, Collections.nCopies(3, Collections.nCopies(3, star))));
            p.tick();
            Set<Integer> seen = new HashSet<>();
            p.paint(new Recorder((x, y) -> {}) {
                @Override public void fill(int x, int y, int w, int h, int color) { seen.add(color & 0xffffff); }
            }, 0, 0, 90, 78, 1);
            check(d == Distribution.GRADIENT ? seen.size() > 20 : seen.contains(glow(14)) && seen.contains(glow(11)), "preview keeps both colors with " + d);
        }
    }

    /** Pops are as bright in the window as in the world when flashes are reduced: made gentler once, not twice. */
    private static void calmPops() {
        ClientSettings.use(ClientSettings.DEFAULT.withReducedFlashes(true));
        try {
            TablePreview p = new TablePreview();
            p.show(new Star(Shapes.PEONY, List.of(14), List.of(), Distribution.MIXED, Set.of(Modifier.CRACKLE)));
            Set<Integer> seen = new HashSet<>();
            for (int t = 0; t < 60; t++) {
                p.tick();
                p.paint(new Recorder((x, y) -> {}) {
                    @Override public void fill(int x, int y, int w, int h, int color) { seen.add(color & 0xffffff); }
                }, 0, 0, 90, 78, 1);
            }
            Star star = new Star(Shapes.PEONY, List.of(14), List.of(), Distribution.MIXED, Set.of(Modifier.CRACKLE));
            int world = Sparks.piece(Sparks.of(Shapes.PEONY, star, null, 1).getFirst(), new Random(1)).color();
            check(world == 0xb2a880 && seen.contains(world), "pops are " + Integer.toHexString(world) + " in the world");
        } finally {
            ClientSettings.use(ClientSettings.DEFAULT);
        }
    }

    private interface Dot { void at(int x, int y); }

    private static class Recorder implements TableView.Canvas {
        private final Dot dot;
        Recorder(Dot dot) { this.dot = dot; }
        public void fill(int x, int y, int w, int h, int color) {
            dot.at(x, y);
            dot.at(x + w - 1, y + h - 1);
        }
        public void text(TableView.Line line, int x, int y) { dot.at(x, y); }
        public void wrapped(TableView.Line line, int x, int y, int width) { dot.at(x, y); dot.at(x + width - 1, y); }
        public int width(TableView.Line line) { return 30; }
        public void batch(Runnable fills) { fills.run(); }
        public void ghost(String id, int x, int y) { dot.at(x, y); dot.at(x + 15, y + 15); }
    }

    private static void view() {
        for (Table.Tab tab : Table.Tab.values()) {
            for (int a = 0; a < Table.PLAYER + 36; a++) {
                if (a < Table.PLAYER && !Table.shown(a, tab)) continue;
                int x = TableView.slotX(a), y = TableView.slotY(a);
                check(x >= 4 && y >= 20 && x + 17 <= TableView.WIDTH - 4 && y + 17 <= TableView.HEIGHT - 4, "slot " + a + " inside");
                for (int b = 0; b < a; b++) {
                    if (b < Table.PLAYER && !Table.shown(b, tab)) continue;
                    check(Math.abs(x - TableView.slotX(b)) >= 18 || Math.abs(y - TableView.slotY(b)) >= 18, "slots " + a + " and " + b + " overlap");
                }
                Table.Settings s = new Table.Settings(tab, Distribution.MIXED, 1);
                for (int px = -1; px < 17; px++) for (int py = -1; py < 17; py++) {
                    check(TableView.buttonAt(s, x + px, y + py) < 0, "button over slot " + a);
                }
            }
            Set<Integer> buttons = new HashSet<>();
            Table.Settings s = new Table.Settings(tab, Distribution.CORE, 3);
            for (int x = 0; x < TableView.WIDTH; x++) for (int y = 0; y < TableView.HEIGHT; y++) buttons.add(TableView.buttonAt(s, x, y));
            check(buttons.size() == (tab == Table.Tab.STARS ? 12 : 7), "all buttons reachable " + buttons);
            for (List<Table.Item> t : List.of(empty(Table.INPUTS), starTable(1, 1), rocketTable(1))) {
                List<Table.Item> table = new ArrayList<>(t);
                table.set(Table.BLUEPRINT, drawn(RED));
                for (var state : List.of(new TableView.State(t, empty(36), s), new TableView.State(table, empty(36), s))) {
                    TableView.paint(new Recorder((x, y) -> check(x >= 0 && y >= 0 && x < TableView.WIDTH && y < TableView.HEIGHT, "paints inside " + x + "," + y)),
                        state, new TablePreview(), 110, 120, 0);
                    for (int slot = 0; slot < Table.PLAYER; slot++) check(!TableView.tooltip(state, slot, 0, 0).isEmpty(), "slot " + slot + " explains itself");
                    TableView.tooltip(state, -1, 110, 122);
                }
            }
        }
    }

    private static int count(List<Table.Item> items, String id) {
        return items.stream().filter(i -> i.id().equals(id)).mapToInt(Table.Item::count).sum();
    }

    /** Every item as what it was made of, in thirds of the cheapest unit so that one rocket has a whole value. */
    private static void add(Map<String, Integer> total, Table.Item item, int times) {
        if (item.isEmpty()) return;
        int n = item.count() * times;
        if (item.id().equals(Crafting.STAR_ITEM)) {
            total.merge(Crafting.GUNPOWDER, n, Integer::sum);
            Consumer<String> one = id -> total.merge(id, n, Integer::sum);
            item.star().colors().forEach(d -> one.accept(Crafting.dyeItem(d)));
            item.star().fades().forEach(d -> one.accept(Crafting.dyeItem(d)));
            for (var e : Crafting.MODIFIER_ITEMS.entrySet()) if (item.star().modifiers().contains(e.getValue())) one.accept(e.getKey());
        } else if (item.id().equals(Crafting.ROCKET_ITEM)) {
            check(n % 3 == 0, "thirds");
            total.merge(Crafting.PAPER, n / 3, Integer::sum);
            total.merge(Crafting.GUNPOWDER, n / 3 * item.rocket().flight(), Integer::sum);
            for (List<Star> stage : item.rocket().stages()) for (Star s : stage) add(total, star(s, 1), n / 3);
        } else if (item.id().equals(Table.BLUEPRINT_ITEM)) {
            total.merge(Crafting.PAPER, n, Integer::sum);
            total.merge(Table.INK_ITEM, n, Integer::sum);
        } else {
            total.merge(item.id(), n, Integer::sum);
        }
    }

    @SafeVarargs
    private static Map<String, Integer> worth(List<Table.Item>... places) {
        Map<String, Integer> total = new TreeMap<>();
        for (List<Table.Item> place : places) for (Table.Item i : place) add(total, i, 3);
        total.values().removeIf(v -> v == 0);
        return total;
    }

    /** Plays thousands of random actions; the raw materials in the world must never change. */
    private static void randomClicks(long seed) {
        Random r = new Random(seed);
        List<Table.Item> table = empty(Table.INPUTS), inv = empty(36), ground = new ArrayList<>();
        List<String> ids = List.of(Crafting.GUNPOWDER, Crafting.GUNPOWDER, Crafting.PAPER, Table.INK_ITEM, "minecraft:red_dye", "minecraft:blue_dye",
            "minecraft:diamond", "minecraft:glowstone_dust", "skybloom:willow_pattern", "skybloom:ring_pattern", "minecraft:dirt");
        for (int i = 0; i < 36; i++) if (r.nextInt(5) > 0) {
            String id = ids.get(r.nextInt(ids.size()));
            inv.set(i, item(id, 1 + r.nextInt(limit(id))));
        }
        Table.Settings s = STARS;
        Map<String, Integer> start = worth(table, inv);
        for (int step = 0; step < 120; step++) {
            int action = r.nextInt(10);
            switch (action) {
                case 0, 1, 2, 3 -> { // put something in a slot that takes it
                    int from = r.nextInt(36), to = r.nextInt(Table.INPUTS);
                    Table.Item i = inv.get(from), there = table.get(to);
                    if (Table.accepts(to, i) && there.isEmpty()) {
                        int n = 1 + r.nextInt(i.count());
                        table.set(to, STACKS.copy(i, n));
                        inv.set(from, STACKS.copy(i, i.count() - n));
                    }
                }
                case 4 -> WORK.craftAll(table, inv, s);
                case 5 -> { // take one result and drop it
                    boolean copy = r.nextBoolean();
                    Table.Item result = copy ? WORK.blueprint(table, s) : WORK.result(table, s);
                    boolean paid = WORK.pay(table, s, copy);
                    check(paid != result.isEmpty(), "a result is shown exactly when it can be paid");
                    if (paid) ground.add(result);
                }
                case 6 -> {
                    if (r.nextBoolean()) WORK.copyOne(table, inv, s);
                    Table.Settings filled = WORK.fill(table, inv, s);
                    if (filled != null) {
                        s = filled;
                        check(Table.outcome(table, s).ready(), "filled means ready");
                        check(Table.outcome(table, s).design().equals(table.get(Table.BLUEPRINT).blueprint()), "filled as drawn");
                    }
                }
                case 7 -> { // close or disconnect: everything goes back or on the ground
                    if (r.nextInt(3) == 0) for (int i = 0; i < Table.INPUTS; i++) {
                        if (!table.get(i).isEmpty() && !WORK.insert(inv, table.get(i))) ground.add(table.get(i));
                        table.set(i, EMPTY);
                    }
                }
                case 8 -> WORK.moveIn(table, inv, r.nextInt(36), s);
                default -> {
                    Table.Settings next = s.press(r.nextInt(30));
                    if (next != null) s = next;
                }
            }
            check(worth(table, inv, ground).equals(start), "seed " + seed + " step " + step + " action " + action + " changed the materials");
            for (List<Table.Item> place : List.of(table, inv)) for (Table.Item i : place) check(i.count() >= 0 && i.count() <= limit(i.id()), "stack size");
        }
    }
}
