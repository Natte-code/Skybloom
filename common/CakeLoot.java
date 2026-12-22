package dev.skybloom;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Properties;
import java.util.function.DoubleSupplier;

/**
 * Which chests may hold a cake, how often, and how rare and big it is. What is inside comes from
 * the loot tables {@code skybloom:cakes/<rarity>}, which data packs can replace.
 */
public final class CakeLoot {
    /** Kinds of places. The weights are for common, uncommon, rare, epic and legendary. */
    public enum Source {
        VILLAGE(0.08, 80, 20, 0, 0, 0, "village/"),
        SHIPWRECK(0.15, 75, 25, 0, 0, 0, "shipwreck_"),
        MINESHAFT(0.15, 45, 45, 10, 0, 0, "abandoned_mineshaft"),
        DUNGEON(0.2, 35, 50, 15, 0, 0, "simple_dungeon"),
        DESERT_TEMPLE(0.25, 15, 40, 40, 5, 0, "desert_pyramid"),
        JUNGLE_TEMPLE(0.3, 15, 40, 40, 5, 0, "jungle_temple"),
        STRONGHOLD(0.2, 0, 25, 45, 30, 0, "stronghold_"),
        BASTION(0.15, 0, 20, 45, 34, 1, "bastion_"),
        END_CITY(0.2, 0, 0, 40, 50, 10, "end_city_treasure"),
        ANCIENT_CITY(0.15, 0, 0, 40, 50, 10, "ancient_city"),
        /** The pyrotechnician's own chest, {@link Workshop#CHEST}. */
        WORKSHOP(0.3, 60, 30, 10, 0, 0, "village/pyrotechnician");

        final double chance;
        final double[] rarities;
        private final String path;

        Source(double chance, double common, double uncommon, double rare, double epic, double legendary, String path) {
            this.chance = chance;
            rarities = new double[] {common, uncommon, rare, epic, legendary};
            this.path = path;
        }
    }

    /** Bigger boxes are harder to find, whatever the rarity. */
    private static final double[] SIZES = {50, 28, 16, 6};

    public record Found(Cake.Size size, Cake.Rarity rarity) {}

    /** The server's settings. Every rate is a factor: 0 is never, 1 as intended, 2 twice as often. */
    public record Settings(boolean enabled, double rate, List<Double> rarities, List<Double> sizes, List<Boolean> sources) {
        public static final Settings DEFAULT = parse(new Properties());
        private static final double MAX = 100;

        /** Missing and malformed values count as their default, so a typo never empties the rest. */
        public static Settings parse(Properties file) {
            return new Settings(flag(file, "loot.enabled"), factor(file, "loot.rate"),
                java.util.Arrays.stream(Cake.Rarity.values()).map(r -> factor(file, "loot.rarity." + Cake.name(r))).toList(),
                java.util.Arrays.stream(Cake.Size.values()).map(s -> factor(file, "loot.size." + Cake.name(s))).toList(),
                java.util.Arrays.stream(Source.values()).map(s -> flag(file, "loot.in." + Cake.name(s))).toList());
        }

        private static boolean flag(Properties file, String key) {
            return !file.getProperty(key, "true").strip().equalsIgnoreCase("false");
        }

        private static double factor(Properties file, String key) {
            try {
                double value = Double.parseDouble(file.getProperty(key, "1").strip());
                return value >= 0 && value <= MAX ? value : 1;
            } catch (NumberFormatException e) {
                return 1;
            }
        }
    }

    /** The file as it is first written. */
    public static String defaultFile() {
        StringBuilder text = new StringBuilder("""
            # Skybloom settings. Read when the server starts and on /reload.
            # They apply to chests nobody has opened yet. In multiplayer the server's file counts.

            # Whether firework cakes are found in chests at all.
            loot.enabled=true
            # How often: 0.5 is half as often, 2 is twice as often.
            loot.rate=1

            # The same for each rarity ...
            """);
        for (Cake.Rarity r : Cake.Rarity.values()) text.append("loot.rarity.").append(Cake.name(r)).append("=1\n");
        text.append("# ... and each size: 9, 16, 25 and 49 shots.\n");
        for (Cake.Size s : Cake.Size.values()) text.append("loot.size.").append(Cake.name(s)).append("=1\n");
        text.append("\n# Where cakes may be found.\n");
        for (Source s : Source.values()) text.append("loot.in.").append(Cake.name(s)).append("=true\n");
        return text.toString();
    }

    private CakeLoot() {}

    /** The kind of place a loot table belongs to, or empty if cakes are never found there. */
    public static Optional<Source> source(String table) {
        if (table.equals(Workshop.CHEST)) return Optional.of(Source.WORKSHOP);
        String chests = "minecraft:chests/";
        if (!table.startsWith(chests)) return Optional.empty();
        String path = table.substring(chests.length()).toLowerCase(Locale.ROOT);
        // The temple's dispensers hold arrows, not treasure.
        if (path.endsWith("_dispenser")) return Optional.empty();
        for (Source source : Source.values()) if (path.startsWith(source.path)) return Optional.of(source);
        return Optional.empty();
    }

    /**
     * What one chest holds. The factors of a rarity and a size change the chance itself, so
     * turning legendary cakes off does not make the others more common.
     *
     * @param random numbers in {@code [0, 1)}
     */
    public static Optional<Found> roll(Source source, Settings settings, DoubleSupplier random) {
        if (!settings.enabled || !settings.sources.get(source.ordinal())) return Optional.empty();
        double[] chances = new double[source.rarities.length * SIZES.length];
        double total = 0;
        for (int r = 0; r < source.rarities.length; r++) {
            for (int s = 0; s < SIZES.length; s++) {
                total += chances[r * SIZES.length + s] = source.chance * settings.rate * source.rarities[r] / 100
                    * settings.rarities.get(r) * SIZES[s] / 100 * settings.sizes.get(s);
            }
        }
        // More than certain is still one cake, with the same mix.
        double at = random.getAsDouble() * Math.max(1, total);
        for (int i = 0; i < chances.length; i++) {
            at -= chances[i];
            if (at < 0) return Optional.of(new Found(Cake.Size.values()[i % SIZES.length], Cake.Rarity.values()[i / SIZES.length]));
        }
        return Optional.empty();
    }
}
