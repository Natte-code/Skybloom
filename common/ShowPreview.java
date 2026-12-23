package dev.skybloom;

import java.util.ArrayList;
import java.util.List;

/** The dark window of the show editor: the whole show from the audience's side, small. */
final class ShowPreview {
    /** Bursts it draws at once. The oldest go first, since they have mostly faded. */
    private static final int MAX_BURSTS = 12;
    /** About as many squares are drawn per frame, however many bursts there are. */
    private static final int MAX_SQUARES = 3500;
    private static final int GROUND = 0xff1d2a1c, GROUND_HEIGHT = 5, TAIL = 0xffffd88a;
    /** Blocks around the outermost events, for their bursts. */
    private static final double MARGIN = 14, LEAST_WIDE = 40, LEAST_HIGH = 50;

    /** @param spread times as wide as a rocket's */
    private record Burst(TablePreview sparks, double right, double up, double spread) {}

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
        frame(plan, LEAST_WIDE, LEAST_HIGH);
    }

    void frame(ShowPlan plan, double leastWide, double leastHigh) {
        wide = leastWide;
        high = leastHigh;
        for (ShowPlan.Event event : plan.events()) {
            double[] end = place(event, flies(event));
            double margin = MARGIN * spread(event);
            wide = Math.max(wide, Math.max(Math.abs(event.right()), Math.abs(end[0]) + margin));
            high = Math.max(high, Math.max(event.up(), end[1] + margin));
        }
    }

    /** Ticks before it bursts. */
    private static int flies(ShowPlan.Event event) {
        return switch (event.act()) {
            case ShowPlan.Launch launch -> launch.lifetime();
            case ShowPlan.Shell shell -> shell.caliber().rise;
            case ShowPlan.Burst burst -> 0;
        };
    }

    private static double spread(ShowPlan.Event event) {
        return event.act() instanceof ShowPlan.Shell shell ? shell.caliber().spread : 1;
    }

    /** Where it is so many ticks after it starts: right and up. */
    static double[] place(ShowPlan.Event event, double age) {
        if (event.act() instanceof ShowPlan.Shell shell) {
            double way = shell.caliber().height * ShellEvent.progress(age, shell.caliber().rise), lean = Math.toRadians(shell.lean());
            return new double[] {event.right() + Math.sin(lean) * way, event.up() + Math.cos(lean) * way};
        }
        if (!(event.act() instanceof ShowPlan.Launch launch)) return new double[] {event.right(), event.up()};
        if (launch.straightUp()) return new double[] {event.right(), event.up() + ShowPlan.Launch.climb(age)};
        return new double[] {event.right() + launch.right() * age, event.up() + launch.up() * age};
    }

    void start(ShowPlan.Event event) {
        if (flies(event) > 0) flights.add(new Flight(event));
        else burst(event, 0);
    }

    private void burst(ShowPlan.Event event, int age) {
        double[] at = place(event, age);
        TablePreview sparks = new TablePreview();
        sparks.show(switch (event.act()) {
            case ShowPlan.Launch launch -> launch.rocket();
            case ShowPlan.Shell shell -> shell.rocket();
            case ShowPlan.Burst burst -> burst.star();
        });
        sparks.tick();
        bursts.add(new Burst(sparks, at[0], at[1], spread(event)));
        if (bursts.size() > MAX_BURSTS) bursts.removeFirst();
        thin();
    }

    private void thin() {
        double part = (double) MAX_SQUARES / Math.max(1, bursts.stream().mapToInt(burst -> burst.sparks().count()).sum());
        bursts.forEach(burst -> burst.sparks().thin(part));
    }

    void tick() {
        bursts.forEach(burst -> burst.sparks().tick());
        bursts.removeIf(burst -> burst.sparks().count() == 0);
        for (Flight flight : List.copyOf(flights)) {
            if (++flight.age < flies(flight.event)) continue;
            flights.remove(flight);
            burst(flight.event, flight.age);
        }
        thin();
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
        for (Burst burst : bursts) {
            double[] at = pixel(burst.right(), burst.up(), width, height);
            burst.sparks().paint(c, at[0], at[1], scale * burst.spread(), left, top, width, height, partial);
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
}
