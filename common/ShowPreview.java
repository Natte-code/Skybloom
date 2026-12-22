package dev.skybloom;

import java.util.ArrayList;
import java.util.List;

/** The dark window of the show editor: the whole show from the audience's side, small. */
final class ShowPreview {
    /** Bursts it draws at once. The oldest go first, since they have mostly faded. */
    private static final int MAX_BURSTS = 12;
    /** Squares drawn per frame before bursts are thinned. */
    private static final int MAX_SQUARES = 3500;
    private static final int GROUND = 0xff1d2a1c, GROUND_HEIGHT = 5, TAIL = 0xffffd88a;
    /** Blocks around the outermost events, for their bursts. */
    private static final double MARGIN = 14, LEAST_WIDE = 40, LEAST_HIGH = 50;

    private record Burst(TablePreview sparks, double right, double up) {}

    private static final class Flight {
        final ShowPlan.Event event;
        int age;

        Flight(ShowPlan.Event event) {
            this.event = event;
        }
    }

    private final List<Burst> bursts = new ArrayList<>();
    private final List<Flight> flights = new ArrayList<>();
    private double wide = LEAST_WIDE, high = LEAST_HIGH;

    void clear() {
        bursts.clear();
        flights.clear();
    }

    /** Shows as much sky as this show needs. */
    void frame(ShowPlan plan) {
        wide = LEAST_WIDE;
        high = LEAST_HIGH;
        for (ShowPlan.Event event : plan.events()) {
            double[] end = event.act() instanceof ShowPlan.Launch launch ? place(event, launch.lifetime()) : place(event, 0);
            wide = Math.max(wide, Math.max(Math.abs(event.right()), Math.abs(end[0])) + MARGIN);
            high = Math.max(high, Math.max(event.up(), end[1]) + MARGIN);
        }
    }

    /** Where it is so many ticks after it starts: right and up. */
    static double[] place(ShowPlan.Event event, double age) {
        if (!(event.act() instanceof ShowPlan.Launch launch)) return new double[] {event.right(), event.up()};
        if (launch.straightUp()) return new double[] {event.right(), event.up() + ShowPlan.Launch.climb(age)};
        return new double[] {event.right() + launch.right() * age, event.up() + launch.up() * age};
    }

    void start(ShowPlan.Event event) {
        if (event.act() instanceof ShowPlan.Launch) flights.add(new Flight(event));
        else burst(((ShowPlan.Burst) event.act()).star(), place(event, 0));
    }

    private void burst(Object design, double[] at) {
        TablePreview sparks = new TablePreview();
        sparks.show(design);
        sparks.tick();
        bursts.add(new Burst(sparks, at[0], at[1]));
        if (bursts.size() > MAX_BURSTS) bursts.removeFirst();
    }

    void tick() {
        bursts.forEach(burst -> burst.sparks().tick());
        bursts.removeIf(burst -> burst.sparks().count() == 0);
        for (Flight flight : List.copyOf(flights)) {
            ShowPlan.Launch launch = (ShowPlan.Launch) flight.event.act();
            if (++flight.age < launch.lifetime()) continue;
            flights.remove(flight);
            burst(launch.rocket(), place(flight.event, flight.age));
        }
    }

    double scale(int width, int height) {
        return Math.min(width / 2.0 / wide, (height - GROUND_HEIGHT) / high);
    }

    /** Pixels from the window's left and top edge. */
    double[] pixel(double right, double up, int width, int height) {
        double scale = scale(width, height);
        return new double[] {width / 2.0 + right * scale, height - GROUND_HEIGHT - up * scale};
    }

    void paint(TableView.Canvas c, int left, int top, int width, int height, double partial) {
        c.fill(left, top + height - GROUND_HEIGHT, width, GROUND_HEIGHT, GROUND);
        double scale = scale(width, height);
        int squares = bursts.stream().mapToInt(burst -> burst.sparks().count()).sum(), step = 1 + squares / MAX_SQUARES;
        int[] count = {0};
        TableView.Canvas thinned = step == 1 ? c : new Thinned(c, () -> count[0]++ % step == 0);
        for (Burst burst : bursts) {
            double[] at = pixel(burst.right(), burst.up(), width, height);
            burst.sparks().paint(thinned, at[0], at[1], scale, left, top, width, height, partial);
        }
        for (Flight flight : flights) {
            for (int back = 0; back < 4; back++) {
                double[] where = place(flight.event, Math.max(0, flight.age + partial - back));
                double[] at = pixel(where[0], where[1], width, height);
                int x = (int) Math.floor(at[0]), y = (int) Math.floor(at[1]);
                if (x >= 0 && y >= 0 && x < width && y < height) c.fill(left + x, top + y, 1, 1, TAIL - (back * 0x38 << 24));
            }
        }
    }

    /** Leaves out some of the squares. */
    private record Thinned(TableView.Canvas c, java.util.function.BooleanSupplier next) implements TableView.Canvas {
        @Override public void fill(int x, int y, int width, int height, int color) {
            if (next.getAsBoolean()) c.fill(x, y, width, height, color);
        }

        @Override public void text(TableView.Line line, int x, int y) {}

        @Override public void wrapped(TableView.Line line, int x, int y, int width) {}

        @Override public int width(TableView.Line line) {
            return 0;
        }

        @Override public void ghost(String id, int x, int y) {}

        @Override public void batch(Runnable fills) {
            fills.run();
        }
    }
}
