package dev.skybloom.neoforge;

import com.mojang.logging.LogUtils;
import dev.skybloom.CakeLoot;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Properties;

/** The server's {@code config/skybloom.properties}, read when it starts and on /reload. */
final class CakeSettings {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile CakeLoot.Settings current = CakeLoot.Settings.DEFAULT;

    private CakeSettings() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(ServerAboutToStartEvent.class, event -> load());
        // Without a player it is a reload and not someone joining.
        NeoForge.EVENT_BUS.addListener(OnDatapackSyncEvent.class, event -> {
            if (event.getPlayer() == null) load();
        });
    }

    static CakeLoot.Settings current() {
        return current;
    }

    private static void load() {
        Path file = FMLPaths.CONFIGDIR.get().resolve("skybloom.properties");
        try {
            if (Files.notExists(file)) Files.writeString(file, CakeLoot.defaultFile(), StandardOpenOption.CREATE_NEW);
            Properties values = new Properties();
            try (Reader in = Files.newBufferedReader(file)) {
                values.load(in);
            }
            current = CakeLoot.Settings.parse(values);
        } catch (IOException | IllegalArgumentException e) {
            LOGGER.warn("Skybloom: cannot use {}, so the default settings apply", file, e);
            current = CakeLoot.Settings.DEFAULT;
        }
    }
}
