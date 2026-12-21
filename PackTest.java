import java.util.*;
import java.util.jar.*;
import java.nio.charset.StandardCharsets;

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

    public static void main(String[] args) throws Exception {
        try (var jar = new JarFile(args[0])) {
            check(jar, "willow", "", 46, 24);
            check(jar, "ring", "ring/", 32, 32);
            check(jar, "palm", "palm/", 44, 12);
            check(jar, "peony", "peony/", 36, 64);
            assert read(jar, "advance").size() == 4;
        }
    }
}
