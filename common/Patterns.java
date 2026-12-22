package dev.skybloom;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The {@value #COUNT} reusable explosion pattern items. A pattern decides a star's shape and is kept when the
 * star is crafted, so the player crafts each pattern once and reuses it.
 *
 * <p>Each pattern is crafted shapeless from paper, gunpowder and one clue item that hints at its
 * shape. The ids are the stable effect ids also used on the wire, so they never change meaning.
 * This table is deliberately independent of the shape geometry; it only names the items.
 */
public final class Patterns {
    /**
     * One pattern item.
     *
     * @param id          stable effect id, {@code 0..COUNT-1}
     * @param key         lowercase snake-case name, e.g. {@code "double_ring"}
     * @param itemId      item id, {@code "skybloom:<key>_pattern"}
     * @param clueItemId  the vanilla item that makes the recipe distinct
     * @param displayName English item name, e.g. {@code "Double Ring Pattern"}
     */
    public record Pattern(int id, String key, String itemId, String clueItemId, String displayName) {
        /** Translation key of the item, e.g. {@code "item.skybloom.double_ring_pattern"}. */
        public String translationKey() {
            return "item.skybloom." + key + "_pattern";
        }
    }

    public static final int WILLOW = 0;
    public static final int RING = 1;
    public static final int PALM = 2;
    public static final int PEONY = 3;
    public static final int SPIRAL = 4;
    public static final int SATURN = 5;
    public static final int DOUBLE_RING = 6;
    public static final int HELIX = 7;
    public static final int COMET = 8;
    public static final int CROSSETTE = 9;
    public static final int STAR = 10;
    public static final int FLOWER = 11;
    public static final int RAIN = 12;
    public static final int SNOWFLAKE = 13;
    public static final int DANDELION = 14;
    public static final int HEART = 15;
    public static final int BROCADE = 16;
    public static final int JELLYFISH = 17;
    public static final int WATERFALL = 18;
    public static final int CHRYSANTHEMUM = 19;
    public static final int ECHO = 20;
    public static final int BUTTERFLY = 21;
    public static final int CROWN = 22;
    public static final int VORTEX = 23;
    public static final int CUBE = 24;
    public static final int SPRUCE = 25;
    public static final int MOON = 26;
    public static final int LIGHTNING = 27;
    public static final int DRAGON = 28;
    public static final int CLUSTER = 29;
    public static final int VOLCANO = 30;
    public static final int BEES = 31;

    /** Every pattern, indexed by id. */
    public static final List<Pattern> ALL = List.of(
        pattern(WILLOW, "willow", "minecraft:vine"),
        pattern(RING, "ring", "minecraft:gold_nugget"),
        pattern(PALM, "palm", "minecraft:sugar_cane"),
        pattern(PEONY, "peony", "minecraft:peony"),
        pattern(SPIRAL, "spiral", "minecraft:nautilus_shell"),
        pattern(SATURN, "saturn", "minecraft:ender_pearl"),
        pattern(DOUBLE_RING, "double_ring", "minecraft:chain"),
        pattern(HELIX, "helix", "minecraft:twisting_vines"),
        pattern(COMET, "comet", "minecraft:fire_charge"),
        pattern(CROSSETTE, "crossette", "minecraft:flint"),
        pattern(STAR, "star", "minecraft:glow_ink_sac"),
        pattern(FLOWER, "flower", "minecraft:oxeye_daisy"),
        pattern(RAIN, "rain", "minecraft:pointed_dripstone"),
        pattern(SNOWFLAKE, "snowflake", "minecraft:snowball"),
        pattern(DANDELION, "dandelion", "minecraft:dandelion"),
        pattern(HEART, "heart", "minecraft:pink_petals"),
        pattern(BROCADE, "brocade", "minecraft:golden_carrot"),
        pattern(JELLYFISH, "jellyfish", "minecraft:slime_ball"),
        pattern(WATERFALL, "waterfall", "minecraft:kelp"),
        pattern(CHRYSANTHEMUM, "chrysanthemum", "minecraft:sunflower"),
        pattern(ECHO, "echo", "minecraft:echo_shard"),
        pattern(BUTTERFLY, "butterfly", "minecraft:lilac"),
        pattern(CROWN, "crown", "minecraft:golden_helmet"),
        pattern(VORTEX, "vortex", "minecraft:ender_eye"),
        pattern(CUBE, "cube", "minecraft:glass"),
        pattern(SPRUCE, "spruce", "minecraft:spruce_sapling"),
        pattern(MOON, "moon", "minecraft:calcite"),
        pattern(LIGHTNING, "lightning", "minecraft:lightning_rod"),
        pattern(DRAGON, "dragon", "minecraft:dragon_breath"),
        pattern(CLUSTER, "cluster", "minecraft:glow_berries"),
        pattern(VOLCANO, "volcano", "minecraft:magma_block"),
        pattern(BEES, "bees", "minecraft:honey_bottle"));

    public static final int COUNT = 32;

    /**
     * Makes stars that write its own name in the sky; the player names it in an anvil. Not one of
     * the {@value #COUNT} to collect.
     */
    public static final Pattern LETTERS = pattern(Shapes.LETTERS, "letters", "minecraft:feather");
    /** The same in thick, hollow letters. */
    public static final Pattern OUTLINE_LETTERS = pattern(Shapes.OUTLINE_LETTERS, "outline_letters", "minecraft:ink_sac");
    public static final List<Pattern> WORDS = List.of(LETTERS, OUTLINE_LETTERS);
    /** The player draws on it. */
    public static final Pattern DRAWING = pattern(Shapes.DRAWING, "drawing", "minecraft:painting");
    /** Every pattern that is not among those to collect. */
    public static final List<Pattern> OWN = List.of(LETTERS, OUTLINE_LETTERS, DRAWING);

    private static final Map<String, Pattern> BY_ITEM = new HashMap<>();

    static {
        for (Pattern p : OWN) BY_ITEM.put(p.itemId(), p);
        for (int i = 0; i < ALL.size(); i++) {
            Pattern p = ALL.get(i);
            if (p.id() != i) {
                throw new ExceptionInInitializerError("pattern " + p.key() + " is out of id order");
            }
            if (BY_ITEM.put(p.itemId(), p) != null) {
                throw new ExceptionInInitializerError("duplicate pattern item " + p.itemId());
            }
        }
    }

    private Patterns() {
    }

    /** @throws IllegalArgumentException for an id outside {@code 0..COUNT-1} that is not a {@linkplain Shapes#isWord word} */
    public static Pattern byId(int id) {
        if (Shapes.isWord(id)) return OWN.get(id - Shapes.LETTERS);
        if (id < 0 || id >= ALL.size()) {
            throw new IllegalArgumentException("pattern id must be 0.." + (ALL.size() - 1) + ", got " + id);
        }
        return ALL.get(id);
    }

    /** The pattern with this item id, or empty for any other item (including null). */
    public static Optional<Pattern> byItemId(String itemId) {
        return Optional.ofNullable(itemId == null ? null : BY_ITEM.get(itemId));
    }

    private static Pattern pattern(int id, String key, String clue) {
        StringBuilder name = new StringBuilder();
        for (String word : key.split("_")) {
            name.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1)).append(' ');
        }
        name.append("Pattern");
        return new Pattern(id, key, "skybloom:" + key + "_pattern", clue, name.toString());
    }
}
