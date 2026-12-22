import dev.skybloom.Patterns;
import java.nio.file.Path;
import java.util.List;
import java.util.StringJoiner;

/** Mod-only resources. The standalone data pack has no Skybloom items. */
final class AdvancementResources {
    record Entry(String key, String parent, String icon, String frame,
                 String title, String detail, String svTitle, String svDetail) {}

    static final List<Entry> ALL = List.of(
        new Entry("first_light", "", "skybloom:rocket", "task",
            "First Light", "Launch a Skybloom rocket", "Första ljuset", "Skjut upp en Skybloom-raket"),
        new Entry("the_pyrotechnician", "first_light", "minecraft:crafting_table", "task",
            "The Pyrotechnician", "Craft a Pyrotechnic Table", "Pyroteknikern", "Tillverka ett pyroteknikbord"),
        new Entry("true_colors", "first_light", "minecraft:cyan_dye", "task",
            "True Colors", "Launch a star with four different colors", "Färgprakt", "Skjut upp en stjärna med fyra olika färger"),
        new Entry("a_little_extra", "true_colors", "minecraft:glowstone_dust", "task",
            "A Little Extra", "Launch one star with three modifiers", "Det lilla extra", "Skjut upp en stjärna med tre modifierare"),
        new Entry("weeping_willow", "first_light", "skybloom:willow_pattern", "task",
            "Weeping Willow", "Launch a Willow burst", "Tårpil", "Skjut upp en raket med pilmönster"),
        new Entry("written_in_the_sky", "weeping_willow", "minecraft:feather", "task",
            "Written in the Sky", "Launch a glyph", "Skrivet i skyn", "Skjut upp ett skrivtecken"),
        new Entry("going_up", "first_light", "minecraft:firework_rocket", "task",
            "Going Up!", "Launch a multi-stage rocket", "Mot skyarna!", "Skjut upp en flerstegsraket"),
        new Entry("light_the_fuse", "going_up", "minecraft:dispenser", "goal",
            "Light the Fuse", "Light a cake or a mortar with redstone", "Tänd stubinen", "Tänd en tårta eller mortel med redstone"),
        new Entry("grand_finale", "going_up", "minecraft:fire_charge", "goal",
            "Grand Finale", "Launch 25 rockets in ten seconds", "Grand final", "Skjut upp 25 raketer på tio sekunder"),
        new Entry("master_of_the_skies", "weeping_willow", "skybloom:star_pattern", "challenge",
            "Master of the Skies", "Collect all 24 core patterns", "Himlens mästare", "Samla alla 24 grundmönster"),
        new Entry("a_reason_to_celebrate", "first_light", "minecraft:gold_ingot", "task",
            "A Reason to Celebrate", "Launch a rocket within 12 hours of a celebration", "En anledning att fira", "Skjut upp en raket inom tolv timmar från en högtid")
    );

    static void translations(StringJoiner lang, boolean sv) {
        for (Entry e : ALL) {
            String prefix = "advancements.skybloom." + e.key;
            lang.add(Generate.quote(prefix + ".title") + ": " + Generate.quote(sv ? e.svTitle : e.title));
            lang.add(Generate.quote(prefix + ".description") + ": " + Generate.quote(sv ? e.svDetail : e.detail));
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
            boolean secret = e.key.equals("a_reason_to_celebrate");
            // Nothing launches glyphs yet, so nobody is shown a goal they cannot reach.
            boolean hidden = secret || e.key.equals("written_in_the_sky");
            String parent = e.parent.isEmpty() ? "" : "\"parent\":\"skybloom:" + e.parent + "\",";
            String background = e.parent.isEmpty()
                ? "\"background\":\"minecraft:textures/gui/advancements/backgrounds/adventure.png\"," : "";
            String reward = secret ? "\"rewards\":{\"experience\":100,\"function\":\"skybloom:celebrate\"}," : "";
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
