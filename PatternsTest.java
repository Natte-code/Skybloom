import dev.skybloom.LaunchEvent;
import dev.skybloom.Patterns;
import dev.skybloom.Patterns.Pattern;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Standalone tests for Patterns (no dependencies). Explicit checks, no {@code assert}; exits 1
 * on any failure.
 */
public final class PatternsTest {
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
        }
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        test("32 patterns with ids 0..31 in order", () -> {
            require(Patterns.ALL.size() == 32 && Patterns.COUNT == 32, "count");
            for (int i = 0; i < 32; i++) {
                require(Patterns.ALL.get(i).id() == i, "id " + i);
                require(Patterns.byId(i) == Patterns.ALL.get(i), "byId " + i);
            }
        });

        test("fixed effect ids and keys", () -> {
            String[] keys = {"willow", "ring", "palm", "peony", "spiral", "saturn", "double_ring", "helix",
                "comet", "crossette", "star", "flower", "rain", "snowflake", "dandelion", "heart",
        "brocade", "jellyfish", "waterfall", "chrysanthemum", "echo", "butterfly", "crown", "vortex",
                "cube", "spruce", "moon", "lightning", "dragon", "cluster", "volcano", "bees"};
            for (int i = 0; i < 32; i++) {
                require(Patterns.byId(i).key().equals(keys[i]), "key " + i + " = " + Patterns.byId(i).key());
            }
            require(Patterns.WILLOW == LaunchEvent.WILLOW && Patterns.RING == LaunchEvent.RING
                && Patterns.PALM == LaunchEvent.PALM && Patterns.PEONY == LaunchEvent.PEONY, "matches LaunchEvent");
            require(Patterns.SPIRAL == 4 && Patterns.SATURN == 5 && Patterns.DOUBLE_RING == 6 && Patterns.HELIX == 7
                && Patterns.COMET == 8 && Patterns.CROSSETTE == 9 && Patterns.STAR == 10 && Patterns.FLOWER == 11
                && Patterns.RAIN == 12 && Patterns.SNOWFLAKE == 13 && Patterns.DANDELION == 14
                && Patterns.HEART == 15, "constants");
        });

        test("keys, item ids, clues and names are unique and well-formed", () -> {
            Set<String> keys = new HashSet<>(), items = new HashSet<>(), clues = new HashSet<>(), names = new HashSet<>();
            for (Pattern p : Patterns.ALL) {
                require(p.key().matches("[a-z]+(_[a-z]+)*"), "key " + p.key());
                require(p.itemId().equals("skybloom:" + p.key() + "_pattern"), "item " + p.itemId());
                require(p.clueItemId().matches("minecraft:[a-z_]+"), "clue " + p.clueItemId());
                require(p.translationKey().equals("item.skybloom." + p.key() + "_pattern"), "translation key");
                require(p.displayName().endsWith(" Pattern"), "name " + p.displayName());
                require(keys.add(p.key()) && items.add(p.itemId()) && clues.add(p.clueItemId())
                    && names.add(p.displayName()), "duplicate in " + p);
            }
        });

        test("clue items as decided", () -> {
            String[] clues = {"vine", "gold_nugget", "sugar_cane", "peony", "nautilus_shell", "ender_pearl", "chain",
                "twisting_vines", "fire_charge", "flint", "glow_ink_sac", "oxeye_daisy", "pointed_dripstone",
                "snowball", "dandelion", "pink_petals", "golden_carrot", "slime_ball", "kelp", "sunflower", "echo_shard", "lilac", "golden_helmet", "ender_eye",
                "glass", "spruce_sapling", "calcite", "lightning_rod", "dragon_breath", "glow_berries", "magma_block", "honey_bottle"};
            for (int i = 0; i < 32; i++) {
                require(Patterns.byId(i).clueItemId().equals("minecraft:" + clues[i]), "clue " + i);
            }
        });

        test("display names", () -> {
            require(Patterns.byId(Patterns.DOUBLE_RING).displayName().equals("Double Ring Pattern"), "double ring");
            require(Patterns.byId(Patterns.WILLOW).displayName().equals("Willow Pattern"), "willow");
        });

        test("lookup by item id", () -> {
            for (Pattern p : Patterns.ALL) {
                require(Patterns.byItemId(p.itemId()).orElseThrow() == p, "byItemId " + p.key());
            }
            require(Patterns.byItemId(null).isEmpty(), "null");
            require(Patterns.byItemId("skybloom:star").isEmpty(), "star item");
            require(Patterns.byItemId("minecraft:vine").isEmpty(), "clue item is not a pattern");
            require(Patterns.byItemId("skybloom:WILLOW_pattern").isEmpty(), "case-sensitive");
        });

        test("byId rejects out-of-range ids", () -> {
            for (int id : new int[] {-1, 32, 255, Integer.MIN_VALUE}) {
                try {
                    Patterns.byId(id);
                    throw new AssertionError("accepted " + id);
                } catch (IllegalArgumentException expected) {
                }
            }
        });

        System.out.println(executed + " tests, " + FAILED.size() + " failed");
        if (!FAILED.isEmpty()) {
            System.exit(1);
        }
    }
}
