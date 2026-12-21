import dev.skybloom.ParticleEngine;
import dev.skybloom.Colors;
import dev.skybloom.BurstSound;
import dev.skybloom.LaunchEvent;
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
        Path file = base.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content + "\n");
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

    public static void main(String[] args) throws Exception {
        base = Path.of(args[0]);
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
