package dev.skybloom;

import java.util.ArrayList;
import java.util.List;

/**
 * The gallery: every shape once, then a finale. {@code /skybloom show} plays it in front of whoever
 * asks, from the data pack show {@code skybloom:gallery} that the build writes from this.
 */
public final class Show {
    /** Blocks between the audience and the middle of the show. */
    public static final double DISTANCE = 34;

    /** @param right blocks to the audience's right; @param up blocks above them */
    private record Cue(int tick, double right, double up, Star star) {}

    private Show() {}

    public static ShowPlan plan() {
        return new ShowPlan(cues().stream()
            .map(cue -> new ShowPlan.Event(20 + cue.tick(), cue.right(), cue.up(), DISTANCE, new ShowPlan.Burst(cue.star()))).toList());
    }

    private static List<Cue> cues() {
        List<Cue> cues = new ArrayList<>();
        int[] solo = {Shapes.COMET, Shapes.RING, Shapes.PALM, Shapes.SPIRAL, Shapes.DANDELION, Shapes.DOUBLE_RING,
            Shapes.FLOWER, Shapes.HELIX, Shapes.SATURN, Shapes.CROSSETTE, Shapes.SNOWFLAKE, Shapes.RAIN,
            Shapes.PEONY, Shapes.STAR, Shapes.WILLOW,
            Shapes.BROCADE, Shapes.JELLYFISH, Shapes.WATERFALL, Shapes.CHRYSANTHEMUM, Shapes.ECHO, Shapes.BUTTERFLY, Shapes.CROWN, Shapes.VORTEX,
            Shapes.CUBE, Shapes.BEES, Shapes.MOON, Shapes.CLUSTER, Shapes.SPRUCE, Shapes.LIGHTNING, Shapes.VOLCANO, Shapes.DRAGON, Shapes.HEART};
        int[] sides = {-14, 12, -4, 16, -16, 4};
        for (int i = 0; i < solo.length; i++) {
            add(cues, 10 + i * 22, sides[i % sides.length], 22 + i * 5 % 9, solo[i]);
        }
        int finale = 10 + solo.length * 22 + 20;
        int[] wall = {Shapes.PEONY, Shapes.CROSSETTE, Shapes.DOUBLE_RING, Shapes.DANDELION, Shapes.SPIRAL};
        for (int i = 0; i < 25; i++) {
            add(cues, finale + i * 4, (i * 2 % 5 - 2) * 13, 17 + i % 3 * 8, wall[i % wall.length]);
        }
        add(cues, finale + 108, -20, 28, Shapes.WILLOW);
        add(cues, finale + 108, 20, 28, Shapes.WILLOW);
        add(cues, finale + 116, 0, 26, Shapes.HEART);
        return List.copyOf(cues);
    }

    private static void add(List<Cue> cues, int tick, double right, double up, int shape) {
        cues.add(new Cue(tick, right, up, Showcase.star(shape)));
    }
}
