import dev.skybloom.*;
import java.nio.file.Path;
import java.util.*;

/** The shows that come with the mod, and the texts of the show editor. */
class ShowResources {
    static final String[][] TEXTS = {
        {"show.skybloom.title", "Show: %s"},
        {"show.skybloom.time", "%s / %s"},
        {"show.skybloom.track.launches", "Launch"},
        {"show.skybloom.track.bursts", "Bursts"},
        {"show.skybloom.track.words", "Words"},
        {"show.skybloom.kind.launches", "Rocket"},
        {"show.skybloom.kind.bursts", "Burst"},
        {"show.skybloom.kind.words", "Words or drawing"},
        {"show.skybloom.field.time", "Time"},
        {"show.skybloom.field.right", "Right"},
        {"show.skybloom.field.up", "Up"},
        {"show.skybloom.field.forward", "Away"},
        {"show.skybloom.field.lean", "Lean"},
        {"show.skybloom.field.time.hint", "Seconds from the start: click to type, or scroll"},
        {"show.skybloom.field.right.hint", "Blocks to the audience's right (minus is left)"},
        {"show.skybloom.field.up.hint", "Blocks above the show's place"},
        {"show.skybloom.field.forward.hint", "Blocks away from the audience"},
        {"show.skybloom.field.lean.hint", "Degrees it leans to the right (0 is straight up)"},
        {"show.skybloom.empty", "Hold a star, a rocket or a shell and press Add held"},
        {"show.skybloom.none", "Click an event to change it, or drag it to another time. Click again for one hidden under it"},
        {"show.skybloom.add", "Add held"},
        {"show.skybloom.perform", "Play in world"},
        {"show.skybloom.stop", "Stop"},
        {"show.skybloom.copy", "Copy"},
        {"show.skybloom.delete", "Delete"},
        {"show.skybloom.start.hint", "Back to the start (Home)"},
        {"show.skybloom.play.hint", "Preview from the cursor, or pause (Space)"},
        {"show.skybloom.undo.hint", "Undo (Ctrl+Z)"},
        {"show.skybloom.redo.hint", "Redo (Ctrl+Y)"},
        {"show.skybloom.zoom_out.hint", "Show more time (Ctrl+scroll)"},
        {"show.skybloom.zoom_in.hint", "Show less time (Ctrl+scroll)"},
        {"show.skybloom.add.hint", "Add the star, rocket or shell in your hand at the cursor"},
        {"show.skybloom.perform.hint", "Play the show where it stands, from the cursor"},
        {"show.skybloom.stop.hint", "Stop the show in the world"},
        {"show.skybloom.copy.hint", "Add the same half a second later (Ctrl+D)"},
        {"show.skybloom.delete.hint", "Remove it from the show (Delete)"},
    };

    static final int WHITE = 0, ORANGE = 1, MAGENTA = 2, LIGHT_BLUE = 3, YELLOW = 4, PINK = 6, CYAN = 9, PURPLE = 10, BLUE = 11, RED = 14;

    /** Name and show, in the order they are described in the readme. */
    static final Map<String, ShowPlan> SHOWS = new LinkedHashMap<>();
    static {
        SHOWS.put("gallery", Show.plan());
        SHOWS.put("opening_night", openingNight());
        SHOWS.put("winter_sky", winterSky());
        SHOWS.put("grand_finale", grandFinale());
        for (int level = 1; level <= Pyrotechnician.LEVELS; level++) SHOWS.put("village_party_" + level, villageParty(level));
    }

    private static final class Script {
        final List<ShowPlan.Event> events = new ArrayList<>();

        void burst(double seconds, double right, double up, Star star) {
            events.add(new ShowPlan.Event((int) Math.round(seconds * 20), right, up, 40, new ShowPlan.Burst(star)));
        }

        /** The same on both sides. */
        void pair(double seconds, double right, double up, Star star) {
            burst(seconds, -right, up, star);
            burst(seconds, right, up, star);
        }

        void rocket(double seconds, double right, double lean, int flight, Star... stages) {
            Rocket rocket = new Rocket(flight, Arrays.stream(stages).map(List::of).toList());
            events.add(new ShowPlan.Event((int) Math.round(seconds * 20), right, 0, 40, ShowPlan.Launch.leaning(rocket, lean)));
        }

        /** Bursts at this time, so it is thrown a little earlier. */
        void shell(double seconds, double right, int lean, Caliber caliber, Star star) {
            events.add(new ShowPlan.Event((int) Math.round(seconds * 20) - caliber.rise, right, 0, 40, new ShowPlan.Shell(caliber, Rocket.single(Rocket.MAX_FLIGHT, List.of(star)), lean)));
        }

        ShowPlan plan() {
            return new ShowPlan(events);
        }
    }

    private static Star star(int shape, Distribution distribution, List<Integer> colors, List<Integer> fades, Modifier... modifiers) {
        return new Star(shape, colors, fades, distribution, Set.of(modifiers));
    }

    private static Star star(int shape, int color, int fade, Modifier... modifiers) {
        return star(shape, Distribution.MIXED, List.of(color), List.of(fade), modifiers);
    }

    private static Star words(String text, Integer... colors) {
        return new Star(Shapes.LETTERS, List.of(colors), List.of(WHITE), Distribution.GRADIENT, Set.of(), Letters.clean(text));
    }

    /** Half a minute in gold, blue and rose: single rockets, a conversation from side to side, a curtain. */
    static ShowPlan openingNight() {
        Script s = new Script();
        Star comet = star(Shapes.COMET, Distribution.MIXED, List.of(WHITE, YELLOW), List.of(ORANGE), Modifier.TRAIL);
        Star gold = star(Shapes.PEONY, Distribution.MIXED, List.of(YELLOW, ORANGE), List.of(WHITE));
        Star blue = star(Shapes.PEONY, Distribution.MIXED, List.of(BLUE, LIGHT_BLUE), List.of(WHITE));
        Star rose = star(Shapes.CHRYSANTHEMUM, Distribution.RADIAL, List.of(PINK, MAGENTA), List.of(WHITE));
        Star willow = Showcase.star(Shapes.WILLOW);
        s.rocket(1, 0, 0, 3, comet);
        s.burst(4.5, 0, 34, words("Welcome", YELLOW, ORANGE, PINK));
        for (int i = 0; i < 4; i++) s.rocket(8 + i * 0.75, -24 + i * 16, (i - 1.5) * 6, 2, i % 2 == 0 ? gold : blue);
        s.pair(13, 18, 26, star(Shapes.RING, Distribution.ALTERNATING, List.of(YELLOW, LIGHT_BLUE), List.of()));
        s.burst(13.8, 0, 32, star(Shapes.SATURN, Distribution.ALTERNATING, List.of(YELLOW, BLUE), List.of()));
        s.burst(15.5, -20, 28, rose);
        s.burst(16.3, 20, 30, rose);
        s.burst(17.1, 0, 36, star(Shapes.CROSSETTE, YELLOW, WHITE, Modifier.TWINKLE));
        // A breath before the end.
        for (int i = 0; i < 5; i++) s.rocket(19.5, (i - 2) * 12, (i - 2) * 9, 2, comet);
        for (int i = 0; i < 8; i++) s.burst(21.5 + i * 0.3, i % 2 == 0 ? -26 + i * 3 : 26 - i * 3, 24 + i % 3 * 6, i % 3 == 0 ? rose : i % 3 == 1 ? gold : blue);
        s.pair(24.3, 24, 32, willow);
        s.burst(24.6, 0, 38, willow);
        s.burst(24.9, 0, 26, Showcase.star(Shapes.HEART));
        return s.plan();
    }

    /** Slow and cold: drifting snow, falling ice, one tree of light. No loud wall at the end, but a sky full of flakes. */
    static ShowPlan winterSky() {
        Script s = new Script();
        Star flake = star(Shapes.SNOWFLAKE, Distribution.ALTERNATING, List.of(WHITE, LIGHT_BLUE), List.of(), Modifier.TWINKLE);
        Star snow = star(Shapes.DANDELION, WHITE, LIGHT_BLUE, Modifier.PHANTOM_SLOW_FALL);
        Star ice = star(Shapes.WATERFALL, Distribution.LAYERED, List.of(WHITE, LIGHT_BLUE, CYAN), List.of(BLUE), Modifier.TRAIL);
        Star frost = star(Shapes.RING, Distribution.ALTERNATING, List.of(CYAN, WHITE), List.of(), Modifier.AMETHYST_CHIME);
        Star night = star(Shapes.PEONY, Distribution.MIXED, List.of(BLUE, PURPLE), List.of(LIGHT_BLUE));
        s.burst(1, 0, 34, flake);
        s.burst(3.5, -18, 28, snow);
        s.burst(5, 16, 32, snow);
        s.burst(7, 0, 26, frost);
        s.pair(9, 22, 34, flake);
        s.pair(11.5, 14, 36, ice);
        s.burst(12.5, 0, 40, ice);
        s.burst(16, 0, 32, words("Let it snow", WHITE, LIGHT_BLUE, CYAN));
        s.rocket(19, -20, -6, 2, night);
        s.rocket(19.7, 20, 6, 2, night);
        s.rocket(20.4, 0, 0, 3, frost, night, flake);
        s.pair(24.5, 26, 24, snow);
        s.pair(25.3, 13, 32, snow);
        s.burst(26.1, 0, 40, snow);
        for (int i = 0; i < 9; i++) s.burst(27.5 + i * 0.25, (i * 4 % 9 - 4) * 8, 22 + i * 7 % 4 * 6, i % 3 == 2 ? frost : flake);
        s.pair(30.3, 20, 38, ice);
        s.burst(30.6, 0, 30, star(Shapes.CROWN, Distribution.MIXED, List.of(WHITE, YELLOW), List.of(LIGHT_BLUE), Modifier.TWINKLE));
        return s.plan();
    }

    /** A quarter of a minute that only ever gets bigger, for the end of an evening. */
    static ShowPlan grandFinale() {
        Script s = new Script();
        List<Star> wall = List.of(star(Shapes.PEONY, RED, YELLOW), star(Shapes.CROSSETTE, Distribution.MIXED, List.of(YELLOW, WHITE), List.of(ORANGE), Modifier.TWINKLE),
            star(Shapes.CHRYSANTHEMUM, Distribution.RADIAL, List.of(RED, ORANGE, YELLOW), List.of(WHITE)), star(Shapes.DOUBLE_RING, Distribution.ALTERNATING, List.of(PURPLE, CYAN), List.of()),
            star(Shapes.PEONY, PURPLE, PINK));
        Star brocade = Showcase.star(Shapes.BROCADE), willow = Showcase.star(Shapes.WILLOW);
        for (int i = 0; i < 7; i++) s.rocket(0.5 + i * 0.25, (i - 3) * 10, (i - 3) * 7, 2, wall.get(i % wall.size()));
        for (int i = 0; i < 7; i++) s.rocket(4 + i * 0.2, (3 - i) * 10, (i - 3) * 5, 2, wall.get((i + 2) % wall.size()));
        for (int i = 0; i < 10; i++) s.burst(7 + i * 0.25, (i * 3 % 5 - 2) * 13, 18 + i % 3 * 8, wall.get(i % wall.size()));
        s.pair(9.8, 22, 32, brocade);
        s.burst(10.2, 0, 38, brocade);
        // One second of dark, then everything.
        for (int i = 0; i < 24; i++) s.burst(12 + i * 0.12, (i * 2 % 5 - 2) * 14, 16 + i * 5 % 4 * 8, wall.get(i * 3 % wall.size()));
        for (int i = 0; i < 5; i++) s.burst(15.2, (i - 2) * 16, 34 + (i % 2) * 6, i % 2 == 0 ? willow : brocade);
        for (int side = -1; side <= 1; side += 2) s.shell(15.6, side * 20, side * 10, Caliber.EIGHT_INCH, wall.get(2));
        // The last word: thrown while everything else still goes off below.
        s.shell(17, 0, 0, Caliber.SIXTEEN_INCH, brocade);
        return s.plan();
    }

    /** Around the bell, seen from right below: a calm minute that gets busier with the pyrotechnician's skill. */
    static ShowPlan villageParty(int level) {
        List<ShowPlan.Event> events = new ArrayList<>();
        Random random = new Random(level);
        List<Star> stars = VillageParty.stars(level);
        double end = 46;
        int turn = 0;
        for (double at = 2; at < end - 2; at += 4.2 - 0.6 * level) events.add(partyRocket(at, turn++, 2, stars.get(random.nextInt(stars.size()))));
        if (level >= 3) events.add(new ShowPlan.Event(24 * 20, 0, 24, 14, new ShowPlan.Burst(words("Hooray!", YELLOW, ORANGE, PINK))));
        // The end: everyone's favorites at once.
        for (int i = 0; i < 6 + 5 * level; i++) events.add(partyRocket(end + i * 7.0 / (6 + 5 * level), turn++, 1 + i % 2, stars.get(i % stars.size())));
        List<Caliber> shells = level < 4 ? List.of() : level == 4 ? List.of(Caliber.THREE_INCH, Caliber.THREE_INCH, Caliber.FIVE_INCH)
            : List.of(Caliber.FIVE_INCH, Caliber.FIVE_INCH, Caliber.EIGHT_INCH, Caliber.SIXTEEN_INCH);
        for (int i = 0; i < shells.size(); i++) {
            Star star = i == shells.size() - 1 ? Showcase.star(Shapes.BROCADE) : stars.get(i);
            events.add(new ShowPlan.Event((int) ((end + 3 + i * 1.6) * 20), 0, 0, 0, new ShowPlan.Shell(shells.get(i), Rocket.single(Rocket.MAX_FLIGHT, List.of(star)), i == shells.size() - 1 ? 0 : i % 2 == 0 ? -12 : 12)));
        }
        return new ShowPlan(events);
    }

    /** From one of eight places in a ring. */
    private static ShowPlan.Event partyRocket(double seconds, int turn, int flight, Star star) {
        double angle = Math.toRadians(turn * 135);
        return new ShowPlan.Event((int) Math.round(seconds * 20), Math.sin(angle) * 14, 0, Math.cos(angle) * 14, new ShowPlan.Launch(Rocket.single(flight, List.of(star))));
    }

    static void write(Path root) throws Exception {
        for (var show : SHOWS.entrySet()) Generate.write(root, "data/skybloom/skybloom_show/" + show.getKey() + ".json", json(show.getValue()));
    }

    /** The form {@code ShowCodecs} reads. */
    static String json(ShowPlan plan) {
        StringJoiner events = new StringJoiner(",\n", "{\"version\":" + ShowPlan.VERSION + ",\"events\":[\n", "\n]}");
        for (ShowPlan.Event e : plan.events()) {
            String act = "\"star\":" + json(e.face());
            if (e.act() instanceof ShowPlan.Shell shell) {
                act = json(shell.rocket()) + ",\"shell\":\"" + shell.caliber().name().toLowerCase(Locale.ROOT) + "\"" + (shell.lean() == 0 ? "" : ",\"lean\":" + shell.lean());
            } else if (e.act() instanceof ShowPlan.Launch launch) {
                act = json(launch.rocket())
                    + (launch.straightUp() ? "" : ",\"velocity\":" + triple(launch.right(), launch.up(), launch.forward()));
            }
            events.add("{\"tick\":" + e.tick() + ",\"at\":" + triple(e.right(), e.up(), e.forward()) + "," + act + "}");
        }
        return events.toString();
    }

    private static String json(Rocket rocket) {
        StringJoiner stages = new StringJoiner(",");
        for (List<Star> stage : rocket.stages()) stages.add(stage.stream().map(ShowResources::json).collect(java.util.stream.Collectors.joining(",", "[", "]")));
        return "\"rocket\":{\"flight\":" + rocket.flight() + ",\"stages\":[" + stages + "]}";
    }

    private static String triple(double a, double b, double c) {
        return "[" + a + "," + b + "," + c + "]";
    }

    private static String json(Star star) {
        return "{\"shape\":\"" + Shapes.key(star.shape()) + "\",\"colors\":" + dyes(star.colors()) + (star.fades().isEmpty() ? "" : ",\"fades\":" + dyes(star.fades()))
            + ",\"distribution\":\"" + star.distribution().name().toLowerCase(Locale.ROOT) + "\""
            + (star.modifiers().isEmpty() ? "" : ",\"modifiers\":" + star.modifiers().stream().map(m -> "\"" + m.name().toLowerCase(Locale.ROOT) + "\"").toList())
            + (star.text().isEmpty() ? "" : ",\"text\":" + Generate.quote(star.text())) + "}";
    }

    private static String dyes(List<Integer> ids) {
        return ids.stream().map(id -> "\"" + Dyes.name(id) + "\"").toList().toString();
    }

    static void texts(StringJoiner lang) {
        for (String[] text : TEXTS) lang.add("  " + Generate.quote(text[0]) + ": " + Generate.quote(text[1]));
    }
}
