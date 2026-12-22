package dev.skybloom;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;

/**
 * The villager who works at a Pyrotechnic Table: what is bought and sold at each level. Only raw
 * materials are bought and only finished things are sold. Nothing sold can be taken apart again, so
 * no discount can turn trading into free emeralds.
 */
public final class Pyrotechnician {
    /** Id of the profession and of its job site. */
    public static final String ID = "pyrotechnician";
    public static final String GIFT = "skybloom:gameplay/hero_of_the_village/" + ID + "_gift";
    public static final String EMERALD = "minecraft:emerald";
    public static final int LEVELS = 5;
    /** How much demand and reputation move a price, as for most vanilla trades. */
    public static final float PRICE_MULTIPLIER = 0.05f;

    /** @param design the {@link Star}, {@link Rocket} or {@link Cake} the item carries, or null */
    public record Goods(String item, int count, Object design) {}

    public record Trade(Goods pays, Goods gets) {}

    /**
     * One entry in a level's list; a villager gets two entries per level, as in vanilla.
     *
     * @param uses    trades before it must be restocked
     * @param xp      experience for the villager
     * @param choices one of these is picked for each villager
     */
    public record Offer(int level, int uses, int xp, List<Trade> choices) {
        /** @param random a number from 0 up to, but not including, its argument */
        public Trade pick(IntUnaryOperator random) {
            return choices.get(random.applyAsInt(choices.size()));
        }
    }

    private static final int WHITE = 0, ORANGE = 1, MAGENTA = 2, LIGHT_BLUE = 3, YELLOW = 4, LIME = 5,
        PINK = 6, CYAN = 9, PURPLE = 10, BLUE = 11, GREEN = 13, RED = 14;

    public static final List<Star> SIMPLE_STARS = List.of(
        star(Shapes.PEONY, RED), star(Shapes.PEONY, LIGHT_BLUE), star(Shapes.RING, YELLOW), star(Shapes.RING, MAGENTA),
        star(Shapes.WILLOW, ORANGE), star(Shapes.PALM, LIME), star(Shapes.COMET, WHITE), star(Shapes.SPIRAL, PURPLE));

    private static final List<Star> ROCKET_STARS = List.of(
        star(Shapes.PEONY, PINK, WHITE), star(Shapes.PALM, GREEN, YELLOW), star(Shapes.DOUBLE_RING, CYAN, ORANGE),
        star(Shapes.WILLOW, YELLOW, ORANGE), star(Shapes.CROSSETTE, RED, WHITE), star(Shapes.SPIRAL, BLUE, PINK));

    private static final List<Star> FINE_STARS = List.of(
        star(Shapes.WILLOW, Modifier.TRAIL, YELLOW, ORANGE), star(Shapes.PALM, Modifier.TRAIL, RED, YELLOW),
        star(Shapes.DANDELION, Modifier.TWINKLE, YELLOW, WHITE), star(Shapes.CROSSETTE, Modifier.TWINKLE, PURPLE, PINK),
        star(Shapes.RING, Modifier.AMETHYST_CHIME, PURPLE, WHITE), star(Shapes.PEONY, Modifier.GOLD_GLITTER, RED, MAGENTA),
        star(Shapes.SATURN, Modifier.HONEYCOMB_PERSISTENCE, ORANGE, YELLOW), star(Shapes.RAIN, Modifier.PHANTOM_SLOW_FALL, BLUE, LIGHT_BLUE));

    /** Patterns that are neither treasure nor sold by cartographers. */
    private static final List<Patterns.Pattern> PATTERNS = Patterns.ALL.stream().filter(p -> !PatternJournal.TRADES.contains(p.id())
        && !Set.of(Patterns.HELIX, Patterns.JELLYFISH, Patterns.ECHO).contains(p.id())).toList();

    public static final List<Offer> OFFERS = List.of(
        buy(1, 2, List.of(new Goods(Crafting.PAPER, 24, null))),
        buy(1, 2, List.of(new Goods(Crafting.GUNPOWDER, 10, null))),
        sell(1, 12, 1, 1, stars(SIMPLE_STARS, 2)),
        buy(2, 10, IntStream.range(0, Dyes.COUNT).mapToObj(dye -> new Goods(Crafting.dyeItem(dye), 12, null)).toList()),
        sell(2, 12, 5, 1, ROCKET_STARS.stream().map(s -> new Goods(Crafting.ROCKET_ITEM, 3, Rocket.single(2, List.of(s)))).toList()),
        sell(2, 12, 5, 3, cakes(Cake.Size.SMALL, Cake.Rarity.COMMON)),
        sell(3, 12, 10, 2, stars(FINE_STARS, 1)),
        sell(3, 12, 10, 7, cakes(Cake.Size.MEDIUM, Cake.Rarity.UNCOMMON)),
        sell(3, 3, 10, PatternJournal.TRADE_COST, PATTERNS.stream().map(p -> new Goods(p.itemId(), 1, null)).toList()),
        sell(4, 3, 15, 10, List.of(new Goods("skybloom:mortar", 1, null))),
        sell(4, 12, 15, 3, ROCKET_STARS.stream().map(s -> new Goods("skybloom:eight_inch_shell", CakeCrafting.SHELLS_PER_CRAFT,
            Rocket.single(Rocket.MAX_FLIGHT, List.of(s)))).toList()),
        sell(5, 3, 30, 24, cakes(Cake.Size.GRAND, Cake.Rarity.EPIC)),
        sell(5, 12, 30, 6, List.of(new Goods(Crafting.ROCKET_ITEM, 3, Showcase.FINALE))));

    private Pyrotechnician() {}

    public static List<Offer> offers(int level) {
        return OFFERS.stream().filter(offer -> offer.level == level).toList();
    }

    private static Offer buy(int level, int xp, List<Goods> wanted) {
        return new Offer(level, 16, xp, wanted.stream().map(goods -> new Trade(goods, new Goods(EMERALD, 1, null))).toList());
    }

    private static Offer sell(int level, int uses, int xp, int emeralds, List<Goods> sold) {
        return new Offer(level, uses, xp, sold.stream().map(goods -> new Trade(new Goods(EMERALD, emeralds, null), goods)).toList());
    }

    private static List<Goods> stars(List<Star> stars, int count) {
        return stars.stream().map(star -> new Goods(Crafting.STAR_ITEM, count, star)).toList();
    }

    /** The finished shows of one rarity, in boxes of one size. */
    private static List<Goods> cakes(Cake.Size size, Cake.Rarity rarity) {
        List<Goods> cakes = new ArrayList<>();
        for (CakeThemes.Theme theme : CakeThemes.ALL)
            if (theme.cake().rarity() == rarity) cakes.add(new Goods("skybloom:" + size.id(), 1, theme.cake()));
        return cakes;
    }

    private static Star star(int shape, Integer... colors) {
        return new Star(shape, List.of(colors), List.of(), Distribution.MIXED, Set.of());
    }

    private static Star star(int shape, Modifier modifier, Integer... colors) {
        return new Star(shape, List.of(colors), List.of(), Distribution.MIXED, Set.of(modifier));
    }
}
