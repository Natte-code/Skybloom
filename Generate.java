import dev.skybloom.Ring;
import dev.skybloom.Willow;
import java.nio.file.*;
import java.util.*;

class Generate {
    static Path base;

    static void write(String name, String content) throws Exception {
        Path file = base.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content + "\n");
    }

    static void function(String name, String commands) throws Exception {
        write("data/skybloom/function/" + name + ".mcfunction", commands);
    }

    interface Particle {
        String at(int index, int tick);
    }

    static String dust(String color, double scale, double x, double y, double z) {
        return String.format(Locale.ROOT,
            "particle minecraft:dust{color:%s,scale:%.3ff} ~%.3f ~%.3f ~%.3f 0 0 0 0 1 force @a[distance=..80]",
            color, scale, x, y, z);
    }

    static String willow(int index, int tick) {
        Willow p = Willow.tip(index, tick);
        double life = 1.0 - (double) tick / Willow.TICKS;
        String color = String.format(Locale.ROOT, "[1.0f,%.3ff,%.3ff]", .28 + .63 * life, .04 + .36 * life);
        return dust(color, .55 + life, p.x(), p.y(), p.z());
    }

    static String ring(int index, int tick) {
        Ring p = Ring.tip(index, tick);
        String color = index % 2 == 0 ? "[0.08f,0.42f,1.0f]" : "[1.0f,0.8f,0.1f]";
        return dust(color, 1.65 - 1.1 * tick / Ring.TICKS, p.x(), p.y(), p.z());
    }

    record Effect(String name, String prefix, int ticks, int tips, String opening, Particle particle) {
        void generate(StringJoiner load, StringJoiner tick) throws Exception {
            String objective = "sb." + name;
            String tag = "skybloom." + name;
            load.add("scoreboard objectives add " + objective + " dummy");
            function(name, "execute positioned ~ ~18 ~ summon minecraft:marker run function skybloom:" + prefix + "start");
            function(prefix + "start", "tag @s add " + tag + "\nscoreboard players set @s " + objective + " 0\n" + opening);
            for (String dimension : List.of("overworld", "the_nether", "the_end"))
                tick.add("execute in minecraft:" + dimension + " as @e[type=minecraft:marker,tag=" + tag
                    + ",distance=0..] at @s run function skybloom:" + prefix + "step");

            StringJoiner step = new StringJoiner("\n");
            step.add("scoreboard players add @s " + objective + " 1");
            String condition = "execute if score @s " + objective + " matches ";
            for (int t = 1; t <= ticks; t++) {
                String path = prefix + "frame/" + t;
                step.add(condition + t + " run function skybloom:" + path);
                StringJoiner frame = new StringJoiner("\n");
                for (int i = 0; i < tips; i++) frame.add(particle.at(i, t));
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
        StringJoiner tick = new StringJoiner("\n");
        // Preserve the original Willow paths and scoreboard across reloads.
        new Effect("willow", "", Willow.TICKS, Willow.BRANCHES, """
            playsound minecraft:entity.firework_rocket.large_blast ambient @a[distance=..64] ~ ~ ~ 4 0.9
            particle minecraft:flash ~ ~ ~ 0 0 0 0 1 force
            """.stripTrailing(), Generate::willow).generate(load, tick);
        new Effect("ring", "ring/", Ring.TICKS, Ring.TIPS,
            "playsound minecraft:entity.firework_rocket.blast ambient @a[distance=..64] ~ ~ ~ 4 1.2",
            Generate::ring).generate(load, tick);
        function("load", load.toString());
        function("tick", tick.toString());
    }
}
