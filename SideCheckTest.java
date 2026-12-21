import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import javax.tools.*;

class SideCheckTest {
    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("sidecheck");
        try {
            var sources = Map.of(
                "net/minecraft/client/Minecraft.java", "package net.minecraft.client; public class Minecraft {}",
                "dev/skybloom/fabric/client/Hud.java",
                    "package dev.skybloom.fabric.client; public class Hud { net.minecraft.client.Minecraft mc; public static void show() {} }",
                "dev/skybloom/fabric/Server.java", "package dev.skybloom.fabric; public class Server { String s = \"net.minecraft.client\"; }",
                "dev/skybloom/fabric/Field.java", "package dev.skybloom.fabric; public class Field { net.minecraft.client.Minecraft mc; }",
                "dev/skybloom/fabric/Call.java", "package dev.skybloom.fabric; public class Call { void run() { dev.skybloom.fabric.client.Hud.show(); } }",
                "dev/skybloom/fabric/Lambda.java", "package dev.skybloom.fabric; public class Lambda { Runnable r = () -> dev.skybloom.fabric.client.Hud.show(); }",
                "dev/skybloom/fabric/Signature.java", "package dev.skybloom.fabric; public class Signature { void take(java.util.List<dev.skybloom.fabric.client.Hud[]> h) {} }");
            var files = new ArrayList<String>();
            for (var e : sources.entrySet()) {
                Path p = dir.resolve("src").resolve(e.getKey());
                Files.createDirectories(p.getParent());
                Files.writeString(p, e.getValue());
                files.add(p.toString());
            }
            Path out = Files.createDirectories(dir.resolve("out"));
            var args2 = new ArrayList<>(List.of("-d", out.toString()));
            args2.addAll(files);
            assert ToolProvider.getSystemJavaCompiler().run(null, null, null, args2.toArray(String[]::new)) == 0;

            File jar = dir.resolve("test.jar").toFile();
            try (var jo = new JarOutputStream(new FileOutputStream(jar));
                 var walk = Files.walk(out)) {
                for (Path p : walk.filter(Files::isRegularFile).toList()) {
                    jo.putNextEntry(new JarEntry(out.relativize(p).toString().replace('\\', '/')));
                    jo.write(Files.readAllBytes(p));
                    jo.closeEntry();
                }
            }

            var found = SideCheck.violations(jar, "fabric");
            var classes = new TreeSet<String>();
            for (String line : found) classes.add(line.substring(0, line.indexOf(" -> ")));
            // The stub vanilla class sits outside our client package, so it is flagged too; real jars never contain it.
            assert classes.equals(new TreeSet<>(List.of(
                "dev/skybloom/fabric/Call.class", "dev/skybloom/fabric/Field.class",
                "dev/skybloom/fabric/Lambda.class", "dev/skybloom/fabric/Signature.class",
                "net/minecraft/client/Minecraft.class"))) : classes;
            // A different loader's client package is not exempt.
            assert SideCheck.violations(jar, "neoforge").stream().anyMatch(l -> l.startsWith("dev/skybloom/fabric/client/Hud.class"));
            System.out.println("SideCheckTest passed");
        } finally {
            try (var walk = Files.walk(dir)) {
                walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
    }
}
