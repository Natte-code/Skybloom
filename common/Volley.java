package dev.skybloom;

import java.util.ArrayList;
import java.util.List;

/** Turns a rocket that has reached the end of its flight into the bursts clients draw. */
public final class Volley {
    /** Furthest the rocket travels between two stages, so late stages stay in view. */
    public static final double MAX_STAGE_STEP = 8;

    /** Empty sky between two words of the same rocket. */
    private static final double WORD_GAP = 4;

    private Volley() {}

    /** Half the height in blocks of a text or a drawing; 0 for every other star. */
    static double half(Star star) {
        return Effects.size(star) * plainHalf(star);
    }

    private static double plainHalf(Star star) {
        if (star.shape() == Shapes.DRAWING) return Drawing.dots(star.text()).stream().mapToDouble(Drawing.Dot::y).max().orElse(0);
        return Shapes.isWord(star.shape()) ? Letters.of(star).stream().mapToDouble(Letters.Dot::y).max().orElse(0) : 0;
    }

    /**
     * How far above the burst each star of the rocket belongs, in firing order. Only words and
     * drawings are ever moved: several of them are read like lines of text, with the last one where the rocket is.
     */
    static double[] lifts(Rocket rocket) {
        List<Star> stars = rocket.stages().stream().flatMap(List::stream).toList();
        double[] lifts = new double[stars.size()];
        double up = 0, below = 0;
        boolean lowest = true;
        for (int i = stars.size() - 1; i >= 0; i--) {
            if (!Shapes.isWord(stars.get(i).shape())) continue;
            double half = half(stars.get(i));
            if (!lowest) up += below + WORD_GAP + half;
            lifts[i] = up;
            below = half;
            lowest = false;
        }
        return lifts;
    }

    /**
     * Every star of a stage bursts at the same place and time. Each later stage follows
     * {@link Rocket#STAGE_GAP_TICKS} ticks after the one before, further along the rocket's path.
     * Several words are the exception: they line up as rows instead, see {@link #lifts}.
     *
     * @param vx velocity in blocks per tick when the first stage bursts; also {@code vy}, {@code vz}
     * @return one event per star in firing order; stars outside the world limits are left out
     */
    public static List<LaunchEvent> of(Rocket rocket, double x, double y, double z,
                                       double vx, double vy, double vz, long startTick) {
        double speed = Math.sqrt(vx * vx + vy * vy + vz * vz);
        double step = Math.min(MAX_STAGE_STEP, speed * Rocket.STAGE_GAP_TICKS);
        double scale = speed > 0 && Double.isFinite(speed) ? step / speed : 0;
        double[] lifts = lifts(rocket);
        boolean rows = java.util.Arrays.stream(lifts).anyMatch(lift -> lift > 0);
        int index = 0;
        List<LaunchEvent> events = new ArrayList<>();
        for (int stage = 0; stage < rocket.stages().size(); stage++) {
            for (Star star : rocket.stages().get(stage)) {
                double along = rows && Shapes.isWord(star.shape()) ? 0 : stage * scale;
                double lift = lifts[index++];
                try {
                    events.add(new LaunchEvent(star.shape(), x + vx * along, y + vy * along + lift, z + vz * along,
                        startTick + (long) stage * Rocket.STAGE_GAP_TICKS, 0, star));
                } catch (IllegalArgumentException outsideTheWorld) {
                    // Skip this star; the rest of the rocket still goes off.
                }
            }
        }
        return events;
    }
}
