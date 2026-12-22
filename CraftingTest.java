import dev.skybloom.Crafting;
import dev.skybloom.Crafting.Slot;
import dev.skybloom.Distribution;
import dev.skybloom.Modifier;
import dev.skybloom.Patterns;
import dev.skybloom.Rocket;
import dev.skybloom.Star;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

/**
 * Standalone tests for Crafting (no dependencies). Explicit checks, no {@code assert}; exits 1 on
 * any failure.
 */
public final class CraftingTest {
    private interface Body { void run() throws Exception; }

    private static final List<String> FAILED = new ArrayList<>();
    private static int executed;

    private static void test(String name, Body body) {
        executed++;
        try {
            body.run();
            System.out.println("PASS  " + name);
        } catch (Throwable t) {
            FAILED.add(name);
            System.out.println("FAIL  " + name + "\n      " + t);
            if (!(t instanceof AssertionError)) t.printStackTrace(System.out);
        }
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    static final String GP = "minecraft:gunpowder";
    static final String PAPER = "minecraft:paper";
    static final String DIAMOND = "minecraft:diamond";
    static final String GLOW = "minecraft:glowstone_dust";
    static final String RED = "minecraft:red_dye";
    static final String BLUE = "minecraft:blue_dye";
    static final String WHITE = "minecraft:white_dye";
    static final String YELLOW = "minecraft:yellow_dye";
    static final String ORANGE = "minecraft:orange_dye";
    static final String PEONY = Patterns.byId(Patterns.PEONY).itemId();
    static final String RING = Patterns.byId(Patterns.RING).itemId();

    /** A 3x3 grid; each argument is an item id, a Slot, a Star or null. */
    static List<Slot> grid(Object... items) {
        return gridOf(9, items);
    }

    static List<Slot> grid2(Object... items) {
        return gridOf(4, items);
    }

    static List<Slot> gridOf(int size, Object... items) {
        require(items.length <= size, "too many items for grid");
        List<Slot> g = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            Object o = i < items.length ? items[i] : null;
            g.add(o == null ? null : o instanceof Slot s ? s : o instanceof Star st ? Slot.star(st) : Slot.of((String) o));
        }
        return g;
    }

    static Star star(int shape, List<Integer> colors, List<Integer> fades, Set<Modifier> mods) {
        return new Star(shape, colors, fades, Distribution.MIXED, mods);
    }

    static final Star A = star(Patterns.PEONY, List.of(14), List.of(), Set.of());
    static final Star B = new Star(Patterns.RING, List.of(0, 11), List.of(4), Distribution.GRADIENT, Set.of(Modifier.TRAIL));
    static final Star C = star(Patterns.WILLOW, List.of(4, 1), List.of(14), Set.of(Modifier.TWINKLE));

    static void none(String what, Optional<?> result) {
        require(result.isEmpty(), what + ": expected no match but got " + result);
    }

    public static void main(String[] args) {
        // ---- star ------------------------------------------------------------------------
        test("star: minimal 3x3", () -> {
            Star s = Crafting.star(grid(PEONY, GP, RED)).orElseThrow();
            require(s.equals(star(Patterns.PEONY, List.of(14), List.of(), Set.of())), "got " + s);
            require(s.distribution() == Distribution.MIXED && s.fades().isEmpty(), "mixed, no fades");
        });

        test("star: colors in reading order, repeats allowed, positions free", () -> {
            Star s = Crafting.star(grid(null, BLUE, null, GP, null, RED, BLUE, null, PEONY)).orElseThrow();
            require(s.colors().equals(List.of(11, 14, 11)), "colors " + s.colors());
            Star t = Crafting.star(grid(RED, null, BLUE, null, PEONY, null, GP, null, null)).orElseThrow();
            require(t.colors().equals(List.of(14, 11)), "order " + t.colors());
        });

        test("star: 4 colors and both modifiers fill 9 slots", () -> {
            Star s = Crafting.star(grid(WHITE, DIAMOND, YELLOW, GP, PEONY, ORANGE, GLOW, RED, null)).orElseThrow();
            require(s.colors().equals(List.of(0, 4, 1, 14)), "colors " + s.colors());
            require(s.modifiers().equals(EnumSet.of(Modifier.TRAIL, Modifier.TWINKLE)), "mods " + s.modifiers());
        });

        test("star: single modifiers", () -> {
            require(Crafting.star(grid(PEONY, GP, RED, DIAMOND)).orElseThrow().modifiers().equals(Set.of(Modifier.TRAIL)), "trail");
            require(Crafting.star(grid(GLOW, PEONY, GP, RED)).orElseThrow().modifiers().equals(Set.of(Modifier.TWINKLE)), "twinkle");
        });

        test("star: 2x2 inventory grid", () -> {
            Star s = Crafting.star(grid2(RED, PEONY, GP, BLUE)).orElseThrow();
            require(s.colors().equals(List.of(14, 11)) && s.shape() == Patterns.PEONY, "2x2 " + s);
            require(Crafting.keptSlot(grid2(RED, PEONY, GP, BLUE)) == 1, "kept slot in 2x2");
        });

        test("star: every pattern with a supported shape, others no match", () -> {
            int made = 0;
            for (Patterns.Pattern p : Patterns.ALL) {
                Optional<Star> s = Crafting.star(grid(p.itemId(), GP, RED));
                if (Star.isKnownShape(p.id())) {
                    require(s.orElseThrow().shape() == p.id(), "shape of " + p.key());
                    made++;
                } else {
                    none("unsupported shape " + p.key(), s);
                }
            }
            require(made == Patterns.COUNT, "every pattern must craft a star");
            System.out.println("      " + made + " of " + Patterns.COUNT + " patterns make stars with the current Star rules");
        });

        test("star: all 16 dyes by item id", () -> {
            for (int i = 0; i < 16; i++) {
                Star s = Crafting.star(grid(PEONY, GP, Crafting.dyeItem(i))).orElseThrow();
                require(s.colors().equals(List.of(i)), "dye " + i);
            }
            String[] names = {"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
                "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"};
            for (int i = 0; i < 16; i++) {
                require(Crafting.dyeId("minecraft:" + names[i] + "_dye") == i, "dyeId " + names[i]);
                require(Crafting.dyeItem(i).equals("minecraft:" + names[i] + "_dye"), "dyeItem " + i);
            }
            require(Crafting.dyeId("minecraft:light_blue_dye") == 3, "light blue is 3");
            require(Crafting.dyeId(null) == -1 && Crafting.dyeId("minecraft:dye") == -1
                && Crafting.dyeId("red_dye") == -1 && Crafting.dyeId("minecraft:ink_sac") == -1, "non-dyes");
        });

        test("star: empty slot spellings", () -> {
            List<Slot> g = new ArrayList<>(grid(PEONY, GP, RED));
            g.set(3, Slot.of("minecraft:air"));
            g.set(4, Slot.of(""));
            g.set(5, Slot.of(null));
            require(Crafting.star(g).isPresent(), "air, empty and null ids are empty");
        });

        test("star: rejects", () -> {
            none("empty grid", Crafting.star(grid()));
            none("null grid", Crafting.star(null));
            none("no pattern", Crafting.star(grid(GP, RED)));
            none("no gunpowder", Crafting.star(grid(PEONY, RED)));
            none("two gunpowder", Crafting.star(grid(PEONY, GP, GP, RED)));
            none("no dye", Crafting.star(grid(PEONY, GP)));
            none("no dye with modifier", Crafting.star(grid(PEONY, GP, DIAMOND)));
            none("five dyes", Crafting.star(grid(PEONY, GP, RED, RED, RED, RED, RED)));
            none("two patterns", Crafting.star(grid(PEONY, RING, GP, RED)));
            none("same pattern twice", Crafting.star(grid(PEONY, PEONY, GP, RED)));
            none("duplicate diamond", Crafting.star(grid(PEONY, GP, RED, DIAMOND, DIAMOND)));
            none("duplicate glowstone", Crafting.star(grid(PEONY, GP, RED, GLOW, GLOW)));
            none("unknown item", Crafting.star(grid(PEONY, GP, RED, "minecraft:stick")));
            none("vanilla shape item", Crafting.star(grid(PEONY, GP, RED, "minecraft:feather")));
            none("paper", Crafting.star(grid(PEONY, GP, RED, PAPER)));
            none("skybloom star", Crafting.star(grid(PEONY, GP, RED, A)));
            none("clue item instead of pattern", Crafting.star(grid("minecraft:peony", GP, RED)));
            none("unknown skybloom item", Crafting.star(grid("skybloom:banana_pattern", GP, RED)));
            none("vanilla firework star recipe", Crafting.star(grid(GP, RED, "minecraft:fire_charge")));
        });

        test("star: remainders keep only the pattern", () -> {
            List<Slot> g = grid(RED, GP, null, null, null, null, DIAMOND, null, PEONY);
            List<Slot> r = Crafting.remainders(g);
            require(r.size() == 9, "size");
            for (int i = 0; i < 9; i++) {
                require(i == 8 ? Slot.of(PEONY).equals(r.get(i)) : r.get(i) == null, "slot " + i + " = " + r.get(i));
            }
            require(Crafting.keptSlot(g) == 8, "kept slot");
        });

        test("remainders: nothing kept for other recipes or no match", () -> {
            for (List<Slot> g : List.of(grid(PAPER, GP, A), grid(A, RED), grid(PEONY, GP), grid())) {
                require(Crafting.remainders(g).stream().allMatch(s -> s == null) && Crafting.remainders(g).size() == 9, "all null");
                require(Crafting.keptSlot(g) == -1, "no kept slot");
            }
            require(Crafting.remainders(null).isEmpty() && Crafting.keptSlot(null) == -1, "null grid");
        });

        // ---- fade ------------------------------------------------------------------------
        test("fade: adds fades in reading order", () -> {
            Star s = Crafting.fade(grid(RED, A, null, YELLOW)).orElseThrow();
            require(s.fades().equals(List.of(14, 4)), "fades " + s.fades());
            require(s.shape() == A.shape() && s.colors().equals(A.colors()) && s.distribution() == A.distribution()
                && s.modifiers().equals(A.modifiers()), "rest kept");
        });

        test("fade: replaces existing fades, keeps distribution and modifiers", () -> {
            Star s = Crafting.fade(grid(B, WHITE, WHITE, BLUE, RED)).orElseThrow();
            require(s.fades().equals(List.of(0, 0, 11, 14)), "fades " + s.fades());
            require(s.distribution() == Distribution.GRADIENT && s.modifiers().equals(Set.of(Modifier.TRAIL))
                && s.colors().equals(List.of(0, 11)) && s.shape() == Patterns.RING, "rest kept " + s);
        });

        test("fade: 2x2 grid", () -> {
            require(Crafting.fade(grid2(null, RED, null, C)).orElseThrow().fades().equals(List.of(14)), "2x2");
        });

        test("fade: rejects", () -> {
            none("star alone", Crafting.fade(grid(A)));
            none("dyes alone", Crafting.fade(grid(RED, BLUE)));
            none("five dyes", Crafting.fade(grid(A, RED, RED, RED, RED, RED)));
            none("two stars", Crafting.fade(grid(A, B, RED)));
            none("extra gunpowder", Crafting.fade(grid(A, RED, GP)));
            none("extra diamond", Crafting.fade(grid(A, RED, DIAMOND)));
            none("star without data", Crafting.fade(grid(Slot.of(Crafting.STAR_ITEM), RED)));
            none("corrupt star", Crafting.fade(grid(new Slot(Crafting.STAR_ITEM, new byte[] {99}), RED)));
            none("vanilla firework star", Crafting.fade(grid("minecraft:firework_star", RED)));
            none("pattern instead of star", Crafting.fade(grid(PEONY, RED)));
            none("null grid", Crafting.fade(null));
        });

        // ---- rocket ----------------------------------------------------------------------
        test("rocket: flight from gunpowder, stars in reading order, one stage", () -> {
            for (int flight = 1; flight <= 3; flight++) {
                List<Object> items = new ArrayList<>(List.of(PAPER, C, B));
                for (int i = 0; i < flight; i++) items.add(GP);
                items.add(A);
                Rocket r = Crafting.rocket(grid(items.toArray())).orElseThrow();
                require(r.flight() == flight, "flight " + r.flight());
                require(r.equals(Rocket.single(flight, List.of(C, B, A))), "rocket " + r);
                require(r.stages().size() == 1 && r.totalStars() == 3, "one stage of three");
            }
            require(Crafting.ROCKETS_PER_CRAFT == 3, "three per craft");
        });

        test("rocket: one star, 2x2, scattered and identical stars", () -> {
            require(Crafting.rocket(grid2(GP, null, A, PAPER)).orElseThrow().equals(Rocket.single(1, List.of(A))), "2x2");
            Rocket r = Crafting.rocket(grid(null, A, null, null, PAPER, null, GP, null, A)).orElseThrow();
            require(r.equals(Rocket.single(1, List.of(A, A))), "scattered " + r);
        });

        test("rocket: rejects", () -> {
            none("paper and gunpowder only (vanilla recipe)", Crafting.rocket(grid(PAPER, GP)));
            none("paper and three gunpowder only", Crafting.rocket(grid(PAPER, GP, GP, GP)));
            none("no paper", Crafting.rocket(grid(GP, A)));
            none("two paper", Crafting.rocket(grid(PAPER, PAPER, GP, A)));
            none("no gunpowder", Crafting.rocket(grid(PAPER, A)));
            none("four gunpowder", Crafting.rocket(grid(PAPER, GP, GP, GP, GP, A)));
            none("four stars", Crafting.rocket(grid(PAPER, GP, A, A, A, A)));
            none("vanilla firework star", Crafting.rocket(grid(PAPER, GP, "minecraft:firework_star")));
            none("mixed star kinds", Crafting.rocket(grid(PAPER, GP, A, "minecraft:firework_star")));
            none("dye", Crafting.rocket(grid(PAPER, GP, A, RED)));
            none("pattern", Crafting.rocket(grid(PAPER, GP, A, PEONY)));
            none("star without data", Crafting.rocket(grid(PAPER, GP, Slot.of(Crafting.STAR_ITEM))));
            none("one corrupt star among good ones", Crafting.rocket(grid(PAPER, GP, A,
                new Slot(Crafting.STAR_ITEM, new byte[] {3, 1, 14, 0, 0, 0, 0, 0}))));
            none("null grid", Crafting.rocket(null));
            none("empty grid", Crafting.rocket(grid()));
        });

        test("recipes do not overlap", () -> {
            List<List<Slot>> grids = List.of(grid(PEONY, GP, RED), grid(A, RED), grid(PAPER, GP, A), grid(PEONY, GP, RED, DIAMOND));
            for (List<Slot> g : grids) {
                int n = (Crafting.star(g).isPresent() ? 1 : 0) + (Crafting.fade(g).isPresent() ? 1 : 0)
                    + (Crafting.rocket(g).isPresent() ? 1 : 0);
                require(n == 1, "exactly one recipe matches " + g);
            }
        });

        // ---- data ------------------------------------------------------------------------
        test("star data round-trips and rejects trailing bytes", () -> {
            for (Star s : List.of(A, B, C)) {
                byte[] data = Crafting.encodeStar(s);
                require(Crafting.decodeStar(data).orElseThrow().equals(s), "round trip");
                require(Crafting.decodeStar(Arrays.copyOf(data, data.length + 1)).isEmpty(), "trailing byte");
                require(Crafting.decodeStar(Arrays.copyOf(data, data.length - 1)).isEmpty(), "truncated");
            }
            require(Crafting.decodeStar(null).isEmpty() && Crafting.decodeStar(new byte[0]).isEmpty(), "null/empty");
            require(Crafting.decodeStar(new byte[64]).isEmpty(), "too long");
        });

        test("slot copies its data", () -> {
            byte[] data = Crafting.encodeStar(A);
            Slot s = new Slot(Crafting.STAR_ITEM, data);
            data[0] = 99;
            require(Crafting.decodeStar(s.skybloomData()).orElseThrow().equals(A), "copied in");
            s.skybloomData()[0] = 99;
            require(Crafting.fade(grid(s, RED)).isPresent(), "copied out");
            require(s.equals(Slot.star(A)) && s.hashCode() == Slot.star(A).hashCode(), "value equality");
        });

        test("fuzz: random data and grids never throw", () -> {
            Random r = new Random(7);
            String[] pool = {null, "minecraft:air", PAPER, GP, RED, BLUE, DIAMOND, GLOW, PEONY, RING,
                Crafting.STAR_ITEM, Crafting.STAR_ITEM, "minecraft:stick", Patterns.byId(15).itemId()};
            int stars = 0, fades = 0, rockets = 0;
            for (int i = 0; i < 50_000; i++) {
                List<Slot> g = new ArrayList<>();
                int size = r.nextBoolean() ? 4 : 9;
                for (int j = 0; j < size; j++) {
                    String item = pool[r.nextInt(pool.length)];
                    byte[] data = null;
                    if (Crafting.STAR_ITEM.equals(item)) {
                        if (r.nextInt(3) == 0) {
                            data = new byte[r.nextInt(16)];
                            r.nextBytes(data);
                        } else {
                            data = Crafting.encodeStar(List.of(A, B, C).get(r.nextInt(3)));
                            if (r.nextBoolean()) data[r.nextInt(data.length)] = (byte) r.nextInt(256);
                        }
                    } else if (r.nextInt(10) == 0) {
                        data = new byte[] {1, 2, 3};
                    }
                    g.add(r.nextInt(5) == 0 ? null : new Slot(item, data));
                }
                Optional<Star> s = Crafting.star(g);
                Optional<Star> f = Crafting.fade(g);
                Optional<Rocket> k = Crafting.rocket(g);
                List<Slot> rem = Crafting.remainders(g);
                require(rem.size() == size, "remainder size");
                require(s.isPresent() == (Crafting.keptSlot(g) >= 0), "kept slot iff star");
                if (k.isPresent()) Rocket.decode(k.get().encode());
                stars += s.isPresent() ? 1 : 0;
                fades += f.isPresent() ? 1 : 0;
                rockets += k.isPresent() ? 1 : 0;
                require((s.isPresent() ? 1 : 0) + (f.isPresent() ? 1 : 0) + (k.isPresent() ? 1 : 0) <= 1, "overlap " + g);
            }
            System.out.println("      fuzz matched " + stars + " stars, " + fades + " fades, " + rockets + " rockets");
        });

        System.out.println(executed + " tests, " + FAILED.size() + " failed");
        if (!FAILED.isEmpty()) {
            System.exit(1);
        }
    }
}
