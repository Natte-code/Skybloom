import dev.skybloom.*;
import java.util.*;

/** Rockets into bursts, the showcase designs, the show, and the sparks each star throws. */
public final class VolleyTest {
    private static void require(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) {
        stages();
        showcase();
        show();
        facing();
        sparks();
        schedule();
        System.out.println("VolleyTest: all tests passed");
    }

    private static void stages() {
        List<LaunchEvent> events = Volley.of(Showcase.FINALE, 10, 90, -5, 0, 0.5, 0, 1000);
        require(events.size() == 4, "one event per star");
        require(events.get(0).startTick() == 1000 && events.get(1).startTick() == 1000, "first stage together");
        require(events.get(2).startTick() == 1010 && events.get(3).startTick() == 1020, "ten ticks between stages");
        require(events.get(1).y() == 90 && events.get(2).y() == 95 && events.get(3).y() == 100, "keeps rising");
        for (LaunchEvent e : events) {
            require(e.star() != null && e.isSchedulable(999), "colored and in time");
            require(LaunchEvent.decode(e.encode()).equals(e), "survives the network");
        }
        require(Volley.of(Showcase.FINALE, 0, 90, 0, 0, 9, 0, 0).get(3).y() == 90 + 2 * Volley.MAX_STAGE_STEP, "capped");
        require(Volley.of(Showcase.FINALE, 0, 90, 0, 0, 0, 0, 0).get(3).y() == 90, "standing still");
        require(Volley.of(Showcase.FINALE, 0, 90, 0, Double.NaN, 0, 0, 0).isEmpty()
            || Volley.of(Showcase.FINALE, 0, 90, 0, Double.NaN, 0, 0, 0).size() <= 4, "bad velocity never throws");
        require(Volley.of(Showcase.FINALE, 0, LaunchEvent.MAX_VERTICAL - 1, 0, 0, 1, 0, 0).size() == 2, "drops stars above the world");
        require(Volley.of(new Rocket(1, List.of()), 0, 0, 0, 0, 1, 0, 0).isEmpty(), "no stars, no bursts");
    }

    private static void showcase() {
        for (int id = 0; id < Shapes.COUNT; id++) {
            require(Showcase.star(id).shape() == id, "design " + id + " has its own shape");
            require(Showcase.rocket(id).totalStars() == 1, "one star");
        }
    }

    private static void show() {
        Set<Integer> shapes = new HashSet<>();
        LaunchSchedule schedule = new LaunchSchedule(64);
        ShowPlan show = Show.plan();
        ShowPlace place = new ShowPlace("a:b", 100, 64, 100, 0);
        ShowPlayer player = new ShowPlayer(place, 0, false, false);
        int total = 0;
        long tick = 5000;
        for (; !player.done(show); tick++) {
            require(tick < 5000 + 20 * 60, "over within a minute");
            for (ShowPlan.Event event : player.advance(show, tick)) {
                double[] at = place.world(event.right(), event.up(), event.forward());
                LaunchEvent e = new LaunchEvent(event.face().shape(), at[0], at[1], at[2], tick + 1, 0, event.face());
                total++;
                shapes.add(e.effect());
                require(e.z() == 134 && Math.abs(e.x() - 100) <= 27, "in front of an audience facing south");
                double dx = e.x() - 100, dy = e.y() - 64, dz = e.z() - 100;
                require(Math.sqrt(dx * dx + dy * dy + dz * dz) < 64, "close enough to see well");
                require(schedule.add(e, tick), "the client's queue never fills up");
            }
            schedule.poll(tick);
        }
        require(shapes.size() == Shapes.COUNT, "every shape appears");
        require(total == 60, "60 bursts, got " + total);
        require(player.advance(show, tick).isEmpty(), "nothing after the end");
        require(new ShowPlace("a:b", 0, 64, 0, 90).world(0, 0, Show.DISTANCE)[0] < -33, "turns with the audience");
    }

    /** Flies sparks by vanilla's rules and returns their positions after some ticks. */
    private static double[][] fly(List<Sparks.Spark> sparks, int ticks) {
        double[][] at = new double[sparks.size()][3];
        for (int i = 0; i < at.length; i++) {
            Sparks.Spark s = sparks.get(i);
            double x = s.vx(), y = s.vy(), z = s.vz();
            for (int t = s.delay(); t < ticks; t++) {
                if (s.swim() != 0) {
                    double[] v = Sparks.Spark.steer(s.swim() + t - s.delay(), x, y, z);
                    x = v[0];
                    y = v[1];
                    z = v[2];
                }
                if (s.spinning()) {
                    double oldX = x;
                    x = Sparks.Spark.turnX(x, z);
                    z = Sparks.Spark.turnZ(oldX, z);
                }
                y -= 0.04 * s.gravity();
                at[i][0] += x;
                at[i][1] += y;
                at[i][2] += z;
                x *= Sparks.DRAG;
                y *= Sparks.DRAG;
                z *= Sparks.DRAG;
            }
        }
        return at;
    }

    private static void sparks() {
        double[] front = Facing.basis(0, 0, 0, 0, 0, 40, 180);
        for (int shape = 0; shape < Shapes.COUNT; shape++) {
            List<Sparks.Spark> sparks = Sparks.of(shape, Showcase.star(shape), front, 7);
            String name = Shapes.key(shape);
            require(sparks.equals(Sparks.of(shape, Showcase.star(shape), front, 7)), name + " repeats with its seed");
            require(!sparks.isEmpty() && sparks.size() <= Sparks.MAX_SPARKS, name + " has " + sparks.size() + " sparks");
            long delayed = sparks.stream().filter(s -> s.delay() == 8).count();
            if (shape < Shapes.CUBE) require(delayed == (shape == Shapes.ECHO ? sparks.size() / 2 : 0), name + " echo timing");
            for (var spark : sparks) require(spark.spinning() == (shape == Shapes.VORTEX), name + " spin");
            double wide = 0;
            for (double[] p : fly(sparks, 24)) wide = Math.max(wide, Math.hypot(p[0], p[2]));
            require(wide > 3 && wide < 14, name + " opens " + wide + " blocks wide");
            for (Sparks.Spark s : sparks) require(s.lifetime() >= 40 && s.lifetime() <= 110 && s.gravity() > 0, name + " lives");
        }
        double lowest = 0;
        for (double[] p : fly(Sparks.of(Shapes.WILLOW, Showcase.star(Shapes.WILLOW), front, 1), 80)) lowest = Math.min(lowest, p[1]);
        require(lowest < -5, "the willow hangs down, " + lowest);
        Star red = new Star(Shapes.PEONY, List.of(14), List.of(), Distribution.MIXED, Set.of());
        Sparks.Spark plain = Sparks.of(Shapes.PEONY, red, front, 1).getFirst();
        require(plain.color() == Dyes.glow(14) && plain.fade() == plain.color() && !plain.trail() && !plain.twinkle(), "plain star");
        for (int shape : new int[] {Shapes.WILLOW, Shapes.RING, Shapes.PALM, Shapes.PEONY}) {
            Sparks.Spark old = Sparks.of(shape, null, front, 1).getFirst();
            require(old.color() == ClientRenderer.color(Shapes.engine(shape), 0, 0) && !old.twinkle(), "data pack colors stay");
        }
        Sparks.Spark piece = Sparks.piece(Sparks.of(Shapes.CROSSETTE, Showcase.star(Shapes.CROSSETTE), front, 1).getFirst(), new Random(1));
        require(piece.split() == 0 && !piece.trail(), "a piece never splits again");
    }

    private static void schedule() {
        LaunchSchedule schedule = new LaunchSchedule(2);
        require(schedule.add(new LaunchEvent(1, 0, 0, 0, 20, 0), 5) && schedule.add(new LaunchEvent(2, 0, 0, 0, 10, 0), 5), "room for two");
        require(!schedule.add(new LaunchEvent(3, 0, 0, 0, 10, 0), 5), "full");
        require(schedule.poll(9).isEmpty(), "too early");
        require(schedule.poll(20).stream().map(LaunchEvent::effect).toList().equals(List.of(2, 1)), "earliest first");
        require(schedule.poll(30).isEmpty(), "already delivered");
        var late = new LaunchEvent(1, 0, 0, 0, 31, 0);
        require(schedule.add(late, 71), "accept a client forty ticks ahead");
        require(schedule.poll(71).equals(List.of(late)), "deliver immediately with original timestamp");
        require(schedule.poll(72).isEmpty(), "only once");
        require(!schedule.add(late, 72), "reject stale packet");
    }

    /** A heart must be as wide from every side, and from straight below, as it is from the front. */
    private static void facing() {
        double[][] eyes = {{0, 0, 40}, {40, 0, 0}, {-30, 0, -30}, {0, -40, 0}, {5, -40, 3}, {0, 40, 1}};
        for (double[] eye : eyes) {
            double[] basis = Facing.basis(0, 0, 0, eye[0], eye[1], eye[2], 0);
            double deep = 0, wide = 0;
            for (Sparks.Spark s : Sparks.of(Shapes.HEART, Showcase.star(Shapes.HEART), basis, 3)) {
                deep = Math.max(deep, Math.abs(s.vx() * basis[6] + s.vy() * basis[7] + s.vz() * basis[8]));
                wide = Math.max(wide, Math.abs(s.vx() * basis[0] + s.vy() * basis[1] + s.vz() * basis[2]));
            }
            require(deep < 0.02 && wide > 0.5, "seen flat on from " + Arrays.toString(eye));
        }
    }
}
