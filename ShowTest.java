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
        final Map<UUID, List<ShowMessage>> sent = new HashMap<>();
        final Map<String, ShowPlan> packs = new HashMap<>();
        final ShowLibrary library = new ShowLibrary(() -> packs);

        public long tick() { return tick; }
        public long time(String dimension) { return gone ? -1 : time; }
        public void burst(String dimension, LaunchEvent event) { bursts.add(event); }
        public void launch(String dimension, ShowPlan.Launch launch, double[] at, double[] velocity) { launches.add(velocity == null ? at : velocity); }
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

    static List<String> sorted(ShowPlan plan) {
        return plan.events().stream().map(Object::toString).sorted().toList();
    }

    static void messages() {
        ShowDraft draft = new ShowDraft(Show.plan());
        ShowMessage whole = new ShowMessage(ShowMessage.Kind.OPEN, "gallery", 0, draft.all());
        byte[] bytes = whole.encode();
        check(ShowMessage.decode(bytes, ShowMessage.MAX_FROM_SERVER).equals(whole), "round trip");
        for (int lean : new int[] {0, -30}) {
            ShowPlan.Event rocket = new ShowPlan.Event(12_000, -127.99, 0.01, 128, ShowPlan.Launch.leaning(Showcase.FINALE, lean));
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
            check(w.bursts.size() + w.launches.size() == plan.events().size() && w.library.playing().isEmpty(), show.getKey() + " plays whole");
            double seconds = plan.length() / 20.0;
            check(seconds >= 15 && seconds <= (show.getKey().equals("gallery") ? 60 : 40), show.getKey() + " takes " + seconds);
            // A finale: more in the last third than in the first.
            int third = plan.length() / 3;
            long first = plan.events().stream().filter(e -> e.tick() < third).count(), last = plan.events().stream().filter(e -> e.tick() >= 2 * third).count();
            check(last > first, show.getKey() + " builds up: " + first + " then " + last);
            System.out.println("PASS " + show.getKey() + ": " + plan.events().size() + " events, " + stars + " stars, " + seconds + " s");
        }
    }

    public static void main(String[] args) {
        planAndLimits();
        places();
        names();
        playing();
        library();
        limits();
        editors();
        messages();
        texts();
        examples();
    }
}
