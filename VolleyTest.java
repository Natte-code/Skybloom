import dev.skybloom.*;
import java.util.*;

/** Rockets into bursts, the showcase designs, the show, and turning flat shapes when drawn. */
public final class VolleyTest {
    private static void require(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) {
        stages();
        showcase();
        show();
        facing();
        glow();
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
        ClientRenderer renderer = new ClientRenderer(64);
        Show show = new Show(100, 64, 100, 0, 5000);
        int total = 0;
        long tick = 5000;
        for (; !show.done(); tick++) {
            require(tick < 5000 + 20 * 60, "over within a minute");
            for (LaunchEvent e : show.due(tick)) {
                total++;
                shapes.add(e.effect());
                require(e.startTick() == tick + 1, "starts on the next tick");
                require(e.z() == 134 && Math.abs(e.x() - 100) <= 27, "in front of an audience facing south");
                double dx = e.x() - 100, dy = e.y() - 64, dz = e.z() - 100;
                require(Math.sqrt(dx * dx + dy * dy + dz * dz) < 64, "close enough for full detail");
                require(renderer.launch(e, tick, 100, 66, 100, 0), "the client's queue never fills up");
            }
            renderer.render(tick, 0, 100, 66, 100, 8192, (x, y, z, rgb, opacity) -> {});
        }
        require(shapes.size() == Shapes.COUNT, "every shape appears");
        require(total == 44, "44 bursts, got " + total);
        require(show.due(tick).isEmpty(), "nothing after the end");
        require(new Show(0, 64, 0, 90, 0).due(10).getFirst().x() < -33, "turns with the audience");
    }

    /** Stars flash once, light every spark and grow; bursts without a star keep the old look. */
    private static void glow() {
        double[] reach = new double[2];
        ClientRenderer.Sink sparks = (x, y, z, rgb, opacity) -> reach[0] = Math.max(reach[0], Math.sqrt(x * x + y * y + z * z));
        ClientRenderer.GlowSink light = (x, y, z, right, up, rgb, opacity) -> {
            require(opacity >= 0 && opacity <= 1, "sane opacity " + opacity);
            require((right == 0 && up == 0) == (opacity > 0), "bright in the middle, gone at the rim");
            reach[1] = Math.max(reach[1], Math.hypot(right, up));
        };
        ClientRenderer star = new ClientRenderer(1);
        star.launch(new LaunchEvent(Shapes.RING, 0, 0, 0, 1, 0, new Star(Shapes.RING, List.of(1), List.of(),
            Distribution.MIXED, Set.of())), 0, 0, 0, 9, 0);
        star.render(2, 0, 0, 0, 9, 999, sparks);
        require(star.renderGlows(light) == ParticleEngine.RING.tips() + 1 && reach[1] > 3, "a flash and a light per spark");
        reach[0] = reach[1] = 0;
        star.render(20, 0, 0, 0, 9, 999, sparks);
        require(star.renderGlows(light) == ParticleEngine.RING.tips() && reach[1] < 1, "the flash is over");
        double large = reach[0];
        star.clear();
        require(star.renderGlows(light) == 0, "cleared");
        reach[0] = 0;
        ClientRenderer plain = new ClientRenderer(1);
        plain.launch(new LaunchEvent(Shapes.RING, 0, 0, 0, 1, 0), 0, 0, 0, 9, 0);
        plain.render(20, 0, 0, 0, 9, 999, sparks);
        require(plain.renderGlows(light) == 0, "no light without a star");
        require(Math.abs(large / reach[0] - ClientRenderer.STAR_SCALE) < 1e-9, "larger with a star");
    }

    /** A heart must be as wide from every side, and from straight below, as it is from the front. */
    private static void facing() {
        double[][] eyes = {{0, 100, 40}, {40, 100, 0}, {-30, 100, -30}, {0, 60, 0}, {5, 60, 3}, {0, 140, 1}};
        for (double[] eye : eyes) {
            ClientRenderer renderer = new ClientRenderer(1);
            LaunchEvent heart = new LaunchEvent(Shapes.HEART, 0, 100, 0, 10, 0, Showcase.star(Shapes.HEART));
            require(renderer.launch(heart, 9, eye[0], eye[1], eye[2], 0), "launched");
            double length = Math.sqrt(eye[0] * eye[0] + (eye[1] - 100) * (eye[1] - 100) + eye[2] * eye[2]);
            double[] far = new double[2];
            renderer.render(40, 0, eye[0], eye[1], eye[2], 48, (x, y, z, rgb, opacity) -> {
                double depth = (x * eye[0] + (y - 100) * (eye[1] - 100) + z * eye[2]) / length;
                far[0] = Math.max(far[0], Math.abs(depth));
                far[1] = Math.max(far[1], Math.sqrt(x * x + (y - 100) * (y - 100) + z * z));
            });
            require(far[1] > 5, "the heart opened");
            require(far[0] < 0.5, "seen flat on from " + Arrays.toString(eye) + ", depth " + far[0]);
        }
        require(!new ClientRenderer(1).launch(new LaunchEvent(Shapes.HEART, 0, 0, 0, 5, 0), 6, 0, 0, 9, 0), "late");
    }
}
