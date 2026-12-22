package dev.skybloom;

import java.util.ArrayList;
import java.util.List;

/**
 * One show being played: where it has come to and whether it stands still. It follows the world's
 * clock, so it slows down with a slow server and stops with a frozen one, and never keeps the plan
 * itself, so changes to a show are seen while it plays.
 */
public final class ShowPlayer {
    /** A clock that jumps further than this did not run in between; the show does not try to catch up. */
    static final int MAX_STEP = 20;

    private final ShowPlace place;
    private int position;
    private boolean paused, loop;
    private long last = -1;

    /** @param position first tick to play */
    public ShowPlayer(ShowPlace place, int position, boolean paused, boolean loop) {
        this.place = place;
        this.position = Math.max(0, Math.min(ShowPlan.MAX_TICK + ShowPlan.MAX_REST_TICKS, position));
        this.paused = paused;
        this.loop = loop;
    }

    /** What happens now. Call once per tick with the world's clock. */
    public List<ShowPlan.Event> advance(ShowPlan plan, long now) {
        long step = last < 0 ? 1 : now - last;
        last = now;
        List<ShowPlan.Event> due = new ArrayList<>();
        if (paused || step <= 0) return due;
        if (step > MAX_STEP) step = 1;
        while (step > 0 && !done(plan)) {
            int to = (int) Math.min(plan.length(), position + step);
            for (ShowPlan.Event event : plan.events()) if (event.tick() >= position && event.tick() < to) due.add(event);
            step -= Math.max(1, to - position);
            position = to;
            if (loop && position >= plan.length()) position = 0;
        }
        return due;
    }

    /** Never true for a loop, unless there is nothing to play. */
    public boolean done(ShowPlan plan) {
        return plan.length() == 0 || !loop && position >= plan.length();
    }

    /** Goes on from this tick. What lies before it is not made up for. */
    public void seek(int tick) {
        position = Math.max(0, Math.min(ShowPlan.MAX_TICK, tick));
    }

    public void pause(boolean pause) {
        paused = pause;
    }

    public void loop(boolean again) {
        loop = again;
    }

    public ShowPlace place() {
        return place;
    }

    public int position() {
        return position;
    }

    public boolean paused() {
        return paused;
    }

    public boolean loop() {
        return loop;
    }
}
