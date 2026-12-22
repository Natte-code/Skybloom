import dev.skybloom.*;
import java.nio.file.Path;
import java.util.*;

/** Files for cakes, shells and the mortar. Only the mod jars carry them, see {@link Generate#modResources}. */
class CakeResources {
    static final String[][] TEXTS = {
        {"block.skybloom.small_cake", "Small Firework Cake"},
        {"block.skybloom.medium_cake", "Medium Firework Cake"},
        {"block.skybloom.large_cake", "Large Firework Cake"},
        {"block.skybloom.grand_cake", "Grand Firework Cake"},
        {"block.skybloom.mortar", "Firework Mortar"},
        {"block.skybloom.large_mortar", "Large Firework Mortar"},
        {"mortar.skybloom.too_small", "This shell needs a large mortar"},
        {"item.skybloom.three_inch_shell", "Three-Inch Shell"},
        {"item.skybloom.five_inch_shell", "Five-Inch Shell"},
        {"item.skybloom.eight_inch_shell", "Eight-Inch Shell"},
        {"item.skybloom.sixteen_inch_shell", "Sixteen-Inch Shell"},
        {"item.skybloom.thirty_two_inch_shell", "Thirty-Two-Inch Shell"},
        {"cake.skybloom.named", "%s (%s)"},
        {"tooltip.skybloom.cake.shots", "%s shots"},
        {"cake.skybloom.rarity.common", "Common"},
        {"cake.skybloom.rarity.uncommon", "Uncommon"},
        {"cake.skybloom.rarity.rare", "Rare"},
        {"cake.skybloom.rarity.epic", "Epic"},
        {"cake.skybloom.rarity.legendary", "Legendary"},
        {"cake.skybloom.aim.up", "Straight up"},
        {"cake.skybloom.aim.fan", "Fan"},
        {"cake.skybloom.aim.zigzag", "Zigzag"},
        {"cake.skybloom.aim.v", "V shape"},
        {"cake.skybloom.finale.none", "No finale"},
        {"cake.skybloom.finale.burst", "Finale"},
        {"cake.skybloom.finale.grand", "Grand finale"},
    };

    static void write(Path root) throws Exception {
        for (String kind : List.of("cake", "shell"))
            Generate.write(root, "data/skybloom/recipe/" + kind + ".json", "{\"type\":\"skybloom:" + kind + "\",\"category\":\"misc\"}");
        mortar(root, "mortar", "minecraft:gunpowder", "\"pattern\":[\"C C\",\"C C\",\"ISI\"],\"key\":{"
            + "\"C\":{\"item\":\"minecraft:copper_ingot\"},\"I\":{\"item\":\"minecraft:iron_ingot\"},\"S\":{\"item\":\"minecraft:smooth_stone\"}}");
        mortar(root, "large_mortar", "skybloom:mortar", "\"pattern\":[\"C C\",\"CMC\",\"III\"],\"key\":{"
            + "\"C\":{\"item\":\"minecraft:copper_block\"},\"I\":{\"item\":\"minecraft:iron_ingot\"},\"M\":{\"item\":\"skybloom:mortar\"}}");
        Generate.write(root, "data/minecraft/tags/block/mineable/pickaxe.json", "{\"values\":[\"skybloom:mortar\",\"skybloom:large_mortar\"]}");
        for (Cake.Size size : Cake.Size.values()) {
            // The design stays with the box, and a box already burning is gone.
            Generate.write(root, "data/skybloom/loot_table/blocks/" + size.id() + ".json", drop(size.id(),
                ",\"functions\":[{\"function\":\"minecraft:copy_components\",\"source\":\"block_entity\",\"include\":[\"skybloom:cake\",\"minecraft:custom_name\"]}]",
                ",{\"condition\":\"minecraft:block_state_property\",\"block\":\"skybloom:" + size.id() + "\",\"properties\":{\"lit\":\"false\"}}"));
            StringJoiner facings = new StringJoiner(",");
            for (String[] turn : new String[][] {{"north", "0"}, {"east", "90"}, {"south", "180"}, {"west", "270"}})
                facings.add("\"facing=" + turn[0] + "\":{\"model\":\"skybloom:block/" + size.id() + "\",\"y\":" + turn[1] + "}");
            Generate.write(root, "assets/skybloom/blockstates/" + size.id() + ".json", "{\"variants\":{" + facings + "}}");
        }
        for (Cake.Rarity rarity : Cake.Rarity.values()) {
            StringJoiner entries = new StringJoiner(",\n");
            for (CakeThemes.Theme theme : CakeThemes.ALL)
                if (theme.cake().rarity() == rarity)
                    entries.add("{\"type\":\"minecraft:item\",\"name\":\"skybloom:small_cake\",\"weight\":" + theme.weight()
                        + ",\"functions\":[{\"function\":\"minecraft:set_components\",\"components\":{\"skybloom:cake\":" + json(theme.cake()) + "}}]}");
            // The mod picks the size, so every entry can be the small one.
            Generate.write(root, "data/skybloom/loot_table/cakes/" + name(rarity) + ".json",
                "{\"type\":\"minecraft:chest\",\"pools\":[{\"rolls\":1,\"entries\":[\n" + entries + "\n]}]}");
        }
    }

    /** @param unlock what a player must have had to find it in the recipe book */
    private static void mortar(Path root, String id, String unlock, String recipe) throws Exception {
        Generate.write(root, "data/skybloom/recipe/" + id + ".json", "{\"type\":\"minecraft:crafting_shaped\",\"category\":\"misc\"," + recipe
            + ",\"result\":{\"id\":\"skybloom:" + id + "\",\"count\":1}}");
        Generate.write(root, "data/skybloom/advancement/recipes/" + id + ".json",
            "{\"parent\":\"minecraft:recipes/root\",\"criteria\":{\"has_ingredient\":{\"trigger\":"
                + "\"minecraft:inventory_changed\",\"conditions\":{\"items\":[{\"items\":\"" + unlock + "\"}]}}},"
                + "\"requirements\":[[\"has_ingredient\"]],\"rewards\":{\"recipes\":[\"skybloom:" + id + "\"]}}");
        Generate.write(root, "data/skybloom/loot_table/blocks/" + id + ".json", drop(id, "", ""));
        Generate.write(root, "assets/skybloom/blockstates/" + id + ".json", "{\"variants\":{"
            + "\"loaded=false\":{\"model\":\"skybloom:block/" + id + "\"},\"loaded=true\":{\"model\":\"skybloom:block/" + id + "_loaded\"}}}");
    }

    private static String drop(String block, String functions, String condition) {
        return "{\"type\":\"minecraft:block\",\"pools\":[{\"rolls\":1,\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"skybloom:" + block
            + "\"" + functions + "}],\"conditions\":[{\"condition\":\"minecraft:survives_explosion\"}" + condition + "]}]}";
    }

    /** The form {@code CakeCodecs} reads. */
    static String json(Cake cake) {
        StringJoiner stars = new StringJoiner(",");
        for (Star star : cake.stars()) {
            stars.add("{\"shape\":\"" + Shapes.key(star.shape()) + "\",\"colors\":" + list(star.colors().stream().map(Dyes::name))
                + ",\"modifiers\":" + list(star.modifiers().stream().map(CakeResources::name)) + "}");
        }
        return "{\"stars\":[" + stars + "],\"aim\":\"" + name(cake.aim()) + "\",\"finale\":\"" + name(cake.finale())
            + "\",\"rarity\":\"" + name(cake.rarity()) + "\",\"theme\":\"" + cake.theme() + "\"}";
    }

    private static String list(java.util.stream.Stream<String> names) {
        return names.map(n -> "\"" + n + "\"").collect(java.util.stream.Collectors.joining(",", "[", "]"));
    }

    private static String name(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    static void texts(StringJoiner lang) {
        for (String[] text : TEXTS) lang.add("  " + Generate.quote(text[0]) + ": " + Generate.quote(text[1]));
        for (CakeThemes.Theme theme : CakeThemes.ALL)
            lang.add("  " + Generate.quote(theme.cake().themeKey()) + ": " + Generate.quote(theme.title()));
    }
}
