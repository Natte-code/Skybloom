import dev.skybloom.Patterns;
import java.util.*;
import java.util.jar.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

class PackTest {
    static List<String> read(JarFile jar, String name) throws Exception {
        String path = "data/skybloom/function/" + name + ".mcfunction";
        var entry = Objects.requireNonNull(jar.getEntry(path), path);
        try (var in = jar.getInputStream(entry)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        }
    }

    static void check(JarFile jar, String name, String prefix, int ticks, int count) throws Exception {
        String objective = "sb." + name;
        String tag = "skybloom." + name;
        assert read(jar, "load").contains("scoreboard objectives add " + objective + " dummy");
        assert read(jar, "load").getLast().equals("tag @a remove skybloom.client");
        var launch = read(jar, name);
        assert launch.size() == 3;
        for (String dim : List.of("overworld", "the_nether", "the_end"))
            assert launch.contains("execute if dimension minecraft:" + dim
                + " positioned ~ ~18 ~ summon minecraft:marker run function skybloom:" + prefix + "start");
        assert read(jar, "clear").contains("kill @e[type=minecraft:marker,tag=" + tag + ",distance=0..]");
        var start = read(jar, prefix + "start");
        assert start.get(0).equals("tag @s add " + tag);
        assert start.get(1).equals("scoreboard players set @s " + objective + " 0");
        assert start.get(2).equals("tag @s add skybloom.burst");
        // Modded clients play the blast themselves, late by distance.
        assert start.get(3).startsWith("playsound minecraft:entity.firework_rocket.")
            && start.get(3).contains(" ambient @a[distance=..64,tag=!skybloom.client] ~ ~ ~ 4 ") : start.get(3);
        // One selector per tick for every effect and dimension; each marker is routed by its tag.
        assert read(jar, "tick").equals(List.of(
            "execute as @e[type=minecraft:marker,tag=skybloom.burst] at @s run function skybloom:advance"));
        assert read(jar, "advance").contains(
            "execute if entity @s[tag=" + tag + "] run function skybloom:" + prefix + "step");
        // Markers launched by an older pack get the shared tag on load so they still finish.
        assert read(jar, "load").contains(
            "tag @e[type=minecraft:marker,tag=" + tag + "] add skybloom.burst");
        var step = read(jar, prefix + "step");
        assert step.size() == ticks + 2;
        assert step.getFirst().equals("scoreboard players add @s " + objective + " 1");
        String condition = "execute if score @s " + objective + " matches ";
        for (int t = 1; t <= ticks; t++) {
            String path = prefix + "frame/" + t;
            assert step.get(t).equals(condition + t + " run function skybloom:" + path);
            var frame = read(jar, path);
            assert frame.size() == count : path;
            Set<String> points = new HashSet<>();
            for (int i = 0; i < count; i++) {
                String line = frame.get(i);
                assert line.startsWith("particle minecraft:dust{color:[") : line;
                assert line.endsWith(" 0 0 0 0 1 force @a[distance=..80,tag=!skybloom.client]") : line;
                String[] parts = line.split(" ");
                assert points.add(String.join(" ", parts[2], parts[3], parts[4])) : path;
                for (int j = 2; j <= 4; j++)
                    assert Double.isFinite(Double.parseDouble(parts[j].substring(1)));
                if (name.equals("ring"))
                    assert line.contains(i % 2 == 0 ? "[0.08f,0.42f,1.0f]" : "[1.0f,0.8f,0.1f]");
            }
        }
        assert step.getLast().equals(condition + ticks + ".. run kill @s");
    }

    static String text(JarFile jar, String path) throws Exception {
        var entry = Objects.requireNonNull(jar.getEntry(path), path);
        try (var in = jar.getInputStream(entry)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** Pattern recipes and item names, which only the mod jars carry. */
    static void modResources(JarFile jar) throws Exception {
        Set<String> recipes = new TreeSet<>();
        jar.stream().map(JarEntry::getName)
            .filter(n -> n.startsWith("data/skybloom/recipe/") && !n.endsWith("/"))
            .forEach(recipes::add);
        assert recipes.size() == 19 : recipes;
        for (Patterns.Pattern p : Patterns.ALL) {
            String recipe = text(jar, "data/skybloom/recipe/" + p.key() + "_pattern.json").strip();
            assert recipe.equals("{\"type\":\"minecraft:crafting_shapeless\",\"category\":\"misc\",\"ingredients\":["
                + "{\"item\":\"minecraft:paper\"},{\"item\":\"minecraft:gunpowder\"},{\"item\":\"" + p.clueItemId()
                + "\"}],\"result\":{\"id\":\"skybloom:" + p.key() + "_pattern\",\"count\":1}}") : recipe;
        }
        for (String kind : List.of("star", "star_fade", "rocket"))
            assert text(jar, "data/skybloom/recipe/" + kind + ".json").strip()
                .equals("{\"type\":\"skybloom:" + kind + "\",\"category\":\"misc\"}") : kind;
        String unlock = text(jar, "data/skybloom/advancement/recipes/patterns.json");
        Set<String> english = lang(jar, "en_us"), swedish = lang(jar, "sv_se");
        assert english.equals(swedish) : "the languages name different things";
        for (Patterns.Pattern p : Patterns.ALL) {
            assert unlock.contains("\"" + p.itemId() + "\"") : p;
            assert english.contains("item.skybloom." + p.key() + "_pattern") && english.contains("shape.skybloom." + p.key()) : p;
            item(jar, p.key() + "_pattern", p.key() + "_pattern");
        }
        assert text(jar, "assets/skybloom/lang/en_us.json")
            .contains("  \"item.skybloom.double_ring_pattern\": \"Double Ring Pattern\",");
        item(jar, "star", "star", "star_overlay");
        item(jar, "rocket", "rocket");
        assert text(jar, "assets/skybloom/particles/spark.json").contains("[\"minecraft:spark_7\",");
        assert jar.getEntry("assets/skybloom/PatternIcons.java") == null && jar.getEntry("assets/skybloom/preview") == null;
    }

    static Set<String> lang(JarFile jar, String code) throws Exception {
        List<String> lines = text(jar, "assets/skybloom/lang/" + code + ".json").strip().lines().toList();
        assert lines.getFirst().equals("{") && lines.getLast().equals("}") : lines;
        Set<String> keys = new TreeSet<>();
        for (int i = 1; i < lines.size() - 1; i++) {
            String line = lines.get(i).strip();
            assert line.matches("\"[A-Za-z_.]+\": \"[^\"]+\"" + (i < lines.size() - 2 ? "," : "")) : line;
            assert keys.add(line.substring(1, line.indexOf("\":"))) : "duplicate " + line;
        }
        assert keys.size() == 38 : keys;
        return keys;
    }

    /** An item without its model or texture shows up as a black and purple square. */
    static void item(JarFile jar, String model, String... textures) throws Exception {
        String json = text(jar, "assets/skybloom/models/item/" + model + ".json");
        for (String texture : textures) {
            assert json.contains("\"skybloom:item/" + texture + "\"") : json;
            try (var in = jar.getInputStream(Objects.requireNonNull(
                    jar.getEntry("assets/skybloom/textures/item/" + texture + ".png"), texture))) {
                var image = javax.imageio.ImageIO.read(in);
                assert image.getWidth() == 16 && image.getHeight() == 16 : texture;
            }
        }
    }

    /** The standalone data pack must load on a vanilla server: nothing may name Skybloom items. */
    static void vanillaPack(Path pack) throws Exception {
        assert Files.isRegularFile(pack.resolve("pack.mcmeta")) : pack;
        assert !Files.exists(pack.resolve("assets")) : "assets in the data pack";
        try (var files = Files.walk(pack)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                String rel = pack.relativize(file).toString().replace('\\', '/');
                assert !rel.contains("/recipe/") && !rel.contains("/recipes/") : rel;
                assert !rel.contains("/lang/") : rel;
                // Function ids such as skybloom:ring/start are fine; item ids in JSON are not.
                String content = Files.readString(file);
                assert !content.contains("\"skybloom:star\"") && !content.contains("\"skybloom:rocket\"")
                    && !content.contains("_pattern\"") && !content.contains(" skybloom:star ")
                    && !content.contains(" skybloom:rocket ") : rel;
            }
        }
    }

    /** Usage: {@code PackTest <mod jar> [<generated data pack dir>]}. */
    public static void main(String[] args) throws Exception {
        if (args.length > 1) vanillaPack(Path.of(args[1]));
        try (var jar = new JarFile(args[0])) {
            modResources(jar);
            check(jar, "willow", "", 46, 24);
            check(jar, "ring", "ring/", 32, 32);
            check(jar, "palm", "palm/", 44, 12);
            check(jar, "peony", "peony/", 36, 64);
            assert read(jar, "advance").size() == 4;
        }
    }
}
