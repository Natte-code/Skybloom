import dev.skybloom.ParticleEngine;
import dev.skybloom.Colors;
import dev.skybloom.BurstSound;
import dev.skybloom.LaunchEvent;
import dev.skybloom.Patterns;
import java.nio.file.*;
import java.util.*;

class Generate {
    static Path base;
    static final List<String> DIMENSIONS = List.of("overworld", "the_nether", "the_end");
    /** Shared by every running burst marker, so the tick function needs one selector. */
    static final String ACTIVE = "skybloom.burst";
    /**
     * Set by the mod on players whose client draws bursts itself; they would otherwise see
     * every burst twice. Without the mod nobody has the tag, so every player gets particles.
     */
    static final String CLIENT = "skybloom.client";

    static void write(String name, String content) throws Exception {
        write(base, name, content);
    }

    static void write(Path root, String name, String content) throws Exception {
        Path file = root.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content + "\n");
    }

    static String quote(String text) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            if (c == '"' || c == '\\') out.append('\\');
            out.append(c);
        }
        return out.append('"').toString();
    }

    /**
     * Resources only the mod jars may carry: recipes and names for Skybloom's own items. A
     * vanilla server loading the data pack would log an error for every recipe whose result is
     * an unknown item, so these stay out of {@link #base} and go into a separate folder that
     * the loader builds add next to it.
     */
    static void modResources(Path root) throws Exception {
        AdvancementResources.write(root);
        StringJoiner unlocked = new StringJoiner(",");
        List<Patterns.Pattern> patterns = new ArrayList<>(Patterns.ALL);
        patterns.addAll(Patterns.OWN);
        for (Patterns.Pattern p : patterns) {
            write(root, "data/skybloom/recipe/" + p.key() + "_pattern.json",
                "{\"type\":\"minecraft:crafting_shapeless\",\"category\":\"misc\",\"ingredients\":["
                    + "{\"item\":\"minecraft:paper\"},{\"item\":\"minecraft:gunpowder\"},"
                    + "{\"item\":" + quote(p.clueItemId()) + "}],"
                    + "\"result\":{\"id\":" + quote(p.itemId()) + ",\"count\":1}}");
            unlocked.add(quote(p.itemId()));
        }
        // Sparks use vanilla's own pictures, so resource packs change them too.
        StringJoiner sprites = new StringJoiner(",");
        for (int i = 7; i >= 0; i--) sprites.add("\"minecraft:spark_" + i + "\"");
        write(root, "assets/skybloom/particles/spark.json", "{\"textures\":[" + sprites + "]}");
        // Their contents depend on what is in the grid, so the mod works these out in code.
        for (String kind : List.of("star", "star_fade", "rocket"))
            write(root, "data/skybloom/recipe/" + kind + ".json",
                "{\"type\":\"skybloom:" + kind + "\",\"category\":\"misc\"}");
        // The recipe book shows the patterns as soon as the player has gunpowder.
        write(root, "data/skybloom/advancement/recipes/patterns.json",
            "{\"parent\":\"minecraft:recipes/root\",\"criteria\":{\"has_gunpowder\":{\"trigger\":"
                + "\"minecraft:inventory_changed\",\"conditions\":{\"items\":[{\"items\":\"minecraft:gunpowder\"}]}}},"
                + "\"requirements\":[[\"has_gunpowder\"]],\"rewards\":{\"recipes\":[" + unlocked + "]}}");
        tableResources(root);
        CakeResources.write(root);
        write(root, "assets/skybloom/lang/en_us.json", lang(ENGLISH, "%s Pattern", "Skybloom Star",
            "Skybloom Rocket", "Finale Rocket", "Reusable: you keep it when you craft a star", "Stage %s"));
        write(root, "assets/skybloom/lang/sv_se.json", lang(SWEDISH, "M\u00f6nster: %s", "Skybloom-stj\u00e4rna",
            "Skybloom-raket", "Finalraket", "\u00c5teranv\u00e4ndbart: du beh\u00e5ller det n\u00e4r du g\u00f6r en stj\u00e4rna",
            "Steg %s"));
    }

    /** The Pyrotechnic Table's recipe, drop, tool and block state. */
    static void tableResources(Path root) throws Exception {
        String table = "skybloom:pyrotechnic_table";
        write(root, "data/skybloom/recipe/pyrotechnic_table.json",
            "{\"type\":\"minecraft:crafting_shaped\",\"category\":\"misc\",\"pattern\":[\"PGP\",\"CTC\",\"WWW\"],\"key\":{"
                + "\"P\":{\"item\":\"minecraft:paper\"},\"G\":{\"item\":\"minecraft:gunpowder\"},"
                + "\"C\":{\"item\":\"minecraft:copper_ingot\"},\"T\":{\"item\":\"minecraft:crafting_table\"},"
                + "\"W\":{\"tag\":\"minecraft:planks\"}},\"result\":{\"id\":" + quote(table) + ",\"count\":1}}");
        write(root, "data/skybloom/advancement/recipes/pyrotechnic_table.json",
            "{\"parent\":\"minecraft:recipes/root\",\"criteria\":{\"has_gunpowder\":{\"trigger\":"
                + "\"minecraft:inventory_changed\",\"conditions\":{\"items\":[{\"items\":\"minecraft:gunpowder\"}]}}},"
                + "\"requirements\":[[\"has_gunpowder\"]],\"rewards\":{\"recipes\":[" + quote(table) + "]}}");
        write(root, "data/skybloom/loot_table/blocks/pyrotechnic_table.json",
            "{\"type\":\"minecraft:block\",\"pools\":[{\"rolls\":1,\"entries\":[{\"type\":\"minecraft:item\",\"name\":"
                + quote(table) + "}],\"conditions\":[{\"condition\":\"minecraft:survives_explosion\"}]}]}");
        write(root, "data/minecraft/tags/block/mineable/axe.json", "{\"values\":[" + quote(table) + "]}");
        write(root, "assets/skybloom/blockstates/pyrotechnic_table.json",
            "{\"variants\":{\"\":{\"model\":\"skybloom:block/pyrotechnic_table\"}}}");
    }

    /** Key, English and Swedish. The screen is small; PackTest measures these. */
    static final String[][] TABLE = {
        {"block.skybloom.pyrotechnic_table", "Pyrotechnic Table", "Pyroteknikbord"},
        {"container.skybloom.pyrotechnic_table", "Pyrotechnic Table", "Pyroteknikbord"},
        {"item.skybloom.blueprint", "Firework Blueprint", "Fyrverkeriritning"},
        {"table.skybloom.tab.stars", "Stars", "Stj\u00e4rnor"},
        {"table.skybloom.tab.rockets", "Rockets", "Raketer"},
        {"table.skybloom.colors", "Colors", "F\u00e4rger"},
        {"table.skybloom.fades", "Fades to", "Tonar till"},
        {"table.skybloom.modifiers", "Modifiers", "Effekter"},
        {"table.skybloom.distribution", "Color layout", "F\u00f6rdelning"},
        {"table.skybloom.stages", "Stages", "Steg"},
        {"table.skybloom.stages.hint", "The rows burst one after another", "Raderna sm\u00e4ller en i taget"},
        {"table.skybloom.flight", "Flight", "Flygtid"},
        {"table.skybloom.flight.hint", "Flight time %s: uses as much gunpowder", "Flygtid %s: drar lika mycket krut"},
        {"table.skybloom.number", "%s", "%s"},
        {"table.skybloom.fill", "Fill", "Fyll"},
        {"table.skybloom.fill.hint", "Lay out the blueprint from your items", "L\u00e4gg ut ritningen med dina f\u00f6rem\u00e5l"},
        {"table.skybloom.need", "%s: %s of %s", "%s: %s av %s"},
        {"table.skybloom.star_of", "%s star", "Stj\u00e4rna: %s"},
        {"table.skybloom.item", "- %s", "- %s"},
        {"table.skybloom.blueprint.ready", "Press Fill to use the blueprint", "Tryck p\u00e5 Fyll"},
        {"table.skybloom.blueprint.missing", "Items missing: point at Fill", "Peka p\u00e5 Fyll: n\u00e5got saknas"},
        {"table.skybloom.problem.no_pattern", "Add a pattern", "L\u00e4gg i ett m\u00f6nster"},
        {"table.skybloom.problem.no_text", "Name the pattern in an anvil", "D\u00f6p m\u00f6nstret i ett st\u00e4d"},
        {"table.skybloom.problem.no_drawing", "Draw on the pattern first", "Rita p\u00e5 m\u00f6nstret f\u00f6rst"},
        {"table.skybloom.problem.no_color", "Add a dye", "L\u00e4gg i ett f\u00e4rg\u00e4mne"},
        {"table.skybloom.problem.same_modifier", "Modifiers clash", "Effekter krockar"},
        {"table.skybloom.problem.no_star", "Add a star", "L\u00e4gg i en stj\u00e4rna"},
        {"table.skybloom.problem.bad_star", "Take out the star that won't work", "Ta bort fel stj\u00e4rna"},
        {"table.skybloom.problem.no_paper", "Add paper", "L\u00e4gg i papper"},
        {"table.skybloom.problem.no_gunpowder", "Add more gunpowder", "L\u00e4gg i mer krut"},
        {"table.skybloom.slot.pattern", "Pattern: the shape, you keep it", "M\u00f6nster: formen, du beh\u00e5ller det"},
        {"table.skybloom.slot.gunpowder", "Gunpowder: one per star, one to three per batch of rockets", "Krut: ett per stj\u00e4rna, ett till tre per omg\u00e5ng raketer"},
        {"table.skybloom.slot.color", "Dye: one to four colors", "F\u00e4rg\u00e4mne: en till fyra f\u00e4rger"},
        {"table.skybloom.slot.fade", "Dye: a color to fade to (optional)", "F\u00e4rg\u00e4mne: f\u00e4rg att tona till (valfritt)"},
        {"table.skybloom.slot.modifier", "Modifier: up to three different ones", "Effekt: upp till tre olika"},
        {"table.skybloom.slot.paper", "Paper: for rockets and blueprints", "Papper: f\u00f6r raketer och ritningar"},
        {"table.skybloom.slot.ink", "Ink sac: draws a blueprint on paper", "Bl\u00e4cks\u00e4ck: ritar en ritning p\u00e5 papper"},
        {"table.skybloom.slot.blueprint", "Blueprint to follow or copy", "Ritning att f\u00f6lja eller kopiera"},
        {"table.skybloom.slot.copy", "New blueprint: one paper and one ink sac", "Ny ritning: ett papper och en bl\u00e4cks\u00e4ck"},
        {"table.skybloom.slot.star", "Star: each row is one stage", "Stj\u00e4rna: varje rad \u00e4r ett steg"},
        {"table.skybloom.slot.result", "Finished fireworks", "F\u00e4rdigt fyrverkeri"},
        {"distribution.skybloom.mixed", "Mixed", "Blandad"},
        {"distribution.skybloom.mixed.hint", "Every spark picks a color", "Varje gnista f\u00e5r en egen f\u00e4rg"},
        {"distribution.skybloom.alternating", "Alternating", "V\u00e4xlande"},
        {"distribution.skybloom.alternating.hint", "The colors take turns", "F\u00e4rgerna turas om"},
        {"distribution.skybloom.gradient", "Gradient", "\u00d6verg\u00e5ng"},
        {"distribution.skybloom.gradient.hint", "The colors blend into each other", "F\u00e4rgerna glider \u00f6ver i varandra"},
        {"distribution.skybloom.radial", "Radial", "Sektorer"},
        {"distribution.skybloom.radial.hint", "Each color fills its own slice", "Varje f\u00e4rg f\u00e5r en egen t\u00e5rtbit"},
        {"distribution.skybloom.layered", "Layered", "Lager"},
        {"distribution.skybloom.layered.hint", "The colors lie on top of each other", "F\u00e4rgerna ligger ovanp\u00e5 varandra"},
        {"distribution.skybloom.core", "Core", "K\u00e4rna"},
        {"distribution.skybloom.core.hint", "The first color bursts inside the others", "F\u00f6rsta f\u00e4rgen sm\u00e4ller inuti de andra"},
    };

    /** The drawing screen. PackTest measures what is on its buttons. */
    static final String[][] DRAWING = {
        {"drawing.skybloom.title", "Draw your firework", "Rita ditt fyrverkeri"},
        {"drawing.skybloom.example", "Example", "Exempel"},
        {"drawing.skybloom.clear", "Clear", "Rensa"},
        {"drawing.skybloom.done", "Done", "Klar"},
        {"drawing.skybloom.pencil.hint", "Pencil (right-click erases, middle-click picks a color)", "Penna (h\u00f6gerklick suddar, mittenklick v\u00e4ljer f\u00e4rg)"},
        {"drawing.skybloom.eraser.hint", "Eraser", "Suddgummi"},
        {"drawing.skybloom.fill.hint", "Fill an area", "Fyll en yta"},
        {"drawing.skybloom.mirror.hint", "Mirror: draw both halves at once", "Spegla: rita b\u00e5da halvorna samtidigt"},
        {"drawing.skybloom.undo.hint", "Undo (Ctrl+Z)", "\u00c5ngra (Ctrl+Z)"},
        {"drawing.skybloom.redo.hint", "Redo (Ctrl+Y)", "G\u00f6r om (Ctrl+Y)"},
        {"drawing.skybloom.size.hint", "%s x %s pixels", "%s x %s rutor"},
        {"drawing.skybloom.example.hint", "Start from a finished picture", "B\u00f6rja fr\u00e5n en f\u00e4rdig bild"},
        {"drawing.skybloom.clear.hint", "Start over with nothing", "B\u00f6rja om fr\u00e5n tomt"},
        {"drawing.skybloom.done.hint", "Save and close", "Spara och st\u00e4ng"},
        {"tooltip.skybloom.drawing.open", "Use to draw your own firework", "Anv\u00e4nd f\u00f6r att rita ett eget fyrverkeri"},
    };

    static final List<String> ENGLISH = Patterns.ALL.stream()
        .map(p -> p.displayName().replace(" Pattern", "")).toList();
    static final List<String> SWEDISH = List.of("T\u00e5rpil", "Ring", "Palm", "Pion", "Spiral", "Saturnus",
        "Dubbelring", "Helix", "Komet", "Crossette", "Stj\u00e4rna", "Blomma", "Regn", "Sn\u00f6flinga",
        "Maskros", "Hj\u00e4rta", "Brokad", "Manet", "Vattenfall", "Krysantemum", "Eko", "Fj\u00e4ril", "Krona", "Virvel");

    static String lang(List<String> shapes, String pattern, String star, String rocket, String finale,
                       String reusable, String stage) {
        StringJoiner lang = new StringJoiner(",\n", "{\n", "\n}");
        for (Patterns.Pattern p : Patterns.ALL) {
            String shape = shapes.get(p.id());
            lang.add("  " + quote(p.translationKey()) + ": " + quote(pattern.formatted(shape)));
            lang.add("  " + quote("shape.skybloom." + p.key()) + ": " + quote(shape));
        }
        for (Patterns.Pattern p : Patterns.OWN) {
            String letters = p == Patterns.DRAWING ? shapes == SWEDISH ? "Teckning" : "Drawing" : p == Patterns.LETTERS ? shapes == SWEDISH ? "Bokst\u00e4ver" : "Letters"
                : shapes == SWEDISH ? "Konturbokst\u00e4ver" : "Outline Letters";
            lang.add("  " + quote(p.translationKey()) + ": " + quote(pattern.formatted(letters)));
            lang.add("  " + quote("shape.skybloom." + p.key()) + ": " + quote(letters));
        }
        lang.add("  " + quote("tooltip.skybloom.letters.name") + ": " + quote(shapes == SWEDISH
            ? "Skriv ett namn i ett st\u00e4d: det blir texten p\u00e5 himlen" : "Name it in an anvil: that is what it writes in the sky"));
        lang.add("  " + quote("tooltip.skybloom.letters.writes") + ": " + quote(shapes == SWEDISH ? "Skriver: %s" : "Writes: %s"));
        for (String[] text : DRAWING) lang.add("  " + quote(text[0]) + ": " + quote(text[shapes == ENGLISH ? 1 : 2]));
        for (String[] text : TABLE) lang.add("  " + quote(text[0]) + ": " + quote(text[shapes == ENGLISH ? 1 : 2]));
        CakeResources.texts(lang, shapes == ENGLISH);
        lang.add("  \"item.skybloom.star\": " + quote(star));
        lang.add("  \"item.skybloom.rocket\": " + quote(rocket));
        lang.add("  \"item.skybloom.rocket.finale\": " + quote(finale));
        lang.add("  \"tooltip.skybloom.reusable\": " + quote(reusable));
        lang.add("  \"tooltip.skybloom.stage\": " + quote(stage));
        lang.add("  \"itemGroup.skybloom\": \"Skybloom\"");
        AdvancementResources.translations(lang, shapes == SWEDISH);
        String[][] journal = {
            {"open", "Use to read your pattern journal", "Använd för att läsa din mönsterdagbok"},
            {"title", "Pattern journal (%s/%s) - %s", "Mönsterdagbok (%s/%s) - %s"},
            {"beginner", "Beginner", "Nybörjare"},
            {"apprentice", "Apprentice", "Lärling"},
            {"artisan", "Artisan", "Hantverkare"},
            {"master", "Master pyrotechnician", "Pyroteknikmästare"}
        };
        for (String[] row : journal) lang.add(quote("journal.skybloom." + row[0]) + ": "
            + quote(row[shapes == SWEDISH ? 2 : 1]));
        for (var spec : dev.skybloom.ModifierCatalog.entries()) {
            lang.add(quote("modifier.skybloom." + spec.key()) + ": " +
                quote(shapes == SWEDISH ? spec.labelSwedish() : spec.labelEnglish()));
        }
        return lang.toString();
    }

    static void function(String name, String commands) throws Exception {
        write("data/skybloom/function/" + name + ".mcfunction", commands);
    }

    interface Particle {
        String at(int index, int tick, double x, double y, double z);
    }

    static String dust(String color, double scale, double x, double y, double z) {
        return String.format(Locale.ROOT,
            "particle minecraft:dust{color:%s,scale:%.3ff} ~%.3f ~%.3f ~%.3f 0 0 0 0 1 force @a[distance=..80,tag=!" + CLIENT + "]",
            color, scale, x, y, z);
    }

    /** Players with the mod's client hear the blast from the client, delayed by distance. */
    static String blast(int effect) {
        BurstSound s = BurstSound.of(effect);
        return String.format(Locale.ROOT, "playsound %s ambient @a[distance=..64,tag=!%s] ~ ~ ~ %s %s",
            s.sound(), CLIENT, trim(s.volume()), trim(s.pitch()));
    }

    static String trim(float value) {
        return value == Math.rint(value) ? String.valueOf((int) value) : String.valueOf(value);
    }

    static String willow(int index, int tick, double x, double y, double z) {
        double life = 1.0 - (double) tick / ParticleEngine.WILLOW.ticks();
        String color = String.format(Locale.ROOT, "[1.0f,%.3ff,%.3ff]", .28 + .63 * life, .04 + .36 * life);
        return dust(color, .55 + life, x, y, z);
    }

    static String ring(int index, int tick, double x, double y, double z) {
        String color = index % 2 == 0 ? "[0.08f,0.42f,1.0f]" : "[1.0f,0.8f,0.1f]";
        return dust(color, 1.65 - 1.1 * tick / ParticleEngine.RING.ticks(), x, y, z);
    }

    static final int[] SUNSET = {0xfff5ac, 0xff9733, 0xef4125};
    static final int[] BLOSSOM = {0xff5588, 0xd354ef, 0x846aff};

    static String rgb(int color) {
        return String.format(Locale.ROOT, "[%.4ff,%.4ff,%.4ff]",
            (color >> 16) / 255.0, ((color >> 8) & 255) / 255.0, (color & 255) / 255.0);
    }

    static String palm(int index, int tick, double x, double y, double z) {
        double age = (double) tick / ParticleEngine.PALM.ticks();
        return dust(rgb(Colors.gradient(SUNSET, age)), 2.2 - 1.5 * age, x, y, z);
    }

    static String peony(int index, int tick, double x, double y, double z) {
        double age = (double) tick / ParticleEngine.PEONY.ticks();
        int color = Colors.blend(Colors.alternating(BLOSSOM, index), 0xffc7e4, age * age);
        return dust(rgb(color), 1.4 - .85 * age, x, y, z);
    }

    record Effect(String name, String prefix, ParticleEngine engine, String opening, Particle particle) {
        void generate(StringJoiner load, StringJoiner advance, StringJoiner clear) throws Exception {
            int ticks = engine.ticks();
            String objective = "sb." + name;
            String tag = "skybloom." + name;
            load.add("scoreboard objectives add " + objective + " dummy");
            load.add("tag @e[type=minecraft:marker,tag=" + tag + "] add " + ACTIVE);
            StringJoiner launch = new StringJoiner("\n");
            for (String dim : DIMENSIONS)
                launch.add("execute if dimension minecraft:" + dim
                    + " positioned ~ ~18 ~ summon minecraft:marker run function skybloom:" + prefix + "start");
            function(name, launch.toString());
            clear.add("kill @e[type=minecraft:marker,tag=" + tag + ",distance=0..]");
            function(prefix + "start", "tag @s add " + tag + "\nscoreboard players set @s " + objective + " 0\n"
                + "tag @s add " + ACTIVE + "\n" + opening);
            advance.add("execute if entity @s[tag=" + tag + "] run function skybloom:" + prefix + "step");

            StringJoiner step = new StringJoiner("\n");
            step.add("scoreboard players add @s " + objective + " 1");
            String condition = "execute if score @s " + objective + " matches ";
            for (int t = 1; t <= ticks; t++) {
                String path = prefix + "frame/" + t;
                step.add(condition + t + " run function skybloom:" + path);
                StringJoiner frame = new StringJoiner("\n");
                int age = t;
                engine.emit(age, engine.tips(), (i, x, y, z) -> frame.add(particle.at(i, age, x, y, z)));
                function(path, frame.toString());
            }
            step.add(condition + ticks + ".. run kill @s");
            function(prefix + "step", step.toString());
        }
    }

    /** Usage: {@code Generate <pack dir> [<mod resources dir>]}. */
    public static void main(String[] args) throws Exception {
        base = Path.of(args[0]);
        if (args.length > 1) {
            modResources(Path.of(args[1]));
        }
        write("pack.mcmeta", """
            {"pack":{"pack_format":48,"description":"Skybloom | First Light"}}
            """);
        for (String tag : List.of("load","tick"))
            write("data/minecraft/tags/function/" + tag + ".json",
                "{\"values\":[\"skybloom:" + tag + "\"]}");
        StringJoiner load = new StringJoiner("\n");
        StringJoiner advance = new StringJoiner("\n");
        StringJoiner clear = new StringJoiner("\n");
        // Preserve the original Willow paths and scoreboard across reloads.
        new Effect("willow", "", ParticleEngine.WILLOW,
            blast(LaunchEvent.WILLOW) + "\nparticle minecraft:flash ~ ~ ~ 0 0 0 0 1 force",
            Generate::willow).generate(load, advance, clear);
        new Effect("ring", "ring/", ParticleEngine.RING,
            blast(LaunchEvent.RING),
            Generate::ring).generate(load, advance, clear);
        new Effect("palm", "palm/", ParticleEngine.PALM,
            blast(LaunchEvent.PALM),
            Generate::palm).generate(load, advance, clear);
        new Effect("peony", "peony/", ParticleEngine.PEONY,
            blast(LaunchEvent.PEONY),
            Generate::peony).generate(load, advance, clear);
        function("clear", clear.toString());
        // A tag left behind after the mod is removed would hide every burst from that player.
        // The mod sets it again on its next tick for players whose client draws bursts.
        load.add("tag @a remove " + CLIENT);
        function("load", load.toString());
        function("advance", advance.toString());
        // One entity scan per tick, whatever the number of effects. A selector without a
        // position or distance covers every loaded dimension, and "at @s" moves into it.
        function("tick", "execute as @e[type=minecraft:marker,tag=" + ACTIVE
            + "] at @s run function skybloom:advance");
    }
}
