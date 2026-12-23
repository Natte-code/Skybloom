package dev.skybloom;

import java.util.List;
import java.util.Objects;

/** The dark window in the guide: a star, a rocket or a small show, over and over. */
final class GuideStage {
    private final TablePreview burst = new TablePreview();
    private final ShowPreview show = new ShowPreview();
    private Object shown;
    private int tick;

    /** @param what a {@link Star}, a {@link Rocket}, a {@link ShowPlan} or null. Starts over only if it changed. */
    void show(Object what) {
        if (Objects.equals(what, shown)) return;
        shown = what;
        tick = 0;
        show.clear();
        burst.show(what instanceof ShowPlan ? null : what);
        if (what instanceof ShowPlan plan) show.frame(plan, 10, 10);
    }

    void tick() {
        if (!(shown instanceof ShowPlan plan)) {
            burst.tick();
            return;
        }
        show.tick();
        for (ShowPlan.Event event : plan.events()) if (event.tick() == tick) show.start(event);
        if (++tick >= plan.length()) tick = 0;
    }

    void paint(TableView.Canvas c, int left, int top, int width, int height, double partial) {
        if (shown instanceof ShowPlan) show.paint(c, left, top, width, height, partial);
        else burst.paint(c, left, top, width, height, partial);
    }

    private static ShowPlan.Event event(int tick, double right, double up, ShowPlan.Act act) {
        return new ShowPlan.Event(tick, right, up, 30, act);
    }

    private static ShowPlan.Launch rocket(int flight, int shape, double lean) {
        return ShowPlan.Launch.leaning(Rocket.single(flight, List.of(Showcase.star(shape))), lean);
    }

    /** What the first page teaches to craft. */
    static ShowPlan first() {
        return new ShowPlan(List.of(event(5, 0, 0, rocket(1, Shapes.PEONY, 0))));
    }

    static ShowPlan shell(Caliber caliber) {
        return new ShowPlan(List.of(event(5, 0, 0, new ShowPlan.Shell(caliber, Rocket.single(3, List.of(Showcase.star(Shapes.PEONY))), 0))));
    }

    static ShowPlan cake(Cake.Size size, Cake cake) {
        return new ShowPlan(CakePlan.of(size, cake, 1).shots().stream().map(shot -> event(shot.tick() - CakePlan.FUSE_TICKS, 0, 0,
            ShowPlan.Launch.leaning(Rocket.single(1, List.of(shot.star())), shot.tilt()))).toList());
    }

    /** Nine rockets side by side, so that the order can be seen. */
    static ShowPlan rack(Rack.Mode mode) {
        List<Integer> steps = Rack.steps(mode, Rack.ALL, 5, 7);
        List<ShowPlan.Event> events = new java.util.ArrayList<>();
        for (int step = 0; step < steps.size(); step++) {
            for (int tube = 0; tube < Rack.TUBES; tube++) {
                if ((steps.get(step) >> tube & 1) == 0) continue;
                events.add(event(step * Rack.Fuse.STANDARD.gap, (tube % 3 - 1) * 24 + (tube / 3 - 1) * 5, 0,
                    rocket(1 + tube / 3, List.of(Shapes.RING, Shapes.PEONY, Shapes.HEART).get(tube % 3), 0)));
            }
        }
        return new ShowPlan(events);
    }

    static ShowPlan evening() {
        return new ShowPlan(List.of(
            event(0, -25, 0, rocket(1, Shapes.RING, 12)), event(0, 25, 0, rocket(1, Shapes.RING, -12)),
            event(30, -12, 0, rocket(2, Shapes.PALM, -10)), event(30, 12, 0, rocket(2, Shapes.PALM, 10)),
            event(70, 0, 0, rocket(3, Shapes.HEART, 0)),
            event(130, 0, 34, new ShowPlan.Burst(Showcase.WORD))));
    }

    static ShowPlan party() {
        return new ShowPlan(List.of(
            event(0, -14, 0, rocket(1, Shapes.PEONY, -8)), event(12, 14, 0, rocket(1, Shapes.STAR, 8)),
            event(30, 0, 0, rocket(2, Shapes.WILLOW, 0)), event(60, -10, 0, rocket(2, Shapes.FLOWER, 0)),
            event(66, 10, 0, rocket(2, Shapes.CHRYSANTHEMUM, 0))));
    }
}
