import dev.skybloom.Modifier;
import dev.skybloom.ModifierCatalog;
import dev.skybloom.ModifierCatalog.EffectParameters;
import dev.skybloom.ModifierCatalog.ModifierSpec;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Standalone tests for the modifier integration handoff. */
public final class ModifierCatalogTest {
    private static final List<String> FAILED = new ArrayList<>();
    private static int executed;

    private interface Body {
        void run() throws Exception;
    }

    public static void main(String[] args) {
        test("existing wire ids remain unchanged", ModifierCatalogTest::legacyIds);
        test("modifier definitions and labels", ModifierCatalogTest::catalogEntries);
        test("catalog views and compatibility metadata are immutable", ModifierCatalogTest::immutableMetadata);
        test("known modifier combinations and three-slot limit", ModifierCatalogTest::compatibility);
        test("unknown modifier keys are rejected", ModifierCatalogTest::unknownKeys);
        test("amethyst chime parameters are deterministic and bounded", ModifierCatalogTest::amethystParameters);
        test("gold glitter parameters are deterministic and bounded", ModifierCatalogTest::glitterParameters);
        test("honeycomb persistence parameters are deterministic and bounded", ModifierCatalogTest::honeycombParameters);
        test("phantom slow-fall parameters are deterministic and bounded", ModifierCatalogTest::phantomParameters);
        test("effect parameter record rejects unbounded values", ModifierCatalogTest::parameterValidation);

        System.out.println();
        if (FAILED.isEmpty()) {
            System.out.println("All " + executed + " tests passed.");
        } else {
            System.out.println(FAILED.size() + " of " + executed + " tests FAILED: " + FAILED);
            System.exit(1);
        }
    }

    private static void test(String name, Body body) {
        executed++;
        try {
            body.run();
            System.out.println("PASS  " + name);
        } catch (Throwable failure) {
            FAILED.add(name);
            System.out.println("FAIL  " + name + "\n      " + failure);
            if (!(failure instanceof AssertionError)) {
                failure.printStackTrace(System.out);
            }
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void legacyIds() {
        require(Modifier.TRAIL.id() == 0, "TRAIL id changed");
        require(Modifier.TWINKLE.id() == 1, "TWINKLE id changed");
    }

    private static void catalogEntries() {
        List<ModifierSpec> entries = ModifierCatalog.entries();
        require(entries.size() == Modifier.values().length - 2, "every modifier but vanilla's two has an entry");
        Set<String> keys = new HashSet<>();
        Set<String> ingredients = new HashSet<>();
        for (ModifierSpec spec : entries) {
            require(keys.add(spec.key()), "duplicate key " + spec.key());
            require(ingredients.add(spec.ingredient()), "duplicate ingredient " + spec.ingredient());
            require(spec.ingredient().startsWith("minecraft:"), "non-vanilla ingredient " + spec.ingredient());
            require(!spec.label().isBlank(), "missing label for " + spec.key());
            require(ModifierCatalog.find(spec.key()).orElseThrow().equals(spec),
                "key lookup failed for " + spec.key());
        }
        // The names are in saved items and the numbers in packets; neither may ever change.
        List<String> all = List.of("trail", "twinkle", "amethyst_chime", "gold_glitter", "honeycomb_persistence", "phantom_slow_fall",
            "small", "large", "giant", "delayed", "double_burst", "strobe", "crackle", "color_shift", "heavy", "rising", "wind", "spin",
            "swarm", "piece_by_piece", "wave", "hold", "scatter", "silent", "whistle", "thunder");
        for (int id = 0; id < all.size(); id++) require(Modifier.byId(id).key().equals(all.get(id)), "id " + id + " changed");
        require(entries.stream().map(ModifierSpec::key).toList().equals(all.subList(2, all.size())), "catalog keys changed: " + keys);
        for (ModifierSpec spec : entries) for (String other : spec.incompatibleKeys())
            require(all.contains(other), spec.key() + " excludes the unknown " + other);
        // A pattern's clue would be confusing here; only the gold nugget has always been both.
        for (var pattern : java.util.stream.Stream.concat(dev.skybloom.Patterns.ALL.stream(), dev.skybloom.Patterns.OWN.stream()).toList())
            require(!ingredients.contains(pattern.clueItemId()) || pattern.clueItemId().equals("minecraft:gold_nugget"), pattern.clueItemId() + " is also a clue");
        checkDefinition("amethyst_chime", "minecraft:amethyst_shard", "Amethyst Chime");
        checkDefinition("gold_glitter", "minecraft:gold_nugget", "Gold Glitter");
        checkDefinition("honeycomb_persistence", "minecraft:honeycomb", "Honeycomb");
        checkDefinition("phantom_slow_fall", "minecraft:phantom_membrane", "Phantom Slow-Fall");
        require(ModifierCatalog.find("amethyst_chime").orElseThrow().soundId()
                .equals("minecraft:block.amethyst_block.chime"),
            "amethyst modifier sound id changed");
        require(ModifierCatalog.find(null).isEmpty(), "null lookup should be empty");
        require(ModifierCatalog.find("trail").isEmpty(), "existing modifiers must not become new entries");
    }

    private static void checkDefinition(String key, String ingredient, String label) {
        ModifierSpec spec = ModifierCatalog.find(key).orElseThrow();
        require(spec.ingredient().equals(ingredient), key + " ingredient changed");
        require(spec.label().equals(label), key + " label changed");
    }

    private static void immutableMetadata() {
        expectUnsupported(() -> ModifierCatalog.entries().clear());
        expectUnsupported(() -> ModifierCatalog.entries().get(0).incompatibleKeys().clear());
    }

    private static void compatibility() {
        List<String> allKeys = java.util.Arrays.stream(Modifier.values()).map(Modifier::key).toList();
        for (String first : allKeys) {
            for (String second : allKeys) {
                require(ModifierCatalog.compatible(first, second)
                        == ModifierCatalog.compatible(second, first),
                    "compatibility is not symmetric for " + first + " and " + second);
            }
        }
        require(ModifierCatalog.compatible("trail", "twinkle"), "legacy trail/twinkle should remain compatible");
        require(ModifierCatalog.compatible("amethyst_chime", "gold_glitter"), "chime should combine with glitter");
        require(ModifierCatalog.compatible("phantom_slow_fall", "honeycomb_persistence"),
            "slow-fall should combine with honeycomb");
        require(ModifierCatalog.compatible("amethyst_chime", "trail"), "chime should combine with trail");
        require(ModifierCatalog.compatible("gold_glitter", "twinkle"), "glitter should combine with twinkle");
        require(!ModifierCatalog.compatible("gold_glitter", "honeycomb_persistence"),
            "glitter and honeycomb should be incompatible");
        require(!ModifierCatalog.compatible("honeycomb_persistence", "gold_glitter"),
            "compatibility must be symmetric");
        require(!ModifierCatalog.compatible("gold_glitter", "trail"),
            "glitter and extra trail layers should be incompatible");
        require(!ModifierCatalog.compatible("honeycomb_persistence", "trail"),
            "two persistence effects should be incompatible");
        require(!ModifierCatalog.compatible("twinkle", "twinkle"), "duplicate modifiers are not compatible");

        require(ModifierCatalog.compatibleSelection(List.of(
            "amethyst_chime", "gold_glitter", "phantom_slow_fall")),
            "compatible three-modifier selection should be accepted");
        require(!ModifierCatalog.compatibleSelection(List.of(
            "amethyst_chime", "gold_glitter", "honeycomb_persistence")),
            "conflicting selection should be rejected");
        require(!ModifierCatalog.compatibleSelection(List.of(
            "amethyst_chime", "gold_glitter", "phantom_slow_fall", "twinkle")),
            "selections over the existing three-modifier limit should be rejected");
        require(!ModifierCatalog.compatibleSelection(List.of("amethyst_chime", "amethyst_chime")),
            "duplicate selection should be rejected");
    }

    private static void unknownKeys() {
        expectIllegal(() -> ModifierCatalog.compatible("amethyst_chime", "not_a_modifier"));
        expectIllegal(() -> ModifierCatalog.compatibleSelection(List.of("not_a_modifier")));
        expectIllegal(() -> ModifierCatalog.parameters("trail", 0L));
    }

    private static void amethystParameters() {
        for (long seed : seeds()) {
            EffectParameters p = ModifierCatalog.parameters("amethyst_chime", seed);
            require(p.equals(ModifierCatalog.parameters("amethyst_chime", seed)),
                "amethyst parameters changed for seed " + seed);
            require(p.soundPitch() >= 0.85 && p.soundPitch() <= 1.15, "sound pitch outside 0.85..1.15");
            require(p.soundDelayTicks() >= 0 && p.soundDelayTicks() <= 4, "sound delay outside 0..4 ticks");
            require(p.glitterSpecks() == 0 && p.persistenceTicks() == 0 && p.gravityScale() == 1.0,
                "amethyst chime returned unrelated effects");
        }
    }

    private static void glitterParameters() {
        for (long seed : seeds()) {
            EffectParameters p = ModifierCatalog.parameters("gold_glitter", seed);
            require(p.equals(ModifierCatalog.parameters("gold_glitter", seed)),
                "glitter parameters changed for seed " + seed);
            require(p.glitterSpecks() >= 1 && p.glitterSpecks() <= 3, "glitter count outside 1..3");
            require(p.glitterScale() >= 0.60 && p.glitterScale() <= 0.80, "glitter scale outside 0.60..0.80");
            require(p.persistenceTicks() == 0 && p.gravityScale() == 1.0,
                "glitter returned unrelated effects");
        }
    }

    private static void honeycombParameters() {
        for (long seed : seeds()) {
            EffectParameters p = ModifierCatalog.parameters("honeycomb_persistence", seed);
            require(p.equals(ModifierCatalog.parameters("honeycomb_persistence", seed)),
                "honeycomb parameters changed for seed " + seed);
            require(p.persistenceTicks() >= 4 && p.persistenceTicks() <= 12,
                "persistence outside 4..12 ticks");
            require(p.persistenceOpacity() >= 0.65 && p.persistenceOpacity() <= 0.89,
                "tail opacity outside 0.65..0.89");
            require(p.glitterSpecks() == 0 && p.gravityScale() == 1.0,
                "honeycomb returned unrelated effects");
        }
    }

    private static void phantomParameters() {
        for (long seed : seeds()) {
            EffectParameters p = ModifierCatalog.parameters("phantom_slow_fall", seed);
            require(p.equals(ModifierCatalog.parameters("phantom_slow_fall", seed)),
                "phantom parameters changed for seed " + seed);
            require(p.gravityScale() >= 0.55 && p.gravityScale() <= 0.80,
                "gravity scale outside 0.55..0.80");
            require(p.glitterSpecks() == 0 && p.persistenceTicks() == 0,
                "phantom slow-fall returned unrelated effects");
        }
    }

    private static void parameterValidation() {
        expectIllegal(() -> new EffectParameters(1.16, 0, 0, 0.0, 0, 1.0, 1.0));
        expectIllegal(() -> new EffectParameters(1.0, 5, 0, 0.0, 0, 1.0, 1.0));
        expectIllegal(() -> new EffectParameters(1.0, 0, 4, 0.5, 0, 1.0, 1.0));
        expectIllegal(() -> new EffectParameters(1.0, 0, 0, 0.0, 13, 1.0, 1.0));
        expectIllegal(() -> new EffectParameters(1.0, 0, 0, 0.0, 0, 1.0, 0.54));
    }

    private static long[] seeds() {
        long[] seeds = new long[4096];
        for (int i = 0; i < seeds.length; i++) {
            seeds[i] = i * 0x9E3779B97F4A7C15L;
        }
        seeds[0] = Long.MIN_VALUE;
        seeds[1] = Long.MAX_VALUE;
        seeds[2] = -1L;
        return seeds;
    }

    private static void expectUnsupported(Runnable operation) {
        try {
            operation.run();
        } catch (UnsupportedOperationException expected) {
            return;
        }
        throw new AssertionError("operation should be immutable");
    }

    private static void expectIllegal(Runnable operation) {
        try {
            operation.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("operation should reject invalid input");
    }

    private ModifierCatalogTest() {
    }
}
