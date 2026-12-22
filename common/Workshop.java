package dev.skybloom;

import java.util.List;

/** The pyrotechnician's workshop in villages: where it is built and how often. The buildings themselves are generated files. */
public final class Workshop {
    /** Loot table of its chest. {@link CakeLoot} may add a cake. */
    public static final String CHEST = "skybloom:chests/village/pyrotechnician";
    /** As often as most vanilla workshops; a village's whole list weighs 65 to 87. */
    public static final int WEIGHT = 2;
    public static final List<String> VILLAGES = List.of("plains", "desert", "savanna", "snowy", "taiga");

    /**
     * @param pool       the list of houses it joins
     * @param template   the building
     * @param processors what vanilla does to the houses of this list: moss, or the decay of an abandoned village
     */
    public record Place(String pool, String template, String processors) {}

    /** Every village, inhabited and abandoned. */
    public static final List<Place> PLACES = VILLAGES.stream().flatMap(village -> java.util.stream.Stream.of(
        new Place("minecraft:village/" + village + "/houses", template(village),
            village.equals("plains") || village.equals("taiga") ? "minecraft:mossify_10_percent" : "minecraft:empty"),
        new Place("minecraft:village/" + village + "/zombie/houses", template(village), "minecraft:zombie_" + village))).toList();

    private Workshop() {}

    public static String template(String village) {
        return "skybloom:village/" + village + "/pyrotechnician";
    }
}
