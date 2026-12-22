package dev.skybloom;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * How one player wants to see and hear fireworks, kept in {@code config/skybloom-client.properties}.
 * Nothing here is sent to the server or changes what others see.
 *
 * @param reducedFlashes no flash when something bursts, no blinking sparks and gentler colors
 * @param distance       blocks from the player within which bursts are drawn
 * @param volume         percent of the usual volume of bursts
 * @param soundDelay     whether distant bursts are heard later than they are seen
 */
public record ClientSettings(boolean reducedFlashes, ParticleBudget.Amount particles, int distance, int volume, boolean soundDelay) {
    public static final String FILE = "skybloom-client.properties";
    public static final int MIN_DISTANCE = 32, DISTANCE_STEP = 16;
    /** The furthest the server tells anyone about a burst. */
    public static final int MAX_DISTANCE = 256;
    public static final ClientSettings DEFAULT = new ClientSettings(false, ParticleBudget.Amount.MINECRAFT, MAX_DISTANCE, 100, true);

    private static volatile ClientSettings current = DEFAULT;

    public ClientSettings {
        if (particles == null) throw new NullPointerException("particles");
        distance = Math.clamp(distance, MIN_DISTANCE, MAX_DISTANCE);
        volume = Math.clamp(volume, 0, 100);
    }

    public static ClientSettings current() {
        return current;
    }

    public static void use(ClientSettings settings) {
        if (settings == null) throw new NullPointerException("settings");
        current = settings;
    }

    public ClientSettings withReducedFlashes(boolean on) {
        return new ClientSettings(on, particles, distance, volume, soundDelay);
    }

    public ClientSettings withParticles(ParticleBudget.Amount amount) {
        return new ClientSettings(reducedFlashes, amount, distance, volume, soundDelay);
    }

    public ClientSettings withDistance(int blocks) {
        return new ClientSettings(reducedFlashes, particles, blocks, volume, soundDelay);
    }

    public ClientSettings withVolume(int percent) {
        return new ClientSettings(reducedFlashes, particles, distance, percent, soundDelay);
    }

    public ClientSettings withSoundDelay(boolean on) {
        return new ClientSettings(reducedFlashes, particles, distance, volume, on);
    }

    /** A color as bright as the player wants it. */
    int color(int rgb) {
        if (!reducedFlashes) return rgb;
        return (rgb >> 16 & 255) * 7 / 10 << 16 | (rgb >> 8 & 255) * 7 / 10 << 8 | (rgb & 255) * 7 / 10;
    }

    /**
     * How loud the game must play a sound without its own falloff to get this player's share of the
     * usual volume. Turning down the volume itself would instead make it silent a few blocks away.
     */
    public float gain(BurstSound sound, double blocks) {
        double reach = 16 * Math.max(1, sound.volume());
        return (float) (Math.clamp(1 - blocks / reach, 0, 1) * Math.min(1, sound.volume()) * volume / 100);
    }

    /**
     * Reads settings; whatever is missing or wrong keeps its default, so one mistake in the file
     * does not turn off the rest.
     *
     * @param problems gets one line per wrong value
     */
    static ClientSettings parse(Properties values, List<String> problems) {
        ParticleBudget.Amount amount = DEFAULT.particles;
        String wanted = values.getProperty("particles");
        if (wanted != null) {
            amount = ParticleBudget.Amount.byKey(wanted.strip());
            if (amount == null) {
                problems.add("particles: " + wanted);
                amount = DEFAULT.particles;
            }
        }
        return new ClientSettings(yes(values, "reduced_flashes", DEFAULT.reducedFlashes, problems), amount,
            number(values, "draw_distance", MIN_DISTANCE, MAX_DISTANCE, DEFAULT.distance, problems),
            number(values, "burst_volume", 0, 100, DEFAULT.volume, problems),
            yes(values, "sound_delay", DEFAULT.soundDelay, problems));
    }

    private static boolean yes(Properties values, String key, boolean usual, List<String> problems) {
        String value = values.getProperty(key);
        if (value == null) return usual;
        if (value.strip().equalsIgnoreCase("true")) return true;
        if (value.strip().equalsIgnoreCase("false")) return false;
        problems.add(key + ": " + value);
        return usual;
    }

    private static int number(Properties values, String key, int min, int max, int usual, List<String> problems) {
        String value = values.getProperty(key);
        if (value == null) return usual;
        try {
            int number = Integer.parseInt(value.strip());
            if (number >= min && number <= max) return number;
        } catch (NumberFormatException e) {
            // Told below.
        }
        problems.add(key + ": " + value);
        return usual;
    }

    /** The whole file, with what each line means. */
    String text() {
        return """
            # Skybloom: how you see and hear fireworks. Only for this computer.
            # Easier to change in the game, with /skybloomclient settings.

            # true for no flashes, no blinking sparks and gentler colors.
            reduced_flashes=%s

            # How many sparks: minecraft (follows the particle setting in Video Settings), low, medium or high.
            particles=%s

            # Bursts further away than this many blocks are not drawn, %d to %d.
            draw_distance=%d

            # Volume of bursts in percent, 0 to 100.
            burst_volume=%d

            # true to hear distant bursts later than you see them.
            sound_delay=%s
            """.formatted(reducedFlashes, particles.key(), MIN_DISTANCE, MAX_DISTANCE, distance, volume, soundDelay);
    }

    /** Uses the file, or writes one if there is none. Returns what was wrong with it; it is left as it is then. */
    public static List<String> load(Path file) {
        List<String> problems = new ArrayList<>();
        current = DEFAULT;
        try {
            if (Files.notExists(file)) {
                current.save(file);
                return problems;
            }
            Properties values = new Properties();
            try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                values.load(in);
            }
            current = parse(values, problems);
        } catch (IOException | IllegalArgumentException e) {
            problems.add(e.toString());
        }
        return problems;
    }

    /** Replaces the file in one step, so a crash cannot leave half of it. */
    public void save(Path file) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        Path fresh = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(fresh, text(), StandardCharsets.UTF_8);
        Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
