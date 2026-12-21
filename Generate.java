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
        StringJoiner unlocked = new StringJoiner(",");
        for (Patterns.Pattern p : Patterns.ALL) {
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
        write(root, "assets/skybloom/lang/en_us.json", lang(ENGLISH, "%s Pattern", "Skybloom Star",
            "Skybloom Rocket", "Finale Rocket", "Reusable: you keep it when you craft a star", "Stage %s"));
        write(root, "assets/skybloom/lang/sv_se.json", lang(SWEDISH, "M\u00f6nster: %s", "Skybloom-stj\u00e4rna",
            "Skybloom-raket", "Finalraket", "\u00c5teranv\u00e4ndbart: du beh\u00e5ller det n\u00e4r du g\u00f6r en stj\u00e4rna",
            "Steg %s"));
    }

    static final List<String> ENGLISH = Patterns.ALL.stream()
        .map(p -> p.displayName().replace(" Pattern", "")).toList();
    static final List<String> SWEDISH = List.of("T\u00e5rpil", "Ring", "Palm", "Pion", "Spiral", "Saturnus",
        "Dubbelring", "Helix", "Komet", "Crossette", "Stj\u00e4rna", "Blomma", "Regn", "Sn\u00f6flinga",
        "Maskros", "Hj\u00e4rta");

    static String lang(List<String> shapes, String pattern, String star, String rocket, String finale,
                       String reusable, String stage) {
        StringJoiner lang = new StringJoiner(",\n", "{\n", "\n}");
        for (Patterns.Pattern p : Patterns.ALL) {
            String shape = shapes.get(p.id());
            lang.add("  " + quote(p.translationKey()) + ": " + quote(pattern.formatted(shape)));
            lang.add("  " + quote("shape.skybloom." + p.key()) + ": " + quote(shape));
        }
        lang.add("  \"item.skybloom.star\": " + quote(star));
        lang.add("  \"item.skybloom.rocket\": " + quote(rocket));
        lang.add("  \"item.skybloom.rocket.finale\": " + quote(finale));
        lang.add("  \"tooltip.skybloom.reusable\": " + quote(reusable));
        lang.add("  \"tooltip.skybloom.stage\": " + quote(stage));
        lang.add("  \"itemGroup.skybloom\": \"Skybloom\"");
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
