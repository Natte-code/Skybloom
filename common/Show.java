package dev.skybloom;

import java.util.ArrayList;
import java.util.List;

/**
 * A choreographed show in front of an audience: every shape once, then a finale. Driven by game
 * ticks. One instance per performance; call {@link #due} once per tick until {@link #done}.
 */
public final class Show {
    /** Blocks between the audience and the middle of the show. */
    public static final double DISTANCE = 34;

    /** @param right blocks to the audience's right; @param up blocks above them */
    record Cue(int tick, double right, double up, Star star) {}

    static final List<Cue> CUES = cues();

    private final double x;
    private final double y;
    private final double z;
    private final double rightX;
    private final double rightZ;
    private final long start;
    private int next;

    /** @param yaw the way the audience looks, in Minecraft degrees (0 = south, 90 = west) */
    public Show(double x, double y, double z, double yaw, long start) {
        double angle = Math.toRadians(yaw);
        this.x = x - Math.sin(angle) * DISTANCE;
        this.y = y;
        this.z = z + Math.cos(angle) * DISTANCE;
        rightX = -Math.cos(angle);
        rightZ = -Math.sin(angle);
        this.start = start;
    }

    /** The bursts to send at this tick; they start on the next one. */
    public List<LaunchEvent> due(long now) {
        List<LaunchEvent> events = new ArrayList<>();
        for (; next < CUES.size() && start + CUES.get(next).tick() <= now; next++) {
            Cue cue = CUES.get(next);
            try {
                events.add(new LaunchEvent(cue.star().shape(), x + rightX * cue.right(), y + cue.up(),
                    z + rightZ * cue.right(), now + 1, 0, cue.star()));
            } catch (IllegalArgumentException outsideTheWorld) {
                // Too close to the edge of the world for this one; carry on with the show.
            }
        }
        return events;
    }

    public boolean done() {
        return next == CUES.size();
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
