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
    public static void main(String[] args) throws Exception {
        base = Path.of(args[0]);
        write("pack.mcmeta", """
            {"pack":{"pack_format":48,"description":"Skybloom | First Light"}}
            """);
        for (String tag : List.of("load","tick"))
            write("data/minecraft/tags/function/" + tag + ".json",
                "{\"values\":[\"skybloom:" + tag + "\"]}");
        function("load", "scoreboard objectives add sb.willow dummy");
        function("willow", "execute positioned ~ ~18 ~ summon minecraft:marker run function skybloom:start");
        function("start", """
            tag @s add skybloom.willow
            scoreboard players set @s sb.willow 0
            playsound minecraft:entity.firework_rocket.large_blast ambient @a[distance=..64] ~ ~ ~ 4 0.9
            particle minecraft:flash ~ ~ ~ 0 0 0 0 1 force
            """);
        StringJoiner tick = new StringJoiner("\n");
        for (String dimension : List.of("overworld", "the_nether", "the_end"))
            tick.add("execute in minecraft:" + dimension +
                " as @e[type=minecraft:marker,tag=skybloom.willow,distance=0..] at @s run function skybloom:step");
        function("tick", tick.toString());
        StringJoiner step = new StringJoiner("\n");
        step.add("scoreboard players add @s sb.willow 1");
        for (int t = 1; t <= Willow.TICKS; t++) {
            step.add("execute if score @s sb.willow matches " + t + " run function skybloom:frame/" + t);
            StringJoiner frame = new StringJoiner("\n");
            for (int i = 0; i < Willow.BRANCHES; i++) {
                Willow p = Willow.tip(i, t);
                double life = 1.0 - (double)t / Willow.TICKS;
                frame.add(String.format(Locale.ROOT,
                    "particle minecraft:dust{color:[1.0f,%.3ff,%.3ff],scale:%.3ff} ~%.3f ~%.3f ~%.3f 0 0 0 0 1 force @a[distance=..80]",
                    .28 + .63 * life, .04 + .36 * life, .55 + life, p.x(), p.y(), p.z()));
            }
            function("frame/" + t, frame.toString());
        }
        step.add("execute if score @s sb.willow matches " + Willow.TICKS + ".. run kill @s");
        function("step", step.toString());
    }
}
