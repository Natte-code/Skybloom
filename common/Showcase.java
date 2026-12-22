package dev.skybloom;

import java.util.List;
import java.util.Set;

/** One finished design per shape: the creative tab's rockets, the launch command and the show. */
public final class Showcase {
    private static final int WHITE = 0, ORANGE = 1, MAGENTA = 2, LIGHT_BLUE = 3, YELLOW = 4, LIME = 5,
        PINK = 6, CYAN = 9, PURPLE = 10, BLUE = 11, GREEN = 13, RED = 14;

    private static final List<Star> STARS = List.of(
        star(Shapes.WILLOW, Distribution.MIXED, List.of(YELLOW, ORANGE), List.of(RED), Modifier.TRAIL, Modifier.TWINKLE),
        star(Shapes.RING, Distribution.ALTERNATING, List.of(BLUE, YELLOW), List.of()),
        star(Shapes.PALM, Distribution.MIXED, List.of(YELLOW, ORANGE), List.of(RED), Modifier.TRAIL),
        star(Shapes.PEONY, Distribution.MIXED, List.of(PINK, MAGENTA, PURPLE), List.of(WHITE)),
        star(Shapes.SPIRAL, Distribution.GRADIENT, List.of(CYAN, PURPLE), List.of(PINK)),
        star(Shapes.SATURN, Distribution.ALTERNATING, List.of(YELLOW, LIGHT_BLUE), List.of()),
        star(Shapes.DOUBLE_RING, Distribution.ALTERNATING, List.of(LIME, CYAN), List.of(BLUE)),
        star(Shapes.HELIX, Distribution.GRADIENT, List.of(LIGHT_BLUE, MAGENTA), List.of()),
        star(Shapes.COMET, Distribution.MIXED, List.of(WHITE, LIGHT_BLUE), List.of(BLUE), Modifier.TRAIL),
        star(Shapes.CROSSETTE, Distribution.MIXED, List.of(YELLOW, WHITE), List.of(LIME), Modifier.TWINKLE),
        star(Shapes.STAR, Distribution.MIXED, List.of(YELLOW), List.of(ORANGE), Modifier.TWINKLE),
        star(Shapes.FLOWER, Distribution.GRADIENT, List.of(MAGENTA, PINK, YELLOW), List.of()),
        star(Shapes.RAIN, Distribution.MIXED, List.of(LIGHT_BLUE, BLUE, WHITE), List.of(), Modifier.TRAIL),
        star(Shapes.SNOWFLAKE, Distribution.ALTERNATING, List.of(WHITE, LIGHT_BLUE), List.of(), Modifier.TWINKLE),
        star(Shapes.DANDELION, Distribution.MIXED, List.of(YELLOW, WHITE), List.of(WHITE), Modifier.TWINKLE),
        star(Shapes.HEART, Distribution.MIXED, List.of(RED, PINK), List.of(PINK)),
        star(Shapes.BROCADE, Distribution.MIXED, List.of(YELLOW, ORANGE), List.of(WHITE), Modifier.TRAIL),
        star(Shapes.JELLYFISH, Distribution.LAYERED, List.of(CYAN, PINK), List.of(PURPLE)),
        star(Shapes.WATERFALL, Distribution.LAYERED, List.of(WHITE, LIGHT_BLUE, BLUE), List.of(CYAN), Modifier.TRAIL),
        star(Shapes.CHRYSANTHEMUM, Distribution.RADIAL, List.of(RED, ORANGE, YELLOW), List.of(PINK)),
        star(Shapes.ECHO, Distribution.GRADIENT, List.of(PURPLE, CYAN), List.of(WHITE)),
        star(Shapes.BUTTERFLY, Distribution.RADIAL, List.of(MAGENTA, ORANGE), List.of(PINK)),
        star(Shapes.CROWN, Distribution.MIXED, List.of(YELLOW, WHITE), List.of(ORANGE), Modifier.TWINKLE),
        star(Shapes.VORTEX, Distribution.GRADIENT, List.of(BLUE, CYAN, LIME), List.of(PURPLE)),
        star(Shapes.CUBE, Distribution.ALTERNATING, List.of(CYAN, WHITE), List.of(LIGHT_BLUE)),
        star(Shapes.SPRUCE, Distribution.LAYERED, List.of(YELLOW, LIME, GREEN), List.of(), Modifier.TWINKLE),
        star(Shapes.MOON, Distribution.MIXED, List.of(WHITE, YELLOW), List.of(LIGHT_BLUE)),
        star(Shapes.LIGHTNING, Distribution.LAYERED, List.of(WHITE, YELLOW), List.of(ORANGE)),
        star(Shapes.DRAGON, Distribution.LAYERED, List.of(MAGENTA, PURPLE), List.of(PINK)),
        star(Shapes.CLUSTER, Distribution.ALTERNATING, List.of(RED, YELLOW, LIME, LIGHT_BLUE), List.of(WHITE)),
        star(Shapes.VOLCANO, Distribution.MIXED, List.of(YELLOW, ORANGE), List.of(RED)),
        star(Shapes.BEES, Distribution.MIXED, List.of(YELLOW, ORANGE), List.of(YELLOW)));

    /** Three stages, to show what a staged rocket does. */
    public static final Rocket FINALE = new Rocket(3, List.of(
        List.of(star(Shapes.PEONY), star(Shapes.RING)), List.of(star(Shapes.WILLOW)), List.of(star(Shapes.HEART))));

    /** What the creative tab's letters write. */
    public static final Star WORD = letters(Shapes.LETTERS, "Skybloom"), OUTLINE_WORD = letters(Shapes.OUTLINE_LETTERS, "Hello");

    private Showcase() {}

    /** @throws IllegalArgumentException if nothing of the text can be written */
    public static Star letters(int shape, String text) {
        return new Star(shape, List.of(YELLOW, ORANGE, PINK), List.of(WHITE), Distribution.GRADIENT, Set.of(), Letters.clean(text));
    }

    /** A star of this drawing. Its pixels have their own colors; the star's are for its item. */
    public static Star drawing(String drawing) {
        return new Star(Shapes.DRAWING, Drawing.colors(drawing), List.of(), Distribution.MIXED, Set.of(), drawing);
    }

    /** @throws IllegalArgumentException if the shape id is unknown */
    public static Star star(int shape) {
        if (shape == Shapes.DRAWING) return drawing(Drawing.EXAMPLES.get(1));
        if (Shapes.isWord(shape)) return shape == Shapes.LETTERS ? WORD : OUTLINE_WORD;
        if (!Shapes.isKnown(shape)) throw new IllegalArgumentException("unknown shape id " + shape);
        return STARS.get(shape);
    }

    public static Rocket rocket(int shape) {
        return Rocket.single(2, List.of(star(shape)));
    }

    private static Star star(int shape, Distribution distribution, List<Integer> colors, List<Integer> fades,
                             Modifier... modifiers) {
        return new Star(shape, colors, fades, distribution, Set.of(modifiers));
    }
}
