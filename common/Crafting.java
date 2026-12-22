package dev.skybloom;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Loader-independent logic of the crafting-table recipes: pattern + dyes into a star, star + dyes
 * into a faded star, and paper + gunpowder + stars into rockets. Each loader wraps these methods
 * in its own special recipe class; the Pyrotechnic Table later produces the same {@link Star} and
 * {@link Rocket} data with more options.
 *
 * <p>A grid is the crafting slots in reading order (left to right, top to bottom), 4 for the
 * inventory grid or 9 for the crafting table. An empty slot is {@code null}, an item id of
 * {@code null}, {@code ""} or {@code "minecraft:air"}. Every slot holds one item as far as a
 * recipe is concerned; stack sizes do not matter.
 *
 * <p>The match methods never throw for any grid: corrupt or unknown item data, null lists and
 * designs the current {@link Star} rules reject all simply mean "no match".
 */
public final class Crafting {
    public static final String STAR_ITEM = "skybloom:star";
    public static final String ROCKET_ITEM = "skybloom:rocket";
    public static final String PAPER = "minecraft:paper";
    public static final String GUNPOWDER = "minecraft:gunpowder";
    /** Rockets made by one craft, as in vanilla. */
    public static final int ROCKETS_PER_CRAFT = 3;
    /** Stars one crafting-table rocket can carry; they all burst together in one stage. */
    public static final int MAX_ROCKET_STARS = Rocket.MAX_STARS_PER_STAGE;

    /** The crafting-table modifier items. In the order of the ids; a star holds at most three. */
    public static final Map<String, Modifier> MODIFIER_ITEMS = modifierItems();

    private static Map<String, Modifier> modifierItems() {
        Map<String, Modifier> items = new java.util.LinkedHashMap<>();
        items.put("minecraft:diamond", Modifier.TRAIL);
        items.put("minecraft:glowstone_dust", Modifier.TWINKLE);
        for (var spec : ModifierCatalog.entries()) items.put(spec.ingredient(), Modifier.valueOf(spec.key().toUpperCase(java.util.Locale.ROOT)));
        return Collections.unmodifiableMap(items);
    }

    private static final Map<String, Integer> DYE_ITEMS = new HashMap<>();

    static {
        for (int i = 0; i < Dyes.COUNT; i++) {
            DYE_ITEMS.put(dyeItem(i), i);
        }
    }

    /**
     * One crafting slot.
     *
     * @param itemId        namespaced item id, or null/{@code ""}/{@code "minecraft:air"} for empty
     * @param skybloomData  the encoded {@link Star} of a {@value #STAR_ITEM} item (see
     *                      {@link #encodeStar}), or the text of a letters pattern; null for every
     *                      other item. Copied on the way in
     *                      and out, so callers may reuse their arrays.
     */
    public record Slot(String itemId, byte[] skybloomData) {
        public Slot {
            skybloomData = skybloomData == null ? null : skybloomData.clone();
        }

        @Override
        public byte[] skybloomData() {
            return skybloomData == null ? null : skybloomData.clone();
        }

        /** A slot holding a plain item with no Skybloom data. */
        public static Slot of(String itemId) {
            return new Slot(itemId, null);
        }

        /** A {@value #STAR_ITEM} slot carrying this star. */
        public static Slot star(Star star) {
            return new Slot(STAR_ITEM, encodeStar(star));
        }

        /** One of {@link Patterns#WORDS} with this name. */
        public static Slot letters(String itemId, String name) {
            return new Slot(itemId, Letters.clean(name).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }

        /** A drawing pattern with this on it. */
        public static Slot drawing(String drawing) {
            return new Slot(Patterns.DRAWING.itemId(), drawing.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }

        private String text() {
            return skybloomData == null || Patterns.OWN.stream().noneMatch(p -> p.itemId().equals(itemId)) ? ""
                : new String(skybloomData, java.nio.charset.StandardCharsets.UTF_8);
        }

        public boolean isEmpty() {
            return itemId == null || itemId.isEmpty() || itemId.equals("minecraft:air");
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Slot s && java.util.Objects.equals(itemId, s.itemId)
                && Arrays.equals(skybloomData, s.skybloomData);
        }

        @Override
        public int hashCode() {
            return 31 * java.util.Objects.hashCode(itemId) + Arrays.hashCode(skybloomData);
        }

        @Override
        public String toString() {
            return "Slot[" + itemId + (skybloomData == null ? "" : ", " + Arrays.toString(skybloomData)) + "]";
        }
    }

    private Crafting() {
    }

    /** Item id of a dye, e.g. {@code dyeItem(3)} is {@code "minecraft:light_blue_dye"}. */
    public static String dyeItem(int dye) {
        return "minecraft:" + Dyes.name(dye) + "_dye";
    }

    /** Dye id {@code 0..15} of a dye item, or -1 for any other item (including null). */
    public static int dyeId(String itemId) {
        Integer id = itemId == null ? null : DYE_ITEMS.get(itemId);
        return id == null ? -1 : id;
    }

    /** The bytes a {@value #STAR_ITEM} item stores for this star. */
    public static byte[] encodeStar(Star star) {
        ByteBuffer out = ByteBuffer.allocate(star.encodedSize());
        star.encode(out);
        return out.array();
    }

    /**
     * The star stored in a {@value #STAR_ITEM} item, or empty if the data is null, malformed or
     * has trailing bytes. Never throws.
     */
    public static Optional<Star> decodeStar(byte[] data) {
        if (data == null || data.length > Star.MAX_ENCODED_SIZE) {
            return Optional.empty();
        }
        try {
            ByteBuffer in = ByteBuffer.wrap(data);
            Star star = Star.decode(in);
            return in.hasRemaining() ? Optional.empty() : Optional.of(star);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    /**
     * Star recipe: exactly one pattern item, exactly one gunpowder, 1 to {@value Star#MAX_COLORS}
     * dyes (the base colors, in reading order, repeats allowed) and up to
     * {@value Star#MAX_MODIFIERS} distinct modifier items from {@link #MODIFIER_ITEMS} that do something to its shape. Nothing
     * else may be in the grid. The star has the pattern's shape, no fades and
     * {@link Distribution#MIXED}; fades and other distributions come from the fade recipe and
     * the Pyrotechnic Table. The pattern stays in the grid, see {@link #remainders}.
     *
     * <p>Also empty for a letters pattern that nobody has named. A drawing pattern takes no dyes,
     * since the drawing has its own colors, and gives nothing while it is empty.
     */
    public static Optional<Star> star(List<Slot> grid) {
        return matchStar(grid).map(StarMatch::star);
    }

    /**
     * What stays in each grid slot after the star recipe is crafted: a list as long as the grid
     * with the pattern item (one, without data) in the pattern's slot and null everywhere else.
     * Returns a list of nulls when the grid is not a star recipe, so the fade and rocket recipes
     * can use this too: they keep nothing. A loader's {@code getRemainingItems} copies the
     * pattern's own stack (count 1) into that slot.
     */
    public static List<Slot> remainders(List<Slot> grid) {
        int size = grid == null ? 0 : grid.size();
        List<Slot> out = new ArrayList<>(Collections.nCopies(size, (Slot) null));
        matchStar(grid).ifPresent(m -> out.set(m.patternSlot, Slot.of(grid.get(m.patternSlot).itemId())));
        return out;
    }

    /** Index of the slot whose item stays after the star recipe, or -1 if the grid is not one. */
    public static int keptSlot(List<Slot> grid) {
        return matchStar(grid).map(m -> m.patternSlot).orElse(-1);
    }

    private record StarMatch(Star star, int patternSlot) {
    }

    private static Optional<StarMatch> matchStar(List<Slot> grid) {
        if (grid == null) {
            return Optional.empty();
        }
        int patternSlot = -1;
        Patterns.Pattern pattern = null;
        int gunpowder = 0;
        List<Integer> colors = new ArrayList<>();
        Set<Modifier> modifiers = EnumSet.noneOf(Modifier.class);
        for (int i = 0; i < grid.size(); i++) {
            Slot slot = grid.get(i);
            if (slot == null || slot.isEmpty()) {
                continue;
            }
            String item = slot.itemId();
            Optional<Patterns.Pattern> p = Patterns.byItemId(item);
            if (p.isPresent()) {
                if (pattern != null) return Optional.empty();
                pattern = p.get();
                patternSlot = i;
            } else if (item.equals(GUNPOWDER)) {
                if (++gunpowder > 1) return Optional.empty();
            } else if (dyeId(item) >= 0) {
                if (colors.size() == Star.MAX_COLORS) return Optional.empty();
                colors.add(dyeId(item));
            } else if (MODIFIER_ITEMS.containsKey(item)) {
                if (!modifiers.add(MODIFIER_ITEMS.get(item)) || !Modifier.compatible(modifiers)) {
                    return Optional.empty();
                }
            } else {
                return Optional.empty();
            }
        }
        if (pattern == null || gunpowder != 1 || !ModifierCatalog.fit(modifiers, pattern.id())) {
            return Optional.empty();
        }
        if (pattern == Patterns.DRAWING) {
            // It has its own colors; a dye would be used up for nothing.
            if (!colors.isEmpty()) return Optional.empty();
            colors = Drawing.colors(grid.get(patternSlot).text());
        }
        if (colors.isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.of(new StarMatch(
                new Star(pattern.id(), colors, List.of(), Distribution.MIXED, modifiers, grid.get(patternSlot).text()), patternSlot));
        } catch (IllegalArgumentException e) { // a letters pattern without a name
            return Optional.empty();
        }
    }

    /**
     * Fade recipe, like vanilla's firework star fade: exactly one {@value #STAR_ITEM} with valid
     * data and 1 to {@value Star#MAX_FADES} dyes (in reading order, repeats allowed), nothing
     * else. The result is the same star with exactly those fades, replacing any it had.
     */
    public static Optional<Star> fade(List<Slot> grid) {
        if (grid == null) {
            return Optional.empty();
        }
        Star star = null;
        List<Integer> fades = new ArrayList<>();
        for (Slot slot : grid) {
            if (slot == null || slot.isEmpty()) {
                continue;
            }
            String item = slot.itemId();
            if (item.equals(STAR_ITEM)) {
                if (star != null) return Optional.empty();
                Optional<Star> s = decodeStar(slot.skybloomData);
                if (s.isEmpty()) return Optional.empty();
                star = s.get();
            } else if (dyeId(item) >= 0) {
                if (fades.size() == Star.MAX_FADES) return Optional.empty();
                fades.add(dyeId(item));
            } else {
                return Optional.empty();
            }
        }
        if (star == null || fades.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Star(star.shape(), star.colors(), fades, star.distribution(), star.modifiers(), star.text()));
    }

    /**
     * Rocket recipe: exactly one paper, 1 to {@value Rocket#MAX_FLIGHT} gunpowder (the flight
     * duration) and 1 to {@value #MAX_ROCKET_STARS} {@value #STAR_ITEM} items with valid data,
     * nothing else. Makes {@value #ROCKETS_PER_CRAFT} rockets of
     * {@code Rocket.single(gunpowder, stars)} with the stars in reading order.
     *
     * <p>At least one Skybloom star is required: paper and gunpowder alone is vanilla's firework
     * rocket recipe, and both recipes matching the same grid would make the result depend on
     * recipe order and could take plain rockets for elytra away from players.
     */
    public static Optional<Rocket> rocket(List<Slot> grid) {
        if (grid == null) {
            return Optional.empty();
        }
        int paper = 0;
        int gunpowder = 0;
        List<Star> stars = new ArrayList<>();
        for (Slot slot : grid) {
            if (slot == null || slot.isEmpty()) {
                continue;
            }
            String item = slot.itemId();
            if (item.equals(PAPER)) {
                if (++paper > 1) return Optional.empty();
            } else if (item.equals(GUNPOWDER)) {
                if (++gunpowder > Rocket.MAX_FLIGHT) return Optional.empty();
            } else if (item.equals(STAR_ITEM)) {
                if (stars.size() == MAX_ROCKET_STARS) return Optional.empty();
                Optional<Star> s = decodeStar(slot.skybloomData);
                if (s.isEmpty()) return Optional.empty();
                stars.add(s.get());
            } else {
                return Optional.empty();
            }
        }
        if (paper != 1 || gunpowder < Rocket.MIN_FLIGHT || stars.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(Rocket.single(gunpowder, stars));
    }
}
