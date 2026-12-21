package dev.skybloom.fabric;

import dev.skybloom.CakeLoot;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Properties;

/** The server's {@code config/skybloom.properties}. A bad file is reported and left alone. */
final class CakeSettings {
    private static volatile CakeLoot.Settings current = CakeLoot.Settings.DEFAULT;

    private CakeSettings() {}

    static CakeLoot.Settings current() {
        return current;
    }

    static void load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("skybloom.properties");
        try {
            if (Files.notExists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, CakeLoot.defaultFile(), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
            }
            Properties values = new Properties();
            try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                values.load(in);
            }
            current = CakeLoot.Settings.parse(values);
        } catch (IOException | IllegalArgumentException e) {
            current = CakeLoot.Settings.DEFAULT;
            System.getLogger("Skybloom").log(System.Logger.Level.WARNING, "Skybloom: using default settings, cannot read " + file, e);
        }
    }
}
