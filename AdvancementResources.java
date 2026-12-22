import dev.skybloom.Patterns;
import java.nio.file.Path;
import java.util.List;
import java.util.StringJoiner;

/** Mod-only resources. The standalone data pack has no Skybloom items. */
final class AdvancementResources {
    record Entry(String key, String parent, String icon, String frame,
                 String title, String detail) {}

    static final List<Entry> ALL = List.of(
        new Entry("first_light", "", "skybloom:rocket", "task",
            "First Light", "Launch a Skybloom rocket"),
        new Entry("the_pyrotechnician", "first_light", "minecraft:crafting_table", "task",
            "The Pyrotechnician", "Craft a Pyrotechnic Table"),
        new Entry("true_colors", "first_light", "minecraft:cyan_dye", "task",
            "True Colors", "Launch a star with four different colors"),
        new Entry("a_little_extra", "true_colors", "minecraft:glowstone_dust", "task",
            "A Little Extra", "Launch one star with three modifiers"),
        new Entry("weeping_willow", "first_light", "skybloom:willow_pattern", "task",
            "Weeping Willow", "Launch a Willow burst"),
        new Entry("written_in_the_sky", "weeping_willow", "minecraft:feather", "task",
            "Written in the Sky", "Write a word in the sky"),
        new Entry("going_up", "first_light", "minecraft:firework_rocket", "task",
            "Going Up!", "Launch a multi-stage rocket"),
        new Entry("light_the_fuse", "going_up", "minecraft:dispenser", "goal",
            "Light the Fuse", "Light a cake, a mortar or a launch rack with redstone"),
        new Entry("grand_finale", "going_up", "minecraft:fire_charge", "goal",
            "Grand Finale", "Launch 25 rockets in ten seconds"),
        new Entry("master_of_the_skies", "weeping_willow", "skybloom:star_pattern", "challenge",
            "Master of the Skies", "Collect all " + Patterns.COUNT + " core patterns"),
        new Entry("a_reason_to_celebrate", "first_light", "minecraft:gold_ingot", "task",
            "A Reason to Celebrate", "Launch a rocket within 12 hours of a celebration"),
        new Entry("village_party", "the_pyrotechnician", "minecraft:bell", "goal",
            "The Whole Village", "Ring a village's bell in the evening where a Pyrotechnician lives")
    );

    static void translations(StringJoiner lang) {
        for (Entry e : ALL) {
            String prefix = "advancements.skybloom." + e.key;
            lang.add(Generate.quote(prefix + ".title") + ": " + Generate.quote(e.title));
            lang.add(Generate.quote(prefix + ".description") + ": " + Generate.quote(e.detail));
        }
    }

    private static String criteria(String key) {
        if (key.equals("master_of_the_skies")) {
            var criteria = new StringJoiner(",");
            for (var p : Patterns.ALL) {
                criteria.add("""
                    "%s":{"trigger":"minecraft:inventory_changed","conditions":{"items":[{"items":"skybloom:%s_pattern"}]}}
                    """.formatted(p.key(), p.key()));
            }
            return criteria.toString();
        }
        if (key.equals("the_pyrotechnician")) {
            return """
                "craft":{"trigger":"minecraft:recipe_crafted","conditions":{"recipe_id":"skybloom:pyrotechnic_table"}}
                """;
        }
        return """
            "earned":{"trigger":"minecraft:impossible"}
            """;
    }

    static void write(Path root) throws Exception {
        for (Entry e : ALL) {
            boolean hidden = e.key.equals("a_reason_to_celebrate");
            String parent = e.parent.isEmpty() ? "" : "\"parent\":\"skybloom:" + e.parent + "\",";
            String background = e.parent.isEmpty()
                ? "\"background\":\"minecraft:textures/gui/advancements/backgrounds/adventure.png\"," : "";
            String reward = hidden ? "\"rewards\":{\"experience\":100,\"function\":\"skybloom:celebrate\"}," : "";
            Generate.write(root, "data/skybloom/advancement/" + e.key + ".json", """
                {%s%s"display":{%s"icon":{"id":"%s"},"frame":"%s","hidden":%s,
                "title":{"translate":"advancements.skybloom.%s.title"},
                "description":{"translate":"advancements.skybloom.%s.description"}},
                "criteria":{%s}}
                """.formatted(parent, reward, background, e.icon, e.frame, hidden, e.key, e.key, criteria(e.key)));
        }
        Generate.write(root, "data/skybloom/function/celebrate.mcfunction",
            "particle minecraft:dust{color:[1.0,0.68,0.08],scale:1.6} ~ ~3 ~ 0.8 0.8 0.8 0 90 normal");
    }
}
