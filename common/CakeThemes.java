package dev.skybloom;

import java.util.List;
import java.util.Set;

/** The finished cakes found in chests, before data packs change them. Colors are chosen to match. */
public final class CakeThemes {
    private static final int WHITE = 0, ORANGE = 1, MAGENTA = 2, LIGHT_BLUE = 3, YELLOW = 4, LIME = 5,
        PINK = 6, CYAN = 9, PURPLE = 10, BLUE = 11, GREEN = 13, RED = 14;
    private static final Set<Modifier> PLAIN = Set.of(), TRAIL = Set.of(Modifier.TRAIL), TWINKLE = Set.of(Modifier.TWINKLE);

    /** @param weight how often, compared with others of the same rarity */
    public record Theme(Cake cake, int weight, String english, String swedish) {}

    public static final List<Theme> ALL = List.of(
        // Common: one or two effects and no finale.
        theme("meadow", 10, "Meadow", "\u00c4ng", Cake.Rarity.COMMON, Cake.Aim.UP, Cake.Finale.NONE,
            star(Shapes.PEONY, PLAIN, LIME, YELLOW), star(Shapes.PEONY, PLAIN, PINK, WHITE)),
        theme("campfire", 10, "Campfire", "L\u00e4gereld", Cake.Rarity.COMMON, Cake.Aim.UP, Cake.Finale.NONE,
            star(Shapes.PEONY, PLAIN, ORANGE, RED), star(Shapes.RING, PLAIN, YELLOW)),
        theme("harbor", 10, "Harbor", "Hamn", Cake.Rarity.COMMON, Cake.Aim.V, Cake.Finale.NONE,
            star(Shapes.PEONY, PLAIN, BLUE, WHITE), star(Shapes.COMET, PLAIN, LIGHT_BLUE)),
        theme("orchard", 10, "Orchard", "Frukttr\u00e4dg\u00e5rd", Cake.Rarity.COMMON, Cake.Aim.UP, Cake.Finale.NONE,
            star(Shapes.PALM, PLAIN, GREEN, LIME), star(Shapes.PEONY, PLAIN, RED)),
        // Uncommon: two or three effects and a small finale.
        theme("fair", 10, "Fair", "Tivoli", Cake.Rarity.UNCOMMON, Cake.Aim.ZIGZAG, Cake.Finale.BURST,
            star(Shapes.DOUBLE_RING, PLAIN, LIME, MAGENTA), star(Shapes.PEONY, PLAIN, YELLOW, RED), star(Shapes.SPIRAL, PLAIN, CYAN, PINK)),
        theme("miners_lamp", 10, "Miner's Lamp", "Gruvlampa", Cake.Rarity.UNCOMMON, Cake.Aim.FAN, Cake.Finale.BURST,
            star(Shapes.DANDELION, PLAIN, YELLOW, WHITE), star(Shapes.COMET, PLAIN, ORANGE)),
        theme("lagoon", 10, "Lagoon", "Lagun", Cake.Rarity.UNCOMMON, Cake.Aim.V, Cake.Finale.BURST,
            star(Shapes.RAIN, PLAIN, CYAN, LIGHT_BLUE), star(Shapes.RING, PLAIN, WHITE), star(Shapes.PALM, PLAIN, LIME)),
        // Rare: trails, twinkles and fans.
        theme("golden_rain", 10, "Golden Rain", "Guldregn", Cake.Rarity.RARE, Cake.Aim.FAN, Cake.Finale.BURST,
            star(Shapes.WILLOW, TRAIL, YELLOW, ORANGE), star(Shapes.PALM, TRAIL, YELLOW), star(Shapes.DANDELION, TWINKLE, YELLOW, WHITE)),
        theme("winter_night", 10, "Winter Night", "Vinternatt", Cake.Rarity.RARE, Cake.Aim.ZIGZAG, Cake.Finale.BURST,
            star(Shapes.SNOWFLAKE, TWINKLE, WHITE, LIGHT_BLUE), star(Shapes.COMET, TRAIL, WHITE), star(Shapes.PEONY, TWINKLE, BLUE, CYAN)),
        theme("jungle", 10, "Jungle", "Djungel", Cake.Rarity.RARE, Cake.Aim.FAN, Cake.Finale.BURST,
            star(Shapes.PALM, TRAIL, GREEN, LIME), star(Shapes.FLOWER, PLAIN, MAGENTA, YELLOW), star(Shapes.CROSSETTE, PLAIN, ORANGE)),
        // Epic: four effects in one set of colors and a grand finale.
        theme("love", 10, "Love", "K\u00e4rlek", Cake.Rarity.EPIC, Cake.Aim.FAN, Cake.Finale.GRAND,
            star(Shapes.HEART, PLAIN, RED, PINK), star(Shapes.RING, PLAIN, PINK), star(Shapes.FLOWER, TWINKLE, MAGENTA, PINK), star(Shapes.PEONY, TWINKLE, RED, WHITE)),
        theme("fortress", 10, "Fortress", "F\u00e4stning", Cake.Rarity.EPIC, Cake.Aim.V, Cake.Finale.GRAND,
            star(Shapes.CROSSETTE, TWINKLE, RED, ORANGE), star(Shapes.WILLOW, TRAIL, ORANGE), star(Shapes.SPIRAL, PLAIN, YELLOW, RED), star(Shapes.DANDELION, TWINKLE, WHITE)),
        theme("deep_sea", 10, "Deep Sea", "Djuphav", Cake.Rarity.EPIC, Cake.Aim.ZIGZAG, Cake.Finale.GRAND,
            star(Shapes.HELIX, PLAIN, CYAN, BLUE), star(Shapes.RAIN, TRAIL, LIGHT_BLUE), star(Shapes.SATURN, PLAIN, CYAN, WHITE), star(Shapes.PEONY, TWINKLE, BLUE, PURPLE)),
        // Legendary: named shows that cannot be crafted.
        theme("northern_lights", 10, "Northern Lights", "Norrsken", Cake.Rarity.LEGENDARY, Cake.Aim.ZIGZAG, Cake.Finale.GRAND,
            star(Shapes.WILLOW, Set.of(Modifier.TRAIL, Modifier.TWINKLE), LIME, CYAN), star(Shapes.SPIRAL, TWINKLE, CYAN, PURPLE),
            star(Shapes.HELIX, TRAIL, LIME, MAGENTA), star(Shapes.STAR, TWINKLE, WHITE, LIGHT_BLUE)),
        theme("dragons_farewell", 10, "Dragon's Farewell", "Drakens farv\u00e4l", Cake.Rarity.LEGENDARY, Cake.Aim.V, Cake.Finale.GRAND,
            star(Shapes.COMET, TRAIL, PURPLE, MAGENTA), star(Shapes.CROSSETTE, TWINKLE, MAGENTA, WHITE),
            star(Shapes.SATURN, TWINKLE, PURPLE, PINK), star(Shapes.WILLOW, Set.of(Modifier.TRAIL, Modifier.TWINKLE), PURPLE)),
        theme("midsummer", 10, "Midsummer", "Midsommar", Cake.Rarity.LEGENDARY, Cake.Aim.FAN, Cake.Finale.GRAND,
            star(Shapes.FLOWER, TWINKLE, BLUE, YELLOW), star(Shapes.DANDELION, TWINKLE, YELLOW, WHITE),
            star(Shapes.DOUBLE_RING, PLAIN, BLUE, YELLOW), star(Shapes.WILLOW, Set.of(Modifier.TRAIL, Modifier.TWINKLE), YELLOW)));

    private CakeThemes() {}

    private static Theme theme(String name, int weight, String english, String swedish, Cake.Rarity rarity,
                               Cake.Aim aim, Cake.Finale finale, Star... stars) {
        return new Theme(new Cake(List.of(stars), aim, finale, rarity, name), weight, english, swedish);
    }

    private static Star star(int shape, Set<Modifier> modifiers, Integer... colors) {
        return new Star(shape, List.of(colors), List.of(), Distribution.MIXED, modifiers);
    }
}
