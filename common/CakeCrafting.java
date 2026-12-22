package dev.skybloom;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The crafting-grid rules for cakes and mortar shells, kept apart from {@link Crafting}'s. */
public final class CakeCrafting {
    public static final String FUSE = "minecraft:string";
    public static final String POWDER = "minecraft:blaze_powder";
    public static final String CHARGE = "minecraft:tnt";
    /** Of the sizes up to eight inches; of larger ones a single shell. */
    public static final int SHELLS_PER_CRAFT = 2;
    /** Makes the largest shell out of what would be the second largest. */
    public static final String CORE = "minecraft:diamond";

    /** Gunpowder that lifts a shell of this size; larger ones take a {@link #CHARGE} or several instead. */
    public static final Map<Integer, Caliber> LIFTS = Map.of(1, Caliber.THREE_INCH, 3, Caliber.FIVE_INCH);

    /** What the box is made of decides how many tubes it has. */
    public static final Map<String, Cake.Size> BOXES = Map.of(
        "minecraft:paper", Cake.Size.SMALL, "minecraft:copper_ingot", Cake.Size.MEDIUM,
        "minecraft:gold_ingot", Cake.Size.LARGE, "minecraft:diamond", Cake.Size.GRAND);

    /** Without any of these the tubes point straight up. */
    public static final Map<String, Cake.Aim> AIMS = Map.of(
        "minecraft:feather", Cake.Aim.FAN, "minecraft:redstone", Cake.Aim.ZIGZAG, "minecraft:flint", Cake.Aim.V);

    public record Made(Cake.Size size, Cake cake) {}

    public record Shell(Caliber caliber, Rocket design) {
        public int count() {
            return caliber.spread > Caliber.EIGHT_INCH.spread ? 1 : SHELLS_PER_CRAFT;
        }
    }

    private CakeCrafting() {}

    /**
     * One string, one box material, 1 to {@value Cake#MAX_STARS} Skybloom stars, at most one aim
     * item and up to two blaze powder: none for no finale, one for a burst, two for a grand one.
     * That fills the grid exactly at most. More different stars make a rarer cake, never a
     * legendary one.
     */
    public static Optional<Made> cake(List<Crafting.Slot> grid) {
        int fuses = 0, powder = 0;
        Cake.Size size = null;
        Cake.Aim aim = null;
        List<Star> stars = new ArrayList<>();
        for (Crafting.Slot slot : grid) {
            if (slot == null || slot.isEmpty()) continue;
            String item = slot.itemId();
            if (item.equals(FUSE)) {
                if (++fuses > 1) return Optional.empty();
            } else if (item.equals(POWDER)) {
                if (++powder > 2) return Optional.empty();
            } else if (BOXES.containsKey(item)) {
                if (size != null) return Optional.empty();
                size = BOXES.get(item);
            } else if (AIMS.containsKey(item)) {
                if (aim != null) return Optional.empty();
                aim = AIMS.get(item);
            } else if (!addStar(slot, stars, Cake.MAX_STARS)) {
                return Optional.empty();
            }
        }
        if (fuses != 1 || size == null || stars.isEmpty()) return Optional.empty();
        Cake.Rarity rarity = Cake.Rarity.values()[(int) stars.stream().distinct().count() - 1];
        return Optional.of(new Made(size, new Cake(stars, aim == null ? Cake.Aim.UP : aim,
            Cake.Finale.values()[powder], rarity, "")));
    }

    /**
     * One paper, one string, 1 to {@value Rocket#MAX_STARS_PER_STAGE} Skybloom stars and what
     * throws it: one gunpowder for three inches, three for five, one TNT for eight, three for
     * sixteen, and three with a diamond for thirty-two. A shell carries the same data as a rocket.
     */
    public static Optional<Shell> shell(List<Crafting.Slot> grid) {
        int paper = 0, fuses = 0, powder = 0, charges = 0, cores = 0;
        List<Star> stars = new ArrayList<>();
        for (Crafting.Slot slot : grid) {
            if (slot == null || slot.isEmpty()) continue;
            switch (slot.itemId()) {
                case Crafting.PAPER -> paper++;
                case FUSE -> fuses++;
                case Crafting.GUNPOWDER -> powder++;
                case CHARGE -> charges++;
                case CORE -> cores++;
                default -> {
                    if (!addStar(slot, stars, Rocket.MAX_STARS_PER_STAGE)) return Optional.empty();
                }
            }
        }
        Caliber caliber = null;
        if (charges == 0 && cores == 0) caliber = LIFTS.get(powder);
        else if (powder == 0 && charges == 1 && cores == 0) caliber = Caliber.EIGHT_INCH;
        else if (powder == 0 && charges == 3 && cores <= 1) caliber = cores == 0 ? Caliber.SIXTEEN_INCH : Caliber.THIRTY_TWO_INCH;
        return paper == 1 && fuses == 1 && caliber != null && !stars.isEmpty()
            ? Optional.of(new Shell(caliber, Rocket.single(Rocket.MAX_FLIGHT, stars))) : Optional.empty();
    }

    private static boolean addStar(Crafting.Slot slot, List<Star> stars, int most) {
        if (!slot.itemId().equals(Crafting.STAR_ITEM) || stars.size() == most) return false;
        Optional<Star> star = Crafting.decodeStar(slot.skybloomData());
        star.ifPresent(stars::add);
        return star.isPresent();
    }
}
