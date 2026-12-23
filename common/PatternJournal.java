package dev.skybloom;

import java.util.List;
import java.util.Set;
import java.util.HashSet;

/** The vanilla collection criteria are the journal's persistent per-player storage. */
public record PatternJournal(Set<String> discovered) {
    public static final String COLLECTION = "master_of_the_skies";
    public static final int TRADE_COST = 6;
    public static final float CHANCE = 0.18f;

    public PatternJournal {
        discovered = Set.copyOf(discovered);
    }

    public static PatternJournal read(Iterable<String> criteria) {
        var set = new HashSet<String>();
        criteria.forEach(set::add);
        set.retainAll(Patterns.ALL.stream().map(Patterns.Pattern::key).toList());
        return new PatternJournal(set);
    }

    /** One bit for each pattern found, for the wire. */
    public int bits() {
        int bits = 0;
        for (Patterns.Pattern pattern : Patterns.ALL) if (discovered.contains(pattern.key())) bits |= 1 << pattern.id();
        return bits;
    }

    public static PatternJournal of(int bits) {
        return read(Patterns.ALL.stream().filter(pattern -> (bits >> pattern.id() & 1) != 0).map(Patterns.Pattern::key).toList());
    }

    public String rank() {
        int count = discovered.size();
        if (count == Patterns.COUNT) return "grand_master";
        // All there were at first; whoever had those keeps the rank.
        if (count >= 24) return "master";
        if (count >= 8) return "artisan";
        if (count >= 4) return "apprentice";
        return "beginner";
    }

    /** Found in structures, see {@link #treasure}, and not sold by anyone. */
    public static final Set<Integer> TREASURES = Set.of(Patterns.HELIX, Patterns.JELLYFISH, Patterns.ECHO,
        Patterns.DRAGON, Patterns.VOLCANO, Patterns.MOON);

    public static int treasure(String table) {
        return switch (table) {
            case "minecraft:chests/end_city_treasure" -> Patterns.HELIX;
            case "minecraft:chests/shipwreck_treasure" -> Patterns.JELLYFISH;
            case "minecraft:chests/ancient_city" -> Patterns.ECHO;
            case "minecraft:chests/stronghold_library" -> Patterns.DRAGON;
            case "minecraft:chests/nether_bridge" -> Patterns.VOLCANO;
            case "minecraft:chests/desert_pyramid" -> Patterns.MOON;
            default -> -1;
        };
    }

    public static final List<Integer> TRADES = List.of(Patterns.FLOWER, Patterns.STAR, Patterns.RAIN);
}
