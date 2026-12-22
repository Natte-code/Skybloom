import dev.skybloom.*;
import java.nio.ByteBuffer;
import java.util.*;

/** Words in the sky: what a name becomes, how it is stored and sent, how it is made, and that it can be read. */
class LettersTest {
    private static final String EVERYTHING = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789!?.,-+&':/#%()\u2665\u2605\u00c6\u00d8\u00c5\u00c4\u00d6\u00dc\u00c9";
    private static final double[] FRONT = {1, 0, 0, 0, 1, 0, 0, 0, 1};

    static Star word(String text, Modifier... modifiers) {
        return new Star(Shapes.LETTERS, List.of(14, 4), List.of(), Distribution.GRADIENT, Set.of(modifiers), text);
    }

    static boolean rejected(Runnable task) {
        try {
            task.run();
            return false;
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    public static void main(String[] args) {
        names();
        storage();
        making();
        table();
        reading();
        bursts();
        System.out.println("LettersTest passed");
    }

    private static void names() {
        String[][] cases = {{"hej", "HEJ"}, {"  Gott   nytt \u00e5r! ", "GOTT NYTT \u00c5R!"}, {"i <3 u", "I \u2665 U"}, {"\u00f1and\u00fa", "NANDU"},
            {"\ud83d\ude00a\ud83d\ude00", "A"}, {"\n\t", ""}, {"", ""}, {"[]{}", ""}, {"stra\u00dfe", "STRASSE"}, {"0123456789abcdefgh", "0123456789ABCDEF"},
            {"abcdefghijklmno p", "ABCDEFGHIJKLMNO"}, {"\u4f60\u597d", ""}};
        for (String[] c : cases) assert Letters.clean(c[0]).equals(c[1]) : c[0] + " -> " + Letters.clean(c[0]);
        assert Letters.clean(null).isEmpty();
        Random random = new Random(1);
        for (int i = 0; i < 100_000; i++) {
            StringBuilder junk = new StringBuilder();
            for (int n = random.nextInt(40); n > 0; n--) junk.append((char) random.nextInt(random.nextBoolean() ? 256 : 65536));
            String clean = Letters.clean(junk.toString());
            assert clean.length() <= Letters.MAX_LENGTH && clean.equals(Letters.clean(clean)) : junk;
            if (!clean.isEmpty()) word(clean);
        }
    }

    private static void storage() {
        for (int i = 0; i < EVERYTHING.length(); i++) {
            Star star = word(EVERYTHING.substring(i, Math.min(EVERYTHING.length(), i + Letters.MAX_LENGTH)));
            byte[] bytes = Crafting.encodeStar(star);
            assert bytes.length == star.encodedSize() && bytes.length <= Star.MAX_ENCODED_SIZE && Crafting.decodeStar(bytes).orElseThrow().equals(star);
            LaunchEvent launch = new LaunchEvent(Shapes.LETTERS, 1, 2, 3, 4, 5, star);
            assert LaunchEvent.decode(launch.encode()).equals(launch);
            Rocket rocket = new Rocket(3, List.of(List.of(star, star, star), List.of(star, star, star), List.of(star, star, star)));
            assert Rocket.decode(rocket.encode()).equals(rocket);
            for (int cut = 0; cut < bytes.length; cut++) assert Crafting.decodeStar(Arrays.copyOf(bytes, cut)).isEmpty() : cut;
        }
        // Every other shape is stored exactly as before letters existed.
        for (int shape = 0; shape < Shapes.COUNT; shape++) {
            Star star = Showcase.star(shape);
            assert star.text().isEmpty() && Crafting.encodeStar(star).length
                == 5 + star.colors().size() + star.fades().size() + star.modifiers().size();
        }
        // Only text a star could have been made with, and only on letters.
        for (String bad : List.of("", "hej", " A", "A ", "A  B", "A[", "ABCDEFGHIJKLMNOPQ")) assert rejected(() -> word(bad)) : bad;
        assert rejected(() -> new Star(Shapes.PEONY, List.of(1), List.of(), Distribution.MIXED, Set.of(), "A"));
        assert rejected(() -> new Star(Shapes.LETTERS, List.of(1), List.of(), Distribution.MIXED, Set.of()));
        assert rejected(() -> new LaunchEvent(Shapes.LETTERS, 0, 0, 0, 0, 0));
        assert Star.lenient(Shapes.LETTERS, List.of(1), List.of(), Distribution.MIXED, Set.of(), "[").text().equals("?");
        assert Star.lenient(Shapes.RING, List.of(1), List.of(), Distribution.MIXED, Set.of(), "A").text().isEmpty();
        byte[] good = Crafting.encodeStar(word("AB"));
        Random random = new Random(2);
        for (int i = 0; i < 200_000; i++) {
            byte[] bytes = good.clone();
            bytes[random.nextInt(bytes.length)] = (byte) random.nextInt();
            Crafting.decodeStar(bytes).ifPresent(star -> {
                assert Arrays.equals(Crafting.encodeStar(star), bytes) : star;
            });
        }
    }

    private static void making() {
        Crafting.Slot gunpowder = Crafting.Slot.of(Crafting.GUNPOWDER), red = Crafting.Slot.of(Crafting.dyeItem(14));
        List<Crafting.Slot> grid = Arrays.asList(Crafting.Slot.letters(Patterns.LETTERS.itemId(), "Hej!"), gunpowder, red, null);
        Star star = Crafting.star(grid).orElseThrow();
        assert star.shape() == Shapes.LETTERS && star.text().equals("HEJ!") && Crafting.keptSlot(grid) == 0;
        assert Crafting.star(List.of(Crafting.Slot.letters(Patterns.LETTERS.itemId(), ""), gunpowder, red)).isEmpty() : "nobody has named it";
        assert Crafting.star(List.of(Crafting.Slot.of(Patterns.LETTERS.itemId()), gunpowder, red)).isEmpty();
        Star faded = Crafting.fade(List.of(Crafting.Slot.star(star), red)).orElseThrow();
        assert faded.text().equals("HEJ!") && faded.fades().equals(List.of(14));
        assert Crafting.rocket(List.of(Crafting.Slot.of(Crafting.PAPER), gunpowder, Crafting.Slot.star(faded))).orElseThrow()
            .stages().getFirst().getFirst().equals(faded);
        assert Patterns.byId(Shapes.LETTERS) == Patterns.LETTERS && !Patterns.ALL.contains(Patterns.LETTERS);
        for (Patterns.Pattern p : Patterns.ALL) assert !p.clueItemId().equals(Patterns.LETTERS.clueItemId()) : p;
        Star outline = Crafting.star(List.of(Crafting.Slot.letters(Patterns.OUTLINE_LETTERS.itemId(), "Hej"), gunpowder, red)).orElseThrow();
        assert outline.shape() == Shapes.OUTLINE_LETTERS && outline.text().equals("HEJ");
        Set<String> earned = new HashSet<>();
        new LaunchAwards().launch(new UUID(1, 2), Rocket.single(1, List.of(star)), 0, java.time.Instant.EPOCH, java.time.ZoneOffset.UTC, earned::add);
        assert earned.contains("written_in_the_sky") : earned;
    }

    private static Table.Item pattern(String text) {
        return new Table.Item(Patterns.LETTERS.itemId(), 1, null, null, text);
    }

    private static void table() {
        List<Table.Item> table = new ArrayList<>(Collections.nCopies(Table.INPUTS, Table.Item.EMPTY));
        table.set(Table.PATTERN, pattern(""));
        table.set(Table.COLORS, Table.Item.of(Crafting.dyeItem(14), 1));
        table.set(Table.GUNPOWDER, Table.Item.of(Crafting.GUNPOWDER, 1));
        assert Table.accepts(Table.PATTERN, pattern("")) && Table.outcome(table, Table.Settings.DEFAULT).problem() == Table.Problem.NO_TEXT;
        table.set(Table.PATTERN, pattern("HI"));
        Star star = (Star) Table.outcome(table, Table.Settings.DEFAULT).design();
        assert Table.outcome(table, Table.Settings.DEFAULT).ready() && star.text().equals("HI");

        // A blueprint asks for the pattern with its own word, not any letters pattern.
        List<Table.Item> plan = new ArrayList<>(Collections.nCopies(Table.INPUTS, Table.Item.EMPTY));
        plan.set(Table.BLUEPRINT, new Table.Item(Table.BLUEPRINT_ITEM, 1, star, null));
        List<Table.Item> has = new ArrayList<>(Collections.nCopies(Table.PLAYER_SLOTS, Table.Item.EMPTY));
        has.set(0, pattern("NO"));
        has.set(1, Table.Item.of(Crafting.GUNPOWDER, 9));
        has.set(2, Table.Item.of(Crafting.dyeItem(14), 9));
        assert Table.needs(plan, has).getFirst().missing() && !new TableView.State(plan, has, Table.Settings.DEFAULT).canFill();
        has.set(3, pattern("HI"));
        assert Table.needs(plan, has).stream().noneMatch(Table.Need::missing) && new TableView.State(plan, has, Table.Settings.DEFAULT).canFill();
    }

    /** Where the sparks are after this many ticks, moved as the game moves them. */
    static double[][] fly(List<Sparks.Spark> sparks, int ticks) {
        double[][] at = new double[sparks.size()][3];
        for (int i = 0; i < at.length; i++) {
            Sparks.Spark s = sparks.get(i);
            double vx = s.vx(), vy = s.vy(), vz = s.vz();
            for (int t = 0; t < ticks; t++) {
                vy -= 0.04 * s.gravity();
                at[i][0] += vx;
                at[i][1] += vy;
                at[i][2] += vz;
                vx *= Sparks.DRAG;
                vy *= Sparks.DRAG;
                vz *= Sparks.DRAG;
            }
        }
        return at;
    }

    /** Between opening and fading, every spark must lie by a stroke of its letter and every stroke must have one. */
    private static void reading() {
        List<String> texts = new ArrayList<>(List.of("HEJ", "SKYBLOOM", "GOTT NYTT \u00c5R!", "I \u2665 U", "WWWWWWWWWWWWWWWW", "WWW WWW WWW WWW", "\u00c5\u00c4\u00d6 \u00c5\u00c4\u00d6"));
        for (char c : EVERYTHING.toCharArray()) texts.add(String.valueOf(c));
        Set<List<Letters.Dot>> glyphs = new HashSet<>();
        for (String text : texts) {
            List<Letters.Dot> dots = Letters.dots(text, Sparks.MAX_SPARKS);
            if (text.length() == 1) assert glyphs.add(dots) : text + " looks like another character";
            double left = 0, right = 0, top = 0, bottom = 0, close = 9;
            for (Letters.Dot d : dots) {
                left = Math.min(left, d.x());
                right = Math.max(right, d.x());
                top = Math.max(top, d.y());
                bottom = Math.min(bottom, d.y());
                for (Letters.Dot e : dots) if (e != d) close = Math.min(close, Math.hypot(d.x() - e.x(), d.y() - e.y()));
            }
            assert dots.size() <= Sparks.MAX_SPARKS && right - left <= 32 && top - bottom <= 16 : text;
            assert Math.abs(left + right) < 0.01 || text.contains(" ") : text + " is off center " + left + " " + right;
            List<Sparks.Spark> sparks = Sparks.of(Shapes.LETTERS, word(text), FRONT, 7);
            assert sparks.size() <= Sparks.MAX_SPARKS : text + " " + sparks.size();
            for (int tick : new int[] {25, 42}) {
                double[][] at = fly(sparks, tick);
                double open = 1 - Math.pow(Sparks.DRAG, tick), sunk = Arrays.stream(at).mapToDouble(p -> p[1]).average().orElseThrow()
                    - dots.stream().mapToDouble(Letters.Dot::y).average().orElseThrow() * open;
                assert sunk > -2 && sunk < 0 : text + " sank " + sunk;
                boolean[] seen = new boolean[dots.size()];
                for (double[] p : at) {
                    int nearest = 0;
                    double best = 9;
                    for (int i = 0; i < dots.size(); i++) {
                        double off = Math.hypot(p[0] - dots.get(i).x() * open, p[1] - sunk - dots.get(i).y() * open);
                        if (off < best) {
                            best = off;
                            nearest = i;
                        }
                    }
                    assert best < Math.max(0.12, close * 0.5) : text + " spark strays " + best + " of " + close;
                    seen[nearest] = true;
                }
                for (boolean s : seen) assert s : text + " has a gap";
            }
        }
        // Outlined letters: hollow, closed, within the same limits.
        Set<List<Letters.Dot>> outlines = new HashSet<>();
        for (String text : texts) {
            List<Letters.Dot> thin = Letters.dots(text, Sparks.MAX_SPARKS), edge = Letters.dots(text, true, Sparks.MAX_SPARKS);
            if (text.length() == 1) assert outlines.add(edge) : text + " outlined looks like another character";
            assert edge.size() >= 8 && edge.size() <= Sparks.MAX_SPARKS : text + " " + edge.size();
            var x = edge.stream().mapToDouble(Letters.Dot::x).summaryStatistics();
            var y = edge.stream().mapToDouble(Letters.Dot::y).summaryStatistics();
            assert x.getMax() - x.getMin() <= 32.1 && y.getMax() - y.getMin() <= 16.1 : text;
            assert Math.abs(x.getMax() + x.getMin()) < 0.6 || text.contains(" ") : text + " outlined is off center " + x;
            // Every spark has two neighbors along its edge, so no edge has a gap.
            for (Letters.Dot d : edge) {
                double[] near = edge.stream().mapToDouble(e -> Math.hypot(d.x() - e.x(), d.y() - e.y())).sorted().toArray();
                assert near[2] < 1.25 : text + " has a gap of " + near[2];
            }
            Star star = new Star(Shapes.OUTLINE_LETTERS, List.of(1), List.of(), Distribution.MIXED, Set.of(), text);
            assert Sparks.of(star.shape(), star, FRONT, 1).size() <= Sparks.MAX_SPARKS && Crafting.decodeStar(Crafting.encodeStar(star)).orElseThrow().equals(star);
        }
        // Hollow: no spark where the strokes of the thin letter are.
        for (Letters.Dot d : Letters.dots("I", true, 400)) assert Math.abs(d.x()) > 0.5 || Math.abs(d.y()) > 4 : d;

        // Fewer, larger rows for long texts, and never mirrored: L has its foot to the right.
        assert Letters.dots("GOTT NYTT \u00c5R!", 400).stream().map(Letters.Dot::y).distinct().count() > 20;
        assert Letters.dots("L", 400).stream().filter(d -> d.x() > 0.1).allMatch(d -> d.y() < 0);
    }

    private static void bursts() {
        // Seen from any side, reading direction is to the viewer's right.
        for (double angle = 0; angle < 6.2; angle += 0.4) {
            double ex = 40 * Math.cos(angle), ez = 40 * Math.sin(angle);
            double[] basis = Facing.basis(0, 40, 0, ex, 2, ez, 0);
            double side = 0;
            int n = 0;
            for (Sparks.Spark s : Sparks.of(Shapes.LETTERS, word("L"), basis, 3)) {
                // To the right of someone at the eye who looks at the burst.
                double right = s.vx() * (ez / 40) + s.vz() * (-ex / 40);
                double up = s.vx() * basis[3] + s.vy() * basis[4] + s.vz() * basis[5];
                if (up < -0.35) {
                    side += right;
                    n++;
                }
            }
            assert n > 0 && side / n > -0.05 : angle + " " + side / n;
        }
        for (Distribution d : Distribution.values()) {
            Star star = new Star(Shapes.LETTERS, List.of(14, 11), List.of(), d, Set.of(Modifier.TRAIL, Modifier.TWINKLE), "HEJ");
            List<Sparks.Spark> sparks = Sparks.of(Shapes.LETTERS, star, FRONT, 1);
            assert sparks.stream().map(Sparks.Spark::color).distinct().count() > 1 : d;
            assert sparks.stream().filter(Sparks.Spark::trail).count() < sparks.size() / 3 : "trails would fill the letters in";
        }
        // A mortar's word is one word, not three inside each other.
        List<double[]> thrown = new ArrayList<>();
        Sky sky = new Sky(1);
        Sky.Stage stage = new Sky.Stage() {
            @Override public void spark(double x, double y, double z, Sparks.Spark s, float size) { thrown.add(new double[] {s.vx(), s.vy()}); }
            @Override public void flash(double x, double y, double z, int color) {}
            @Override public void sound(BurstSound sound, double x, double y, double z) {}
        };
        sky.burst(Shapes.LETTERS, word("I"), Caliber.EIGHT_INCH, 0, 100, 40, 10, new Sky.Eye(0, 100, 80, 180), stage);
        double top = thrown.stream().mapToDouble(v -> v[1]).max().orElseThrow();
        assert thrown.stream().filter(v -> Math.abs(v[0]) > 0.15).allMatch(v -> Math.abs(v[1]) > top * 0.9) : "serifs at three heights";
        rows(stage, thrown);
    }

    private static void rows(Sky.Stage stage, List<double[]> thrown) {
        // Several words in a rocket are lines of text, first one on top, whatever stages they are in.
        Star peony = Showcase.star(Shapes.PEONY);
        for (List<List<Star>> stages : List.of(List.of(List.of(word("GOTT"), word("NYTT"), word("\u00c5R!"))),
                List.of(List.of(word("GOTT"), peony), List.of(word("NYTT")), List.of(peony, word("\u00c5R!"))))) {
            List<LaunchEvent> words = Volley.of(new Rocket(2, stages), 0, 80, 0, 0.1, 1.5, 0, 100).stream()
                .filter(e -> e.effect() == Shapes.LETTERS).toList();
            assert words.size() == 3 && words.getLast().y() == 80 && words.stream().allMatch(e -> e.x() == 0);
            for (int i = 1; i < 3; i++) {
                double room = words.get(i - 1).y() - words.get(i).y();
                double needs = height(words.get(i - 1).star().text()) / 2 + height(words.get(i).star().text()) / 2;
                assert room > needs + 3 && room < needs + 5 : room + " for " + needs;
            }
            TablePreview preview = new TablePreview();
            preview.show(new Rocket(2, stages));
            for (int i = 0; i < 300; i++) preview.tick();
        }
        // Alone, a word follows the rocket like every other star.
        var alone = Volley.of(new Rocket(2, List.of(List.of(peony), List.of(word("HEJ")))), 0, 80, 0, 0, 0.5, 0, 100);
        assert alone.getLast().y() == 85 : alone;

        // Distance never takes parts of the letters.
        for (double far : new double[] {10, 60, 120, 250}) {
            thrown.clear();
            new Sky(1).burst(Shapes.LETTERS, word("IIII", Modifier.TRAIL), Caliber.ROCKET, 0, 100, 0, 10, new Sky.Eye(0, 100, far, 180), stage);
            assert thrown.size() == Sparks.of(Shapes.LETTERS, word("IIII"), FRONT, 1).size() : far + " " + thrown.size();
        }
    }

    private static double height(String text) {
        var ys = Letters.dots(text, Sparks.MAX_SPARKS).stream().mapToDouble(Letters.Dot::y).summaryStatistics();
        return ys.getMax() - ys.getMin();
    }
}
