import dev.skybloom.*;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.*;

/** Shows without a game: the plan and its limits, names, playing, the library, messages. */
class ShowTest {
    static final UUID ANNA = new UUID(0, 1), BEN = new UUID(0, 2);

    static void check(boolean condition, Object what) {
        if (!condition) throw new AssertionError(what);
    }

    static void refused(Runnable action, String what) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            check(expected.getMessage() != null && !expected.getMessage().isEmpty(), what + " needs a reason");
            return;
        }
        throw new AssertionError("accepted: " + what);
    }

    static ShowPlan.Event burst(int tick) {
        return new ShowPlan.Event(tick, 1, 25, 30, new ShowPlan.Burst(Showcase.star(Shapes.HEART)));
    }

    static ShowPlan plan(int... ticks) {
        return new ShowPlan(Arrays.stream(ticks).mapToObj(ShowTest::burst).toList());
    }

    /** A world that writes down what happens in it. */
    static final class World implements ShowLibrary.Stage {
        long tick, time = 1000;
        boolean gone;
        final List<LaunchEvent> bursts = new ArrayList<>();
        final List<double[]> launches = new ArrayList<>();
        final List<ShellEvent> shells = new ArrayList<>();
        final Map<UUID, List<ShowMessage>> sent = new HashMap<>();
        final Map<String, ShowPlan> packs = new HashMap<>();
        final ShowLibrary library = new ShowLibrary(() -> packs);

        public long tick() { return tick; }
        public long time(String dimension) { return gone ? -1 : time; }
        public void burst(String dimension, LaunchEvent event) { bursts.add(event); }
        public void launch(String dimension, ShowPlan.Launch launch, double[] at, double[] velocity) { launches.add(velocity == null ? at : velocity); }
        public void shell(String dimension, ShellEvent event) { shells.add(event); }
        public void send(UUID player, ShowMessage message) { sent.computeIfAbsent(player, p -> new ArrayList<>()).add(message); }

        void run(int ticks) {
            for (int i = 0; i < ticks; i++) {
                tick++;
                time++;
                library.tick(this);
            }
        }
    }

    static final ShowPlace HOME = new ShowPlace("minecraft:overworld", 100, 64, -50, 0);

    static void planAndLimits() {
        ShowPlan plan = plan(40, 0, 20);
        check(plan.events().get(0).tick() == 0 && plan.events().get(2).tick() == 40, "in time order");
        check(plan.length() == 40 + ShowPlan.REST_TICKS && ShowPlan.EMPTY.length() == 0, "length");
        for (int tick : new int[] {-1, ShowPlan.MAX_TICK + 1, Integer.MIN_VALUE}) refused(() -> burst(tick), "tick " + tick);
        burst(ShowPlan.MAX_TICK);
        for (double far : new double[] {128.01, -129, Double.NaN, Double.POSITIVE_INFINITY}) {
            refused(() -> burst(0).at(far, 0, 0), "right " + far);
            refused(() -> burst(0).at(0, far, 0), "up " + far);
            refused(() -> burst(0).at(0, 0, far), "forward " + far);
        }
        check(burst(0).at(1.23456, 0, 0).right() == 1.23, "hundredths");
        refused(() -> plan(new int[ShowPlan.MAX_EVENTS + 1]), "too many events");
        check(plan(new int[ShowPlan.MAX_EVENTS]).events().size() == ShowPlan.MAX_EVENTS, "exactly as many as allowed");
        Star drawing = Showcase.drawing("3".repeat(1024));
        var large = new ShowPlan.Event(0, 0, 0, 0, new ShowPlan.Launch(new Rocket(3, Collections.nCopies(3, Collections.nCopies(3, drawing)))));
        refused(() -> new ShowPlan(Collections.nCopies(60, large)), "too many bytes");
        ShowDraft draft = new ShowDraft(ShowPlan.EMPTY);
        int fit = 0;
        while (draft.apply(new ShowDraft.Change(ShowDraft.Kind.ADD, draft.newId(), large))) fit++;
        check(fit > 10 && fit < 60 && draft.plan().events().size() == fit, "the draft stops at the same limit: " + fit);
        refused(() -> new ShowPlan.Launch(new Rocket(1, List.of())), "a rocket without stars");
        refused(() -> new ShowPlan.Launch(Showcase.FINALE, 0, 2.5, 0), "too fast");
        refused(() -> new ShowPlan.Launch(Showcase.FINALE, 0, Double.NaN, 0), "no speed at all");
        for (int flight = 1; flight <= 3; flight++) {
            var straight = new ShowPlan.Launch(Rocket.single(flight, List.of(drawing)));
            check(straight.straightUp() && straight.lean() == 0 && straight.lifetime() == 10 * flight + 15, "flight " + flight);
            for (int lean : new int[] {-60, -7, 30, 60}) check(ShowPlan.Launch.leaning(straight.rocket(), lean).lean() == lean, "lean " + lean);
        }
    }

    /** Every size flies as high as from a mortar, leans to the audience's right and has time to burn out. */
    static void climbing() {
        Rocket rocket = Rocket.single(1, List.of(Showcase.star(Shapes.PEONY)));
        for (int lean : new int[] {-30, 0, 30}) {
            ShowPlan.Launch launch = ShowPlan.Launch.leaning(rocket, lean);
            check(launch.start(64.5, 70) == 70, "above a hill, leaning " + lean);
            check(launch.start(64.5, 64) == 64.5 && launch.start(90, 64) == 90, "over open ground or in the air");
            check(launch.start(64, 128) == 64, "under the roof of the Nether");
        }
        check(new ShowPlan.Launch(rocket, 1, 0.2, 0).start(64, 70) == 64 && new ShowPlan.Launch(rocket, 0, -1, 0).start(64, 70) == 64, "aimed to the side or down");
        ShowResources.SHOWS.forEach((name, plan) -> plan.events().forEach(event ->
            check(!(event.act() instanceof ShowPlan.Launch launch) || launch.start(64, 70) == 70, "a rocket of " + name)));
    }

    static void shells() {
        Rocket two = Rocket.single(3, List.of(Showcase.star(Shapes.HEART), Showcase.star(Shapes.PEONY)));
        refused(() -> new ShowPlan.Shell(Caliber.CAKE, two, 0), "a cake is no shell");
        refused(() -> new ShowPlan.Shell(Caliber.FIVE_INCH, two, 61), "leans too far");
        refused(() -> new ShowPlan.Shell(Caliber.FIVE_INCH, new Rocket(1, List.of()), 0), "a shell without stars");
        int longest = 0;
        for (Caliber caliber : Caliber.SHELLS) for (int lean : new int[] {0, 30, -60}) for (double yaw : new double[] {0, 90, 200}) {
            ShowPlan plan = new ShowPlan(List.of(new ShowPlan.Event(5, 10, 0, 30, new ShowPlan.Shell(caliber, two, lean)), burst(6)));
            check(plan.length() >= 5 + caliber.rise + ShowPlan.REST_TICKS, "time to burn out: " + plan.length());
            longest = Math.max(longest, plan.length() - 5);
            World w = new World();
            ShowPlace place = new ShowPlace("minecraft:overworld", 100, 64, -50, yaw);
            w.library.put("big", plan, place, false, w);
            w.library.play("big", place, 0);
            w.run(plan.length() + 1);
            check(w.shells.size() == 2 && w.launches.isEmpty() && w.bursts.size() == 1 && w.library.playing().isEmpty(), "both stars once: " + w.shells);
            for (ShellEvent shot : w.shells) {
                double[] from = place.local(shot.fromX(), shot.fromY(), shot.fromZ()), to = place.local(shot.x(), shot.y(), shot.z());
                double angle = Math.toRadians(lean);
                check(shot.caliber() == caliber && shot.rise() == caliber.rise && Math.abs(from[0] - 10) < 1e-6 && Math.abs(from[2] - 30) < 1e-6, "leaves where it stands");
                check(Math.abs(to[0] - 10 - Math.sin(angle) * caliber.height) < 1e-6 && Math.abs(to[1] - Math.cos(angle) * caliber.height) < 1e-6 && Math.abs(to[2] - 30) < 1e-6,
                    caliber + " leaning " + lean + " at " + yaw);
            }
            check(ShowLibrary.describe(plan.events().get(0)).contains(caliber.inches() + "-inch shell, heart + peony"), ShowLibrary.describe(plan.events().get(0)));
        }
        check(longest < 400, "a saved show can stand as late as this: " + longest);
        World w = new World();
        w.library.explode(HOME, new ShowPlan.Shell(Caliber.THIRTY_TWO_INCH, two, 0), w);
        check(w.shells.size() == 2 && w.shells.stream().allMatch(s -> s.y() == HOME.y() && s.rise() == 1), "set off right there");
        // At the top of the world only what fits is thrown, and the show goes on.
        ShowPlace top = new ShowPlace("minecraft:overworld", 0, LaunchEvent.MAX_VERTICAL - 1, 0, 0);
        w.library.put("top", new ShowPlan(List.of(new ShowPlan.Event(0, 0, 0, 0, new ShowPlan.Shell(Caliber.THREE_INCH, two, 0)), burst(3).at(0, 0, 0))), top, false, w);
        w.library.play("top", top, 0);
        w.run(10);
        check(w.shells.size() == 2 && w.bursts.size() == 1, "outside the world");
    }

    static void places() {
        for (double yaw : new double[] {0, 90, -90, 180, 37.5, 725, -1000}) {
            ShowPlace place = new ShowPlace("a:b", 10, 64, -20, yaw);
            double[] world = place.world(3, 4, 5), back = place.local(world[0], world[1], world[2]);
            check(Math.abs(back[0] - 3) < 1e-9 && Math.abs(back[1] - 4) < 1e-9 && Math.abs(back[2] - 5) < 1e-9, "there and back at " + yaw);
            double[] way = place.direction(0, 0, 1);
            check(Math.abs(way[0] + Math.sin(Math.toRadians(yaw))) < 1e-9 && Math.abs(way[2] - Math.cos(Math.toRadians(yaw))) < 1e-9, "forward is where they look");
        }
        // Looking south, right is west.
        check(new ShowPlace("a:b", 0, 0, 0, 0).world(1, 0, 0)[0] == -1, "right");
        check(new ShowPlace("a:b", 0, 0, 0, -44).squared().yaw() == 0 && new ShowPlace("a:b", 0, 0, 0, 316).squared().yaw() == 0
            && new ShowPlace("a:b", 0, 0, 0, 100).squared().yaw() == 90, "squared");
        refused(() -> new ShowPlace("a:b", 4e7, 0, 0, 0), "outside the world");
        refused(() -> new ShowPlace("a:b", 0, Double.NaN, 0, 0), "nowhere");
        refused(() -> new ShowPlace("", 0, 0, 0, 0), "no world");
    }

    static void names() {
        for (String good : List.of("a", "opening_night", "2026-12-31", "x".repeat(32))) check(ShowNames.isName(good), good);
        Path folder = Path.of("world", "skybloom", "shows");
        for (String bad : List.of("", ".", "..", "../x", "..\\x", "a/b", "a\\b", "/etc/passwd", "c:x", "a.json", "A", "å", "a b", "a\0", "a\n", "x".repeat(33), "-a", "_a",
                "con", "nul", "com1", "lpt9", "aux", "~", "a:b", "%2e%2e")) {
            check(!ShowNames.isName(bad), "name " + bad);
            refused(() -> ShowNames.file(folder, bad), "file " + bad);
        }
        check(ShowNames.file(folder, "a").normalize().getParent().equals(folder), "stays in its folder");
    }

    static List<Integer> ticks(List<ShowPlan.Event> events) {
        return events.stream().map(ShowPlan.Event::tick).toList();
    }

    static void playing() {
        ShowPlan plan = plan(0, 5, 5, 10);
        ShowPlayer player = new ShowPlayer(HOME, 0, false, false);
        check(ticks(player.advance(plan, 700)).equals(List.of(0)), "starts at once");
        check(player.advance(plan, 700).isEmpty() && player.position() == 1, "a frozen world plays nothing");
        check(ticks(player.advance(plan, 706)).equals(List.of(5, 5)), "makes up for skipped ticks");
        check(player.advance(plan, 100).isEmpty(), "a clock turned back");
        check(ticks(player.advance(plan, 104)).equals(List.of(10)), "and goes on from there");
        check(player.advance(plan, 1_000_000).isEmpty() && player.position() == 12, "a clock that jumps far");

        player.seek(5);
        player.pause(true);
        for (int i = 0; i < 50; i++) check(player.advance(plan, 1_000_001 + i).isEmpty() && player.position() == 5, "paused");
        player.pause(false);
        check(ticks(player.advance(plan, 1_000_051)).equals(List.of(5, 5)), "no jump after a pause, and nothing lost");
        player.seek(-5);
        check(player.position() == 0, "seek before the start");
        player.seek(Integer.MAX_VALUE);
        player.advance(plan, 1_000_052);
        check(player.done(plan), "seek past the end");

        // Every event once per round, whatever the pace of the clock.
        for (int pace : new int[] {1, 3, 7, 20}) {
            ShowPlayer loop = new ShowPlayer(HOME, 0, false, true);
            Map<Integer, Integer> seen = new TreeMap<>();
            int now = 0;
            for (; now < 70 * 60; now += pace) for (int tick : ticks(loop.advance(plan, now))) seen.merge(tick, 1, Integer::sum);
            check(seen.get(5) == 2 * seen.get(10) && Math.abs(seen.get(0) - 60) <= 1 && !loop.done(plan), "loop at pace " + pace + ": " + seen);
        }
        ShowPlayer shorter = new ShowPlayer(HOME, 500, false, false);
        check(shorter.advance(plan, 1).isEmpty() && shorter.done(plan), "a show cut short while it plays");
        check(new ShowPlayer(HOME, 0, false, true).done(ShowPlan.EMPTY), "an empty loop ends");
        check(new ShowPlayer(HOME, 0, false, true).advance(ShowPlan.EMPTY, 5).isEmpty(), "an empty loop");
    }

    static void library() {
        World w = new World();
        ShowLibrary lib = w.library;
        lib.put("one", plan(0, 5), HOME, false, w);
        refused(() -> lib.put("one", plan(1), HOME, false, w), "the same name");
        refused(() -> lib.put("../one", plan(1), HOME, false, w), "a bad name");
        refused(() -> lib.play("none", HOME, 0), "unknown show");
        lib.play("one", HOME, 0);
        w.run(1);
        check(w.bursts.size() == 1 && w.bursts.get(0).x() == 99 && w.bursts.get(0).y() == 89 && w.bursts.get(0).z() == -20
            && w.bursts.get(0).startTick() == w.time + 1, "where and when: " + w.bursts);
        w.run(ShowPlan.REST_TICKS + 4);
        check(w.bursts.size() == 2 && lib.playing().isEmpty(), "ends by itself");

        // Edited while it plays.
        lib.play("one", HOME, 0);
        w.run(2);
        w.bursts.clear();
        check(lib.add("one", burst(3), w) == 2 && lib.add("one", burst(0), w) == 2, "numbers");
        w.run(10);
        check(w.bursts.size() == 2, "the new one ahead plays, the one behind does not");
        lib.delete("one", w);
        w.run(1);
        check(lib.playing().isEmpty(), "a deleted show stops");
        refused(() -> lib.stop("one"), "stop what does not play");

        // From a data pack.
        w.packs.put("skybloom:gala", plan(0, 1, 2));
        check(lib.key("minecraft:one").equals("one") && lib.key("skybloom:gala").equals("skybloom:gala"), "names");
        refused(() -> lib.add("skybloom:gala", burst(0), w), "a data pack's show cannot be changed");
        refused(() -> lib.edit("skybloom:gala", ANNA, w), "nor edited");
        lib.play("skybloom:gala", HOME, 0);
        w.run(1);
        w.packs.clear();
        w.run(1);
        check(lib.playing().isEmpty(), "a data pack taken out while it plays");
        w.packs.put("skybloom:gala", plan(0, 1, 2));
        lib.play("skybloom:gala", HOME, 0);
        w.gone = true;
        w.run(1);
        check(lib.playing().isEmpty(), "a world that is gone");
        w.gone = false;

        for (int i = 0; i < ShowLibrary.MAX_PLAYING; i++) {
            lib.put("p" + i, plan(0), HOME, false, w);
            lib.play("p" + i, HOME, 0);
        }
        refused(() -> lib.play("skybloom:gala", HOME, 0), "too many at once");
        lib.play("p0", HOME, 0);
        check(lib.stopAll() == ShowLibrary.MAX_PLAYING, "stop all");
        refused(() -> {
            for (int i = 0; i <= ShowLibrary.MAX_SHOWS; i++) lib.put("s" + i, plan(0), HOME, false, w);
        }, "too many shows");
        refused(() -> {
            for (int i = 0; i <= ShowLibrary.MAX_POINTS; i++) lib.setPoint("s" + i, HOME);
        }, "too many points");
        lib.setPoint("s1", HOME);
        lib.removePoint("s1");
        refused(() -> lib.point("s1"), "a removed point");
        lib.put("s1", ShowPlan.EMPTY, HOME, true, w);
        refused(() -> lib.play("s1", HOME, 0), "an empty show");
    }

    /** However crowded a show is, a client's schedule has room for every star it is sent. */
    static void limits() {
        World w = new World();
        List<ShowPlan.Event> events = new ArrayList<>(Collections.nCopies(500, burst(0)));
        var nine = new ShowPlan.Event(30, 0, 0, 0, new ShowPlan.Launch(new Rocket(1, Collections.nCopies(3, Collections.nCopies(3, Showcase.star(3))))));
        events.addAll(Collections.nCopies(3, nine));
        events.add(burst(60));
        w.library.put("wall", new ShowPlan(events), HOME, false, w);
        w.library.play("wall", HOME, 0);
        LaunchSchedule client = new LaunchSchedule(64);
        int most = 0;
        List<Integer> each = new ArrayList<>();
        for (int i = 0; i < 125; i++) {
            int before = w.bursts.size() + w.launches.size() * 9;
            w.run(1);
            each.add(w.bursts.size() + w.launches.size() * 9 - before);
            for (LaunchEvent event : w.bursts.subList(Math.min(before, w.bursts.size()), w.bursts.size())) if (w.launches.isEmpty()) check(client.add(event, w.time), "no room at " + i);
            client.poll(w.time);
        }
        for (int i = 0; i + 20 <= each.size(); i++) most = Math.max(most, each.subList(i, i + 20).stream().mapToInt(n -> n).sum());
        check(most <= ShowLibrary.MAX_STARS, "at most " + most + " in a second");
        check(w.launches.size() == 3, "rockets with many stars get their turn: " + w.launches.size());
        check(w.bursts.size() == ShowLibrary.MAX_STARS + 1, "what comes too late is left out: " + w.bursts.size());
        refused(() -> {
            for (int i = 0; i < 100; i++) w.library.explode(HOME, Showcase.star(3), w);
        }, "explode without end");
    }

    /** Four crowded shows in four places: whoever watches one sees all of it, whatever the others do. */
    static void apart() {
        List<ShowPlan.Event> events = new ArrayList<>();
        for (int tick = 0; tick < 200; tick += 5) events.addAll(Collections.nCopies(10, burst(tick)));
        ShowPlan busy = new ShowPlan(events);
        World alone = new World();
        alone.packs.put("a:show", busy);
        alone.library.play("a:show", HOME, 0);
        alone.run(busy.length() + 20);

        World w = new World();
        LaunchSchedule client = new LaunchSchedule(512);
        for (int i = 0; i < ShowLibrary.MAX_PLAYING; i++) {
            w.packs.put("a:show" + i, busy);
            w.library.play("a:show" + i, HOME.at(5000 * i, 64, 0), 0);
        }
        for (int i = 0, before = 0; i < busy.length() + 20; i++, before = w.bursts.size()) {
            w.run(1);
            for (LaunchEvent event : w.bursts.subList(before, w.bursts.size())) check(client.add(event, w.time), "all of them side by side still have room");
            client.poll(w.time);
        }
        for (int i = 0; i < ShowLibrary.MAX_PLAYING; i++) {
            int at = 5000 * i;
            long seen = w.bursts.stream().filter(event -> Math.abs(event.x() - at) < 200).count();
            check(seen == alone.bursts.size(), "show " + i + " lost stars to the others: " + seen + " of " + alone.bursts.size());
        }

        // Stopping and starting over is no way around the limit, and leaves nothing behind.
        World again = new World();
        again.packs.put("a:show", new ShowPlan(Collections.nCopies(200, burst(0))));
        for (int i = 0; i < 10; i++) {
            again.library.play("a:show", HOME, 0);
            again.run(1);
            again.library.stop("a:show");
        }
        check(again.bursts.size() == ShowLibrary.MAX_STARS, "started over and over: " + again.bursts.size());
        again.run(40);
        check(again.bursts.size() == ShowLibrary.MAX_STARS, "nothing comes after a show was stopped");
    }

    static void editors() {
        World w = new World();
        ShowLibrary lib = w.library;
        lib.put("fest", plan(0, 20), HOME, false, w);
        ShowMessage guess = new ShowMessage(ShowMessage.Kind.CHANGE, "fest", 0, List.of(new ShowDraft.Change(ShowDraft.Kind.ADD, 5, burst(1))));
        lib.receive(BEN, true, guess, w);
        check(lib.plan("fest").events().size() == 2 && w.sent.isEmpty(), "never opened");

        lib.edit("fest", ANNA, w);
        lib.edit("fest", BEN, w);
        ShowBoard anna = new ShowBoard(w.sent.get(ANNA).remove(0), () -> null), ben = new ShowBoard(w.sent.get(BEN).remove(0), () -> null);
        check(anna.plan().equals(lib.plan("fest")), "opened");

        // Both at once, on the same and on different events, in every order the network may give.
        Random random = new Random(7);
        for (int round = 0; round < 400; round++) {
            for (var editor : List.of(Map.entry(ANNA, anna), Map.entry(BEN, ben))) {
                ShowBoard board = editor.getValue();
                List<Integer> ids = new ArrayList<>();
                for (ShowMessage late : w.sent.getOrDefault(editor.getKey(), List.of())) if (random.nextBoolean()) break; else ids.add(0);
                for (int i = 0; i < ids.size(); i++) board.receive(w.sent.get(editor.getKey()).remove(0));
                board.press(52 + random.nextInt(252), 141 + random.nextInt(60), 0, false);
                board.drag(52 + random.nextInt(252), 160);
                board.release();
                switch (random.nextInt(4)) {
                    case 0 -> board.key(68, true, false);
                    case 1 -> board.key(261, false, false);
                    case 2 -> board.key(90, true, random.nextBoolean());
                    default -> board.key(262, false, true);
                }
                if (random.nextInt(3) > 0) for (ShowMessage out : board.outbox()) lib.receive(editor.getKey(), true, ShowMessage.decode(out.encode(), ShowMessage.MAX_FROM_EDITOR), w);
            }
        }
        for (var editor : List.of(Map.entry(ANNA, anna), Map.entry(BEN, ben)))
            for (ShowMessage out : editor.getValue().outbox()) lib.receive(editor.getKey(), true, out, w);
        for (var editor : List.of(Map.entry(ANNA, anna), Map.entry(BEN, ben)))
            for (ShowMessage late : w.sent.get(editor.getKey())) editor.getValue().receive(ShowMessage.decode(late.encode(), ShowMessage.MAX_FROM_SERVER));
        List<String> truth = sorted(lib.plan("fest"));
        check(sorted(anna.plan()).equals(truth) && sorted(ben.plan()).equals(truth), "everyone ends with the same show");
        w.sent.clear();

        // Losing the permission, or the show.
        lib.receive(ANNA, false, new ShowMessage(ShowMessage.Kind.CHANGE, "fest", 0, List.of(new ShowDraft.Change(ShowDraft.Kind.ADD, 5, burst(1)))), w);
        check(sorted(lib.plan("fest")).equals(truth) && w.sent.get(ANNA).get(0).kind() == ShowMessage.Kind.CLOSE, "no longer allowed");
        anna.receive(w.sent.get(ANNA).get(0));
        check(anna.closed(), "closes");
        lib.receive(BEN, true, new ShowMessage(ShowMessage.Kind.PERFORM, "fest", 5, List.of()), w);
        lib.receive(BEN, true, new ShowMessage(ShowMessage.Kind.STOP, "fest"), w);
        lib.receive(BEN, true, new ShowMessage(ShowMessage.Kind.STOP, "fest"), w);
        lib.delete("fest", w);
        check(w.sent.get(BEN).getLast().kind() == ShowMessage.Kind.CLOSE, "deleted under an editor");
        lib.receive(BEN, true, guess, w);
    }

    /** One editor far from the server: every message takes some ticks each way. */
    static final class Remote {
        final World w = new World();
        final ShowBoard board;
        final int delay;
        final Deque<Map.Entry<Integer, ShowMessage>> up = new ArrayDeque<>(), down = new ArrayDeque<>();
        int now;

        Remote(ShowPlan plan, int delay) {
            this.delay = delay;
            w.library.put("far", plan, HOME, false, w);
            w.library.edit("far", ANNA, w);
            board = new ShowBoard(w.sent.get(ANNA).remove(0), () -> Showcase.star(Shapes.PEONY));
        }

        void tick() {
            now++;
            while (!down.isEmpty() && down.peek().getKey() <= now) board.receive(ShowMessage.decode(down.remove().getValue().encode(), ShowMessage.MAX_FROM_SERVER));
            for (ShowMessage out : board.outbox()) up.add(Map.entry(now + delay / 2, out));
            while (!up.isEmpty() && up.peek().getKey() <= now) w.library.receive(ANNA, true, ShowMessage.decode(up.remove().getValue().encode(), ShowMessage.MAX_FROM_EDITOR), w);
            for (ShowMessage out : w.sent.get(ANNA)) down.add(Map.entry(now + delay - delay / 2, out));
            w.sent.get(ANNA).clear();
        }

        /** Until nothing is on its way; then both have the same show. */
        ShowPlan settle() {
            for (int i = 0; i < 2 * delay + 4; i++) tick();
            check(sorted(board.plan()).equals(sorted(w.library.plan("far"))), "the same show at both ends after " + delay);
            return board.plan();
        }
    }

    static final int KEY_Z = 90, KEY_DELETE = 261, KEY_RIGHT = 262;

    static void delays() {
        for (int delay = 0; delay <= 8; delay++) {
            // Added, so that it is the chosen one.
            Remote far = new Remote(ShowPlan.EMPTY, delay);
            far.board.press(120, 128, 0, false);
            far.settle();
            for (int i = 0; i < 20; i++) {
                far.board.key(KEY_RIGHT, false, false);
                far.tick();
            }
            check(ticks(far.settle().events()).equals(List.of(20)), "20 steps at a delay of " + delay + ": " + ticks(far.board.plan().events()));

            for (int wait = 0; wait <= delay + 2; wait++) {
                far.board.key(KEY_RIGHT, false, false);
                far.tick();
                int tick = far.board.plan().events().get(0).tick();
                far.board.key(KEY_DELETE, false, false);
                for (int i = 0; i < wait; i++) {
                    far.tick();
                    check(far.board.plan().events().isEmpty(), "deleted stays deleted, delay " + delay + " after " + i);
                }
                far.board.key(KEY_Z, true, false);
                check(ticks(far.settle().events()).equals(List.of(tick)), "undone after " + wait + " at a delay of " + delay);
            }

            // Someone else changes the same event: before ours it is replaced, after ours it stays.
            int id = far.w.library.shows().get("far").draft().ids().get(0);
            for (boolean first : new boolean[] {true, false}) {
                far.w.library.edit("far", BEN, far.w);
                if (!first) far.board.key(KEY_RIGHT, false, false);
                for (int i = 0; i < delay / 2 + 1 && !first; i++) far.tick();
                far.w.library.receive(BEN, true, new ShowMessage(ShowMessage.Kind.CHANGE, "far", 0, List.of(new ShowDraft.Change(ShowDraft.Kind.CHANGE, id, burst(700)))), far.w);
                if (first) far.board.key(KEY_RIGHT, false, false);
                int tick = far.settle().events().get(0).tick();
                check(first ? tick != 700 : tick == 700, "whoever comes last to the server: " + tick);
            }
        }
    }

    /** The preview runs on after the last event, further than anything may start. */
    static void performAtTheEnd() {
        ShowBoard board = new ShowBoard(new ShowMessage(ShowMessage.Kind.OPEN, "late", 0, new ShowDraft(plan(ShowPlan.MAX_TICK)).all()), () -> null);
        board.key(269, false, false);
        board.key(32, false, false);
        for (int i = 0; i < 20; i++) board.tick();
        board.press(200, 128, 0, false);
        List<ShowMessage> sent = board.outbox();
        check(sent.size() == 1 && sent.get(0).kind() == ShowMessage.Kind.PERFORM && sent.get(0).tick() == ShowPlan.MAX_TICK, "performed: " + sent);
    }

    /** Two add the last one that fits, by count and by size. */
    static void addsAtTheLimit() {
        Star drawing = Showcase.drawing("3".repeat(1024));
        var large = new ShowPlan.Event(0, 0, 0, 0, new ShowPlan.Launch(new Rocket(3, Collections.nCopies(3, Collections.nCopies(3, drawing)))));
        ShowDraft full = new ShowDraft(ShowPlan.EMPTY);
        while (full.apply(new ShowDraft.Change(ShowDraft.Kind.ADD, full.newId(), large))) { }
        while (full.apply(new ShowDraft.Change(ShowDraft.Kind.ADD, full.newId(), burst(0)))) { }
        full.apply(new ShowDraft.Change(ShowDraft.Kind.REMOVE, full.ids().getLast(), null));
        for (ShowPlan start : List.of(plan(new int[ShowPlan.MAX_EVENTS - 1]), full.plan())) {
            // Without and with room made on the server before the second one arrives there.
            for (boolean room : new boolean[] {false, true}) {
                World w = new World();
                w.library.put("full", start, HOME, false, w);
                w.library.edit("full", ANNA, w);
                w.library.edit("full", BEN, w);
                ShowBoard anna = new ShowBoard(w.sent.get(ANNA).remove(0), () -> Showcase.star(Shapes.HEART)), ben = new ShowBoard(w.sent.get(BEN).remove(0), () -> Showcase.star(Shapes.HEART));
                for (ShowBoard board : List.of(anna, ben)) {
                    board.press(120, 128, 0, false);
                    check(board.plan().events().size() == start.events().size() + 1, "room for one");
                }
                for (ShowMessage out : ben.outbox()) w.library.receive(BEN, true, out, w);
                if (room) w.library.remove("full", 1, w);
                for (ShowMessage out : anna.outbox()) w.library.receive(ANNA, true, out, w);
                for (var editor : List.of(Map.entry(ANNA, anna), Map.entry(BEN, ben))) for (ShowMessage late : w.sent.get(editor.getKey())) {
                    editor.getValue().receive(late);
                    editor.getValue().paint(new ShowBoardTest.Canvas(), 0, 0, 0);
                }
                List<String> truth = sorted(w.library.plan("full"));
                check(truth.size() == start.events().size() + 1 && sorted(anna.plan()).equals(truth) && sorted(ben.plan()).equals(truth), "the same full show");
            }
        }
    }

    /** What could only be read in part is saved as it was found, until someone changes it. */
    static void originals() {
        World w = new World();
        ShowOriginals<String> originals = new ShowOriginals<>();
        for (String name : List.of("party", "whole")) w.library.put(name, plan(0, 20), HOME, false, w);
        originals.keep("party", "as found", w.library.plan("party"));
        check(originals.of("whole", w.library.plan("whole")) == null, "nothing was wrong with it");
        w.library.play("party", HOME, 0);
        w.library.edit("party", ANNA, w);
        w.run(100);
        check("as found".equals(originals.of("party", w.library.plan("party"))), "playing and looking change nothing");
        w.library.add("party", burst(5), w);
        check(originals.of("party", w.library.plan("party")) == null, "changed");
        w.library.delete("party", w);
        w.library.put("party", ShowPlan.EMPTY, HOME, false, w);
        check(originals.of("party", w.library.plan("party")) == null, "another show of that name");
    }

    static List<String> sorted(ShowPlan plan) {
        return plan.events().stream().map(Object::toString).sorted().toList();
    }

    static void messages() {
        ShowDraft draft = new ShowDraft(Show.plan());
        ShowMessage whole = new ShowMessage(ShowMessage.Kind.OPEN, "gallery", 0, draft.all());
        byte[] bytes = whole.encode();
        check(ShowMessage.decode(bytes, ShowMessage.MAX_FROM_SERVER).equals(whole), "round trip");
        for (ShowPlan.Act act : List.of(ShowPlan.Launch.leaning(Showcase.FINALE, 0), ShowPlan.Launch.leaning(Showcase.FINALE, -30),
                new ShowPlan.Shell(Caliber.THIRTY_TWO_INCH, Showcase.FINALE, -60))) {
            ShowPlan.Event rocket = new ShowPlan.Event(12_000, -127.99, 0.01, 128, act);
            ShowMessage one = new ShowMessage(ShowMessage.Kind.CHANGE, "a", 12_000, List.of(new ShowDraft.Change(ShowDraft.Kind.CHANGE, -1, rocket), new ShowDraft.Change(ShowDraft.Kind.REMOVE, 3, null)));
            byte[] data = one.encode();
            check(ShowMessage.decode(data, ShowMessage.MAX_FROM_EDITOR).equals(one), "rocket round trip");
            for (int cut = 0; cut < data.length; cut++) {
                byte[] part = Arrays.copyOf(data, cut);
                refused(() -> ShowMessage.decode(part, ShowMessage.MAX_FROM_EDITOR), "cut at " + cut);
            }
            refused(() -> ShowMessage.decode(Arrays.copyOf(data, data.length + 1), ShowMessage.MAX_FROM_EDITOR), "one more byte");
            Random random = new Random(3);
            for (int i = 0; i < 20_000; i++) {
                byte[] bad = data.clone();
                for (int n = random.nextInt(4); n >= 0; n--) bad[random.nextInt(bad.length)] = (byte) random.nextInt();
                try {
                    ShowMessage read = ShowMessage.decode(bad, ShowMessage.MAX_FROM_EDITOR);
                    check(Arrays.equals(read.encode(), bad) || read.changes().size() > 0, "readable");
                } catch (IllegalArgumentException expected) {
                    // Nothing else may come out of broken bytes.
                }
            }
        }
        refused(() -> ShowMessage.decode(new byte[ShowMessage.MAX_FROM_EDITOR + 1], ShowMessage.MAX_FROM_EDITOR), "too long");
        refused(() -> new ShowMessage(ShowMessage.Kind.STOP, "../x"), "bad name");
        // The largest event anyone can make still fits what the game lets a client send.
        Star drawing = Showcase.drawing("3".repeat(1024));
        var large = new ShowPlan.Event(0, 0, 0, 0, new ShowPlan.Launch(new Rocket(3, Collections.nCopies(3, Collections.nCopies(3, drawing)))));
        check(new ShowMessage(ShowMessage.Kind.CHANGE, "x".repeat(32), 0, List.of(new ShowDraft.Change(ShowDraft.Kind.ADD, 1, large))).encode().length < ShowMessage.MAX_FROM_EDITOR, "largest event");
        check(ShowMessage.MAX_FROM_SERVER < 1_000_000, "the largest show in one message");
    }

    static void texts() {
        check(SkyText.parse("hello").text().equals("HELLO") && SkyText.parse("hello").shape() == Shapes.LETTERS, "plain");
        check(SkyText.parse("red,yellow hi").colors().equals(List.of(14, 4)) && SkyText.parse("red,yellow hi").text().equals("HI"), "dyes");
        check(SkyText.parse("RED alert").text().equals("RED ALERT") && SkyText.parse("red").text().equals("RED"), "a word that is a color");
        check(SkyText.parse("red,nocolor hi").text().equals("RED,NOCOLOR HI"), "not colors");
        for (int id = 0; id < Dyes.COUNT; id++) check(SkyText.nearest(Dyes.glow(id)).equals(List.of(id)), "a dye is its own nearest: " + Dyes.name(id));
        check(SkyText.nearest(0xff0000).contains(14) && SkyText.nearest(0xffffff).equals(List.of(0)), "red and white");
        for (int rgb = 0; rgb < 0x1000000; rgb += 0x10307) check(SkyText.nearest(rgb).size() <= 2, "one or two");
        for (String bad : List.of("", "   ", "[]", "#ff0000 []", "red,red,red,red,red hi")) refused(() -> SkyText.parse(bad), "text " + bad);
    }

    /** The finished shows: as long as promised, inside every limit, and nothing of them held back. */
    static void examples() {
        for (var show : ShowResources.SHOWS.entrySet()) {
            ShowPlan plan = show.getValue();
            World w = new World();
            w.packs.put("skybloom:" + show.getKey(), plan);
            w.library.play("skybloom:" + show.getKey(), HOME, 0);
            int stars = plan.events().stream().mapToInt(e -> e.act().stars()).sum();
            w.run(plan.length() + 1);
            check(w.bursts.size() + w.launches.size() + w.shells.size() == plan.events().size() && w.library.playing().isEmpty(), show.getKey() + " plays whole");
            double seconds = plan.length() / 20.0;
            check(seconds >= 15 && seconds <= (show.getKey().equals("gallery") ? 60 : show.getKey().startsWith("village") ? 72 : 40), show.getKey() + " takes " + seconds);
            // A finale: more in the last third than in the first.
            int third = plan.events().getLast().tick() / 3;
            long first = plan.events().stream().filter(e -> e.tick() < third).count(), last = plan.events().stream().filter(e -> e.tick() >= 2 * third).count();
            check(last > first, show.getKey() + " builds up: " + first + " then " + last);
            System.out.println("PASS " + show.getKey() + ": " + plan.events().size() + " events, " + stars + " stars, " + seconds + " s");
        }
    }

    public static void main(String[] args) {
        planAndLimits();
        shells();
        climbing();
        places();
        names();
        playing();
        library();
        limits();
        apart();
        editors();
        delays();
        performAtTheEnd();
        addsAtTheLimit();
        originals();
        messages();
        texts();
        examples();
    }
}
