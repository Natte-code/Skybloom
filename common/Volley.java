package dev.skybloom;

import java.util.ArrayList;
import java.util.List;

/** Turns a rocket that has reached the end of its flight into the bursts clients draw. */
public final class Volley {
    /** Furthest the rocket travels between two stages, so late stages stay in view. */
    public static final double MAX_STAGE_STEP = 8;

    private Volley() {}

    /**
     * Every star of a stage bursts at the same place and time. Each later stage follows
     * {@link Rocket#STAGE_GAP_TICKS} ticks after the one before, further along the rocket's path.
     *
     * @param vx velocity in blocks per tick when the first stage bursts; also {@code vy}, {@code vz}
     * @return one event per star in firing order; stars outside the world limits are left out
     */
    public static List<LaunchEvent> of(Rocket rocket, double x, double y, double z,
                                       double vx, double vy, double vz, long startTick) {
        double speed = Math.sqrt(vx * vx + vy * vy + vz * vz);
        double step = Math.min(MAX_STAGE_STEP, speed * Rocket.STAGE_GAP_TICKS);
        double scale = speed > 0 && Double.isFinite(speed) ? step / speed : 0;
        List<LaunchEvent> events = new ArrayList<>();
        for (int stage = 0; stage < rocket.stages().size(); stage++) {
            double along = stage * scale;
            for (Star star : rocket.stages().get(stage)) {
                try {
                    events.add(new LaunchEvent(star.shape(), x + vx * along, y + vy * along, z + vz * along,
                        startTick + (long) stage * Rocket.STAGE_GAP_TICKS, 0, star));
                } catch (IllegalArgumentException outsideTheWorld) {
                    // Skip this star; the rest of the rocket still goes off.
                }
            }
        }
        return events;
    }
}
