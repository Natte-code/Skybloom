import dev.skybloom.*;
import java.nio.file.Path;
import java.util.*;

/** Files for the pyrotechnician and the workshop. Only the mod jars carry them, see {@link Generate#modResources}. */
class VillagerResources {
    /** The loaders ask for the profession's name in two ways. */
    static final String[][] TEXTS = {
        {"entity.minecraft.villager.pyrotechnician", "Pyrotechnician"},
        {"entity.minecraft.villager.skybloom.pyrotechnician", "Pyrotechnician"},
        {"party.skybloom.started", "The village celebrates!"},
        {"party.skybloom.too_early", "Ring again in the evening and the village will celebrate"},
        {"party.skybloom.resting", "The village has celebrated lately. Days until the next party: %s"},
        {"party.skybloom.busy", "There are too many fireworks right now, try again in a while"},
    };

    /** Item, weight and the most of it in one stack. */
    private static final String[][] SUPPLIES = {
        {"paper", "12", "4"}, {"gunpowder", "12", "3"}, {"string", "10", "3"},
        {"red_dye", "3", "3"}, {"yellow_dye", "3", "3"}, {"blue_dye", "3", "3"}, {"white_dye", "3", "3"},
        {"glowstone_dust", "3", "3"}, {"feather", "3", "3"}, {"fire_charge", "2", "2"}, {"blaze_powder", "2", "1"},
    };
    private static final List<Integer> PATTERNS = List.of(Patterns.PALM, Patterns.PEONY,
        Patterns.WILLOW, Patterns.CROSSETTE);

    static void write(Path root) throws Exception {
        String id = "skybloom:" + Pyrotechnician.ID;
        Generate.write(root, "data/minecraft/tags/point_of_interest_type/acquirable_job_site.json", "{\"values\":[\"" + id + "\"]}");
        // NeoForge reads the gift from here, Fabric is told in code.
        Generate.write(root, "data/neoforge/data_maps/villager_profession/raid_hero_gifts.json",
            "{\"values\":{\"" + id + "\":{\"loot_table\":\"" + Pyrotechnician.GIFT + "\"}}}");
        StringJoiner gifts = new StringJoiner(",\n");
        for (Star star : Pyrotechnician.SIMPLE_STARS)
            gifts.add("{\"type\":\"minecraft:item\",\"name\":\"" + Crafting.STAR_ITEM + "\",\"functions\":[{\"function\":\"minecraft:set_components\",\"components\":"
                + "{\"skybloom:star\":{\"shape\":\"" + Shapes.key(star.shape()) + "\",\"colors\":[\"" + Dyes.name(star.colors().getFirst()) + "\"]}}}]}");
        table(root, Pyrotechnician.GIFT, "gift", "{\"rolls\":1,\"entries\":[\n" + gifts + "\n]}");

        StringJoiner supplies = new StringJoiner(",\n");
        for (String[] item : SUPPLIES)
            supplies.add("{\"type\":\"minecraft:item\",\"name\":\"minecraft:" + item[0] + "\",\"weight\":" + item[1]
                + ",\"functions\":[{\"function\":\"minecraft:set_count\",\"count\":{\"type\":\"minecraft:uniform\",\"min\":1,\"max\":" + item[2] + "}}]}");
        StringJoiner rare = new StringJoiner(",\n");
        rare.add("{\"type\":\"minecraft:empty\",\"weight\":80}").add("{\"type\":\"minecraft:item\",\"name\":\"minecraft:diamond\",\"weight\":8}");
        for (int pattern : PATTERNS) rare.add("{\"type\":\"minecraft:item\",\"name\":\"" + Patterns.byId(pattern).itemId() + "\",\"weight\":3}");
        // Cakes are added in code, as in other chests, so the settings decide how often.
        table(root, Workshop.CHEST, "chest", "{\"rolls\":{\"type\":\"minecraft:uniform\",\"min\":3,\"max\":6},\"entries\":[\n" + supplies + "\n]},"
            + "{\"rolls\":1,\"entries\":[\n" + rare + "\n]}");
        WorkshopTemplates.write(root);
    }

    private static void table(Path root, String id, String type, String pools) throws Exception {
        Generate.write(root, "data/skybloom/loot_table/" + id.split(":")[1] + ".json",
            "{\"type\":\"minecraft:" + type + "\",\"pools\":[" + pools + "],\"random_sequence\":\"" + id + "\"}");
    }

    static void texts(StringJoiner lang) {
        for (String[] text : TEXTS) lang.add("  " + Generate.quote(text[0]) + ": " + Generate.quote(text[1]));
    }
}
