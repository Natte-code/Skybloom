import dev.skybloom.Noise;
import java.nio.file.Path;
import java.util.StringJoiner;

/** The list of Skybloom's own sounds. They point to vanilla's; there are no recordings in the mod. */
class SoundResources {
    static void write(Path root) throws Exception {
        StringJoiner sounds = new StringJoiner(",\n", "{\n", "\n}");
        for (Noise noise : Noise.values()) sounds.add("  " + Generate.quote(noise.path) + ": {\"subtitle\":" + Generate.quote(noise.subtitleKey())
            + ",\"sounds\":[{\"name\":\"minecraft:" + noise.vanilla + "\",\"type\":\"event\"}]}");
        Generate.write(root, "assets/skybloom/sounds.json", sounds.toString());
    }

    static void texts(StringJoiner lang) {
        for (Noise noise : Noise.values()) lang.add("  " + Generate.quote(noise.subtitleKey()) + ": " + Generate.quote(noise.subtitle));
    }
}
