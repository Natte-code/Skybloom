import dev.skybloom.*;
import java.util.*;

/** What each modifier and color layout does to a burst, and that no three of them together do harm. */
class EffectsTest {
    private static final double[] FRONT = {1, 0, 0, 0, 1, 0, 0, 0, 1};

    /** One spark where it is after some ticks. */
    record At(double x, double y, double z, int color, boolean visible, Sparks.Spark spark) {}

    public static void main(String[] args) {
        sizes();
        timing();
        looks();
        flights();
        breaking();
        words();
        layouts();
        crafting();
        everyThree();
        System.out.println("EffectsTest passed");
    }

    private static Star star(int shape, Modifier... modifiers) {
        String text = shape == Shapes.DRAWING ? Drawing.EXAMPLES.getFirst() : Shapes.isWord(shape) ? "HEJ DU" : "";
        return new Star(shape, List.of(14, 11), List.of(), Distribution.ALTERNATING, Set.of(modifiers), text);
    }

    private static List<Sparks.Spark> sparks(Star star) {
        return Sparks.of(star.shape(), star, FRONT, 5);
    }

    /** Moves sparks as the game does with a loader's particle. Those that have burnt out or broken up are left out. */
    static List<At> fly(List<Sparks.Spark> sparks, int ticks) {
        List<At> out = new ArrayList<>();
        for (Sparks.Spark s : sparks) {
            double x = 0, y = 0, z = 0, vx = s.vx(), vy = s.vy(), vz = s.vz();
            int color = s.color(), age = 0;
            Flight flight = Flight.of(s);
            boolean gone = false;
            for (int t = s.delay(); t < ticks && !gone; t++) {
                if (flight != null) {
                    flight.step(vx, vy, vz);
                    vx = flight.vx;
                    vy = flight.vy;
                    vz = flight.vz;
                }
                age++;
                vy -= 0.04 * s.gravity();
                x += vx;
                y += vy;
                z += vz;
                if (flight != null) {
                    x += flight.dx;
                    y += flight.dy;
                    z += flight.dz;
                }
                vx *= Sparks.DRAG;
                vy *= Sparks.DRAG;
                vz *= Sparks.DRAG;
                if (s.colorAt(age) >= 0) color = s.colorAt(age);
                gone = age >= s.lifetime() || s.pieces(age) > 0;
            }
            if (!gone) out.add(new At(x, y, z, color, s.visible(age), s));
        }
        return out;
    }

    private static double wide(List<At> at) {
        return at.stream().mapToDouble(p -> Math.sqrt(p.x * p.x + p.y * p.y + p.z * p.z)).max().orElseThrow();
    }

    private static double mean(List<At> at, java.util.function.ToDoubleFunction<At> of) {
        return at.stream().mapToDouble(of).average().orElseThrow();
    }

    private static List<At> fly(int shape, int ticks, Modifier... modifiers) {
        return fly(sparks(star(shape, modifiers)), ticks);
    }

    private static void sizes() {
        double plain = wide(fly(Shapes.PEONY, 25));
        for (var size : Map.of(Modifier.SMALL, 0.55, Modifier.LARGE, 1.5, Modifier.GIANT, 2.0).entrySet()) {
            var sparks = sparks(star(Shapes.PEONY, size.getKey()));
            assert Math.abs(wide(fly(sparks, 25)) / plain - size.getValue()) < 0.06 : size;
            // Larger, not more: a giant one costs no more particles than any other.
            assert sparks.size() == sparks(star(Shapes.PEONY)).size() : size;
            assert (sparks.getFirst().style().size() > 1) == (size.getValue() > 1) : size;
            // Rows of words make room for each other.
            Star word = star(Shapes.LETTERS, size.getKey()), one = star(Shapes.LETTERS);
            double gap = rows(word), usual = rows(one);
            assert Math.abs((gap - 4) / (usual - 4) - size.getValue()) < 0.01 : gap + " " + usual;
        }
        // Nothing gets wider than four rockets, not even a giant star in a mortar.
        Watch watch = new Watch();
        run(star(Shapes.PEONY, Modifier.GIANT), Caliber.EIGHT_INCH, watch, 12);
        double fastest = watch.sparks.stream().mapToDouble(s -> Math.sqrt(s.vx() * s.vx() + s.vy() * s.vy() + s.vz() * s.vz())).max().orElseThrow();
        assert fastest < 4 * 0.62 * 1.35 : fastest;
    }

    private static double rows(Star word) {
        var two = Volley.of(Rocket.single(1, List.of(word, word)), 0, 80, 0, 0, 0, 0, 0);
        return two.getFirst().y() - two.getLast().y();
    }

    /** What the game is asked to do, tick by tick. */
    private static class Watch implements Sky.Stage {
        final List<Sparks.Spark> sparks = new ArrayList<>();
        final List<Integer> flashes = new ArrayList<>(), thrown = new ArrayList<>();
        final List<BurstSound> sounds = new ArrayList<>();
        int tick;
        public void spark(double x, double y, double z, Sparks.Spark spark, float size) {
            assert Double.isFinite(x + y + z + spark.vx() + spark.vy() + spark.vz()) && size > 0 && size < 12 : size;
            sparks.add(spark);
            thrown.add(tick);
        }
        public void flash(double x, double y, double z, int color) { flashes.add(tick); }
        public void sound(BurstSound sound, double x, double y, double z) { sounds.add(sound); }
    }

    private static Sky run(Star star, Caliber caliber, Watch watch, int ticks) {
        Sky sky = new Sky(4);
        Sky.Eye eye = new Sky.Eye(0, 100, 50, 180);
        sky.burst(star.shape(), star, caliber, 0, 100, 0, 1000, eye, watch);
        for (watch.tick = 1; watch.tick <= ticks; watch.tick++) sky.tick(1000 + watch.tick, eye, watch);
        return sky;
    }

    private static void timing() {
        Watch late = new Watch(), twice = new Watch(), both = new Watch(), thunder = new Watch(), plain = new Watch();
        run(star(Shapes.PEONY), Caliber.ROCKET, plain, 60);
        run(star(Shapes.PEONY, Modifier.DELAYED), Caliber.ROCKET, late, 60);
        assert late.flashes.equals(List.of(14)) && Collections.min(late.thrown) == 14 && late.sparks.size() == plain.sparks.size() : late.flashes;
        run(star(Shapes.PEONY, Modifier.DOUBLE_BURST), Caliber.ROCKET, twice, 60);
        assert twice.flashes.equals(List.of(0, 16)) && twice.sparks.size() == plain.sparks.size() * 3 / 2 : twice.flashes;
        run(star(Shapes.PEONY, Modifier.DOUBLE_BURST, Modifier.DELAYED, Modifier.THUNDER), Caliber.EIGHT_INCH, both, 60);
        assert both.flashes.equals(List.of(14, 23, 30)) : both.flashes;
        run(star(Shapes.PEONY, Modifier.THUNDER), Caliber.ROCKET, thunder, 60);
        assert thunder.flashes.equals(List.of(0, 9)) : "never more than three flashes a second";
        // A new world forgets what was still to come.
        Watch none = new Watch();
        Sky sky = new Sky(1);
        Sky.Eye eye = new Sky.Eye(0, 100, 50, 180);
        sky.burst(Shapes.PEONY, star(Shapes.PEONY, Modifier.DELAYED), Caliber.ROCKET, 0, 100, 0, 1000, eye, none);
        sky.clear();
        for (int t = 1; t < 60; t++) sky.tick(1000 + t, eye, none);
        assert none.sparks.isEmpty() && none.flashes.isEmpty();
    }

    private static void looks() {
        // A strobe is dark most of the time, and never all of it at once.
        for (int t = 8; t < 40; t++) {
            double lit = mean(fly(Shapes.PEONY, t, Modifier.STROBE), p -> p.visible ? 1 : 0);
            assert lit > 0.15 && lit < 0.42 : t + " " + lit;
        }
        // Crackling sparks all end in pops, near the end of what would have been their life.
        for (Sparks.Spark s : sparks(star(Shapes.PEONY, Modifier.CRACKLE))) {
            int pops = 0;
            for (int age = 1; age <= s.lifetime(); age++) {
                pops += s.pieces(age);
                assert s.pieces(age) == 0 || age > s.lifetime() * 0.6 && age < s.lifetime();
            }
            assert pops == Sparks.POPS : pops;
            Sparks.Spark piece = Sparks.piece(s, new Random(1));
            assert piece.lifetime() < 20 && piece.style().equals(Style.PLAIN) : "a pop is short and is the last";
        }
        // The pieces of a crossette crackle in their turn.
        Sparks.Spark piece = Sparks.piece(sparks(star(Shapes.CROSSETTE, Modifier.CRACKLE)).getFirst(), new Random(1));
        assert piece.split() == 0 && piece.style().pop() > 10 && piece.style().pop() < piece.lifetime() : piece;

        // Both colors of the star, in turn, on the same spark; one color goes around the wheel; gray has somewhere to go too.
        for (List<Integer> dyes : List.of(List.of(14, 11), List.of(14), List.of(0))) {
            Star shifting = new Star(Shapes.PEONY, dyes, List.of(), Distribution.MIXED, Set.of(Modifier.COLOR_SHIFT));
            Set<Integer> seen = new HashSet<>();
            for (int t = 1; t < 45; t++) seen.add(fly(sparks(shifting), t).getFirst().color);
            assert seen.size() > 6 && (dyes.size() == 1 || seen.contains(Dyes.glow(11)) && seen.contains(Dyes.glow(14))) : dyes + " " + seen.size();
        }
        // Mixed colors take turns; in a layout each part has its own turn.
        for (Distribution d : List.of(Distribution.MIXED, Distribution.LAYERED)) {
            Star two = new Star(Shapes.PEONY, List.of(14, 11), List.of(), d, Set.of(Modifier.COLOR_SHIFT));
            assert fly(sparks(two), 3).stream().map(At::color).distinct().count() == (d == Distribution.MIXED ? 1 : 2) : d;
        }
        // With a fade the shift is over when the fade begins.
        Star fading = new Star(Shapes.PEONY, List.of(14, 11), List.of(0), Distribution.MIXED, Set.of(Modifier.COLOR_SHIFT));
        Sparks.Spark s = sparks(fading).getFirst();
        assert s.fade() == Dyes.glow(0) && s.colorAt(s.lifetime() / 2 + 1) == -1 && s.colorAt(s.lifetime() / 4) >= 0;
        // Neighboring pixels of a drawing never become one color.
        for (At a : fly(Shapes.DRAWING, 30, Modifier.COLOR_SHIFT)) for (At b : fly(Shapes.DRAWING, 30, Modifier.COLOR_SHIFT))
            assert (a.spark.color() == b.spark.color()) || a.color != b.color || Math.abs(a.spark.lifetime() - b.spark.lifetime()) > 0 : a + " " + b;
    }

    private static void flights() {
        double usual = mean(fly(Shapes.PEONY, 40), At::y);
        assert mean(fly(Shapes.PEONY, 40, Modifier.HEAVY), At::y) < usual - 3 : "droops";
        assert mean(fly(Shapes.PEONY, 40, Modifier.RISING), At::y) > usual + 3 : "rises";
        // The clouds move west, whichever way the burst faces.
        assert mean(fly(Shapes.PEONY, 40, Modifier.WIND), At::x) < -2.5 && Math.abs(mean(fly(Shapes.PEONY, 40, Modifier.WIND), At::z)) < 0.2;

        // Spinning turns the burst as a whole: every spark as far around as the next, at its distance from the axis.
        var still = fly(Shapes.RING, 30);
        var turned = fly(Shapes.RING, 30, Modifier.SPIN);
        for (int i = 0; i < still.size(); i++) {
            At a = still.get(i), b = turned.get(i);
            assert Math.abs(Math.hypot(a.x, a.z) - Math.hypot(b.x, b.z)) < 0.05;
            double by = Math.atan2(a.x * b.z - a.z * b.x, a.x * b.x + a.z * b.z);
            assert Math.abs(by - 30 * 0.055) < 0.05 : by;
        }
        // Swimming sparks keep moving after the others have stopped, but not away.
        var fish = sparks(star(Shapes.PEONY, Modifier.SWARM));
        var before = fly(fish, 34);
        var after = fly(fish, 38);
        double moved = 0;
        for (int i = 0; i < before.size(); i++) moved += Math.hypot(before.get(i).x - after.get(i).x, before.get(i).z - after.get(i).z) / before.size();
        assert moved > 0.35 && wide(after) < 1.35 * wide(fly(Shapes.PEONY, 38)) : moved + " " + wide(after);
        // A wave lifts one part while it lowers another, and passes.
        var flat = fly(Shapes.HEART, 30);
        var waving = fly(Shapes.HEART, 30, Modifier.WAVE);
        double up = 0, down = 0;
        for (int i = 0; i < flat.size(); i++) {
            up = Math.max(up, waving.get(i).y - flat.get(i).y);
            down = Math.min(down, waving.get(i).y - flat.get(i).y);
            assert Math.abs(waving.get(i).x - flat.get(i).x) < 1e-6;
        }
        assert up > 0.6 && up < 1.9 && down < -0.6 && down > -1.9 : up + " " + down;

        // A mortar's later parts join the first ones where those are by then, however they are steered.
        for (Modifier m : List.of(Modifier.SPIN, Modifier.WIND, Modifier.WAVE, Modifier.SWARM)) {
            List<double[]> place = new ArrayList<>();
            List<Sparks.Spark> rest = new ArrayList<>();
            Watch watch = new Watch() {
                @Override public void spark(double x, double y, double z, Sparks.Spark spark, float size) {
                    if (tick == 3) {
                        place.add(new double[] {x, y - 100, z});
                        rest.add(spark);
                    }
                }
            };
            Star ring = star(Shapes.RING, m);
            run(ring, Caliber.EIGHT_INCH, watch, 6);
            double radius = 0;
            for (int i = 0; i < rest.size(); i++) {
                At at = fly(List.of(rest.get(i)), 27).getFirst();
                assert at.spark.style().began() == 3;
                radius = Math.max(radius, Math.hypot(at.x + place.get(i)[0], at.z + place.get(i)[2]));
            }
            assert !rest.isEmpty() && radius > 15 && radius < (m == Modifier.WIND ? 38 : 30) : m + " " + radius;
        }
    }

    /** Shapes whose sparks are more than one spark each: rows of bees, and balls that open on the way. */
    private static void breaking() {
        // A bee stays a row, whatever steers it: each spark is where the first one was.
        for (Set<Modifier> set : threes(Shapes.BEES)) {
            if (set.contains(Modifier.GOLD_GLITTER)) continue;
            var bees = sparks(star(Shapes.BEES, set.toArray(new Modifier[0])));
            for (int bee = 0; bee < bees.size(); bee += 77) for (int i = 1; i < 7; i++) {
                At head = fly(bees.subList(bee, bee + 1), 34 - i).getFirst(), tail = fly(bees.subList(bee + i, bee + i + 1), 34).getFirst();
                assert Math.abs(head.x - tail.x) + Math.abs(head.y - tail.y) + Math.abs(head.z - tail.z) < 1e-9 : set + " " + i;
            }
        }
        // Piece by piece goes on after the sparks have broken up, and all of it is seen.
        for (int shape : new int[] {Shapes.CLUSTER, Shapes.CROSSETTE}) for (Caliber caliber : Caliber.values()) {
            Watch watch = new Watch();
            run(star(shape, Modifier.PIECE_BY_PIECE, Modifier.CRACKLE), caliber, watch, 6);
            Set<Integer> turns = new TreeSet<>();
            for (Sparks.Spark s : watch.sparks) {
                Sparks.Spark piece = Sparks.piece(s, new Random(1));
                int lit = Sparks.SPLIT_AGE + piece.style().lit();
                assert lit == Math.max(Sparks.SPLIT_AGE, s.style().lit()) && piece.style().pop() > piece.style().lit() + 5 && piece.style().pop() < piece.lifetime() : s + " " + piece;
                turns.add(lit);
            }
            assert turns.size() >= 4 : Shapes.key(shape) + " " + turns;
        }
        // The balls of one layer of a mortar's cluster open together and equally wide.
        Watch balls = new Watch();
        run(star(Shapes.CLUSTER), Caliber.EIGHT_INCH, balls, 6);
        double[] speeds = balls.sparks.stream().mapToDouble(s -> Math.sqrt(s.vx() * s.vx() + s.vy() * s.vy() + s.vz() * s.vz())).sorted().toArray();
        assert speeds.length == 24 && Set.copyOf(balls.thrown).size() == 1 && speeds[23] / speeds[16] < 1.25 : Arrays.toString(speeds);

        // Crackling is heard while it is seen, also where sparks start late or break up first.
        for (int shape : new int[] {Shapes.PEONY, Shapes.CROSSETTE, Shapes.CLUSTER, Shapes.VOLCANO, Shapes.BEES, Shapes.ECHO}) for (Caliber caliber : Caliber.values()) {
            Star star = star(shape, Modifier.CRACKLE);
            Watch watch = new Watch();
            run(star, caliber, watch, 6);
            List<Integer> pops = new ArrayList<>();
            for (int i = 0; i < watch.sparks.size(); i++) {
                Sparks.Spark s = watch.sparks.get(i);
                int start = watch.thrown.get(i) + s.delay() - s.style().began();
                pops.add(start + (s.split() > 0 ? Sparks.SPLIT_AGE + Sparks.piece(s, new Random(i)).style().pop() : s.style().pop()));
            }
            Collections.sort(pops);
            var queue = new BurstSound.Queue(64);
            queue.addBurst(caliber, shape, star, 1, 0, 5, 0, 0, 0, 0, 0);
            var heard = queue.poll(500).stream().filter(s -> s.sound().sound().endsWith("crackle")).mapToLong(BurstSound.Pending::tick).sorted().toArray();
            assert heard.length == (caliber == Caliber.CAKE ? 3 : 6) && heard[0] >= pops.getFirst() - 3 && heard[heard.length - 1] <= pops.getLast() + 3
                && Math.abs(Arrays.stream(heard).average().orElseThrow() - pops.stream().mapToInt(p -> p).average().orElseThrow()) < 6 : Shapes.key(shape) + " " + caliber + Arrays.toString(heard) + pops;
        }
        // The second of a double burst is whole in the table too.
        TablePreview preview = new TablePreview();
        preview.show(star(Shapes.CLUSTER, Modifier.DOUBLE_BURST));
        preview.tick();
        assert preview.count() == 16 : preview.count();
    }

    /** Where the text or drawing has a spark, with the letter or, for a drawing, the pixel column it is in. */
    private static List<double[]> dots(Star star) {
        if (star.shape() == Shapes.DRAWING) {
            return Drawing.dots(star.text()).stream().map(d -> new double[] {d.x(), d.y(), Math.floor(d.x() / 3)}).toList();
        }
        List<double[]> dots = new ArrayList<>();
        for (Letters.Dot d : Letters.dots(star.text(), star.shape() == Shapes.OUTLINE_LETTERS, Sparks.MAX_SPARKS)) dots.add(new double[] {d.x(), d.y(), d.letter()});
        return dots;
    }

    /** With -Dall=true every combination on every shape, which takes minutes; otherwise each combination on one word and one in nine of the rest. */
    private static final boolean ALL = Boolean.getBoolean("all");

    private static void words() {
        // Letters are counted in reading order, over spaces and lines.
        for (boolean outline : new boolean[] {false, true}) {
            var dots = Letters.dots("AB CD", outline, 400);
            assert dots.stream().map(Letters.Dot::letter).distinct().count() == 4;
            double[] x = new double[4], y = new double[4], n = new double[4];
            for (var d : dots) {
                x[d.letter()] += d.x();
                y[d.letter()] += d.y();
                n[d.letter()]++;
            }
            assert x[0] / n[0] < x[1] / n[1] && x[2] / n[2] < x[3] / n[3] && y[0] / n[0] > y[2] / n[2] : "A before B, C before D, and AB on top";
        }
        // One letter after the other, each at once, and all of them well before the word fades.
        var typed = sparks(star(Shapes.LETTERS, Modifier.PIECE_BY_PIECE));
        assert typed.stream().map(s -> s.style().lit()).distinct().count() == 5 : "HEJ DU has five letters";
        for (Sparks.Spark s : typed) assert s.style().lit() < s.lifetime() / 2 && !s.visible(s.style().lit() - 1) && s.visible(s.style().lit());
        for (Sparks.Spark s : sparks(star(Shapes.HEART, Modifier.PIECE_BY_PIECE, Modifier.TRAIL)))
            for (int age = 0; age < s.style().lit(); age++) assert !s.sheds(age) : "nothing gives a dark spark away";
        assert fly(Shapes.LETTERS, 150, Modifier.HOLD).size() > 0 && fly(Shapes.LETTERS, 100).isEmpty();
        assert mean(fly(Shapes.LETTERS, 100, Modifier.HOLD), At::y) > -1 : "hangs still";

        // Every word stays readable with any three modifiers, until it scatters: each letter keeps its form and its place.
        List<Star> texts = new ArrayList<>();
        for (String text : List.of("HEJ DU", "WWWWWWWWWWWWWWWW")) for (int shape : new int[] {Shapes.LETTERS, Shapes.OUTLINE_LETTERS})
            texts.add(new Star(shape, List.of(1), List.of(), Distribution.MIXED, Set.of(), text));
        texts.add(star(Shapes.DRAWING));
        int tried = 0;
        List<Set<Modifier>> threes = threes(Shapes.LETTERS);
        for (int i = 0; i < texts.size(); i++) for (int j = 0; j < threes.size(); j++) {
            if ((i + j) % texts.size() != 0 && !ALL) continue;
            Star text = texts.get(i);
            Set<Modifier> three = threes.get(j);
            tried++;
            Star star = new Star(text.shape(), text.colors(), text.fades(), text.distribution(), three, text.text());
            var sparks = sparks(star);
            int end = sparks.stream().mapToInt(s -> s.style().scatter() > 0 ? s.style().scatter() : s.style().pop() > 0 ? s.style().pop() - 1 : s.lifetime() * 13 / 20).min().orElseThrow();
            int start = Math.max(24, sparks.stream().mapToInt(s -> s.style().lit()).max().orElseThrow());
            // At 65 % of its life a spark still has 85 % of its light.
            assert end - start >= 25 : three + " can be read for " + (end - start) + " ticks only";
            for (int tick : new int[] {start, end}) readable(star, dots(star), fly(sparks, tick), tick);
        }
        assert tried >= threes.size() && threes.size() > 300 && threes.equals(threes(Shapes.DRAWING)) : tried;
        // And then it does scatter.
        var blown = fly(Shapes.LETTERS, 86, Modifier.SCATTER);
        assert wide(blown) > 1.05 * wide(fly(Shapes.LETTERS, 86)) && blown.stream().mapToDouble(At::z).map(Math::abs).max().orElseThrow() > 1 : wide(blown);
    }

    private static void readable(Star star, List<double[]> dots, List<At> at, int tick) {
        int copies = at.size() / dots.size();
        assert copies * dots.size() == at.size() : "every spark is still there";
        double open = 1 - Math.pow(Sparks.DRAG, tick);
        // The size it should have, and the distance between two rows of dots.
        double size = star.modifiers().contains(Modifier.SMALL) ? 0.55 : star.modifiers().contains(Modifier.LARGE) ? 1.5 : star.modifiers().contains(Modifier.GIANT) ? 2 : 1;
        double near = 0.08 + 0.13 * size;
        // A wave leans the letters it passes by up to 18 degrees, and bends large ones a little.
        double leans = star.modifiers().contains(Modifier.WAVE) ? 0.33 * size : 0;
        Map<Double, List<Integer>> letters = new TreeMap<>();
        for (int i = 0; i < dots.size(); i++) letters.computeIfAbsent(dots.get(i)[2], k -> new ArrayList<>()).add(i);
        double lastMiddle = Double.NEGATIVE_INFINITY, lastRow = 0;
        for (List<Integer> letter : letters.values()) {
            double mx = 0, my = 0, ax = 0, ay = 0;
            for (int i : letter) {
                mx += dots.get(i)[0] / letter.size();
                my += dots.get(i)[1] / letter.size();
                ax += at.get(i * copies).x / letter.size();
                ay += at.get(i * copies).y / letter.size();
            }
            for (int i : letter) {
                // A swinging word is a little narrower; nothing else may bend a letter by more than a fraction of a block.
                double x = (dots.get(i)[0] - mx) * size * open, y = (dots.get(i)[1] - my) * size * open;
                double dx = at.get(i * copies).x - ax, dy = at.get(i * copies).y - ay;
                assert Math.abs(dy - y) < near + leans * (1.5 + Math.abs(dots.get(i)[0] - mx)) : star.modifiers() + " bends " + dy + " for " + y + " at " + tick;
                assert dx * Math.signum(x) > Math.abs(x) * 0.8 - near && Math.abs(dx) < Math.abs(x) + near : star.modifiers() + " squeezes " + dx + " for " + x + " at " + tick;
            }
            if (star.shape() != Shapes.DRAWING && Math.abs(my - lastRow) < 3 && lastMiddle > Double.NEGATIVE_INFINITY && my != lastRow && ax < lastMiddle)
                assert mx < 0 : "letters keep their order";
            lastMiddle = ax;
            lastRow = my;
        }
    }

    private static void layouts() {
        // Side by side: the first color left of the second for whoever looks, from any side and for any shape.
        for (int shape = 0; shape < Shapes.COUNT; shape++) for (double angle = 0; angle < 6; angle += 1.3) {
            double[] basis = Facing.basis(0, 0, 0, 40 * Math.cos(angle), 5, 40 * Math.sin(angle), 0);
            Star split = new Star(shape, List.of(14, 11), List.of(), Distribution.SPLIT, Set.of());
            double left = -99, right = 99;
            int reds = 0;
            var sparks = Sparks.of(shape, split, basis, 3);
            for (Sparks.Spark s : sparks) {
                double across = s.vx() * basis[0] + s.vy() * basis[1] + s.vz() * basis[2];
                if (s.color() == Dyes.glow(14)) {
                    left = Math.max(left, across);
                    reds++;
                } else {
                    right = Math.min(right, across);
                }
            }
            assert left <= right + 1e-6 && Math.abs(reds - sparks.size() / 2.0) <= 1 : Shapes.key(shape) + " " + left + " " + right;
        }
        // A swirl changes color several times on the way around, and turns with the distance.
        Star swirl = new Star(Shapes.RING, List.of(14, 11), List.of(), Distribution.SPIRAL, Set.of());
        var ring = new ArrayList<>(sparks(swirl));
        ring.sort(Comparator.comparingDouble(s -> Math.atan2(s.vz(), s.vx())));
        int changes = 0;
        for (int i = 0; i < ring.size(); i++) if (ring.get(i).color() != ring.get((i + 1) % ring.size()).color()) changes++;
        assert changes >= 4 && changes <= 30 : changes;
        for (Distribution d : List.of(Distribution.SPLIT, Distribution.SPIRAL)) {
            Star star = new Star(Shapes.PEONY, List.of(1, 2, 3), List.of(4), d, Set.of(Modifier.GIANT));
            assert Crafting.decodeStar(Crafting.encodeStar(star)).orElseThrow().equals(star);
            assert Table.Settings.unpack(Table.Settings.DEFAULT.press(Table.BUTTON_DISTRIBUTION + d.id()).pack()).distribution() == d;
        }
    }

    private static void crafting() {
        for (var entry : Crafting.MODIFIER_ITEMS.entrySet()) for (int shape : new int[] {Shapes.PEONY, Shapes.LETTERS}) {
            Modifier m = entry.getValue();
            var pattern = shape == Shapes.PEONY ? Crafting.Slot.of("skybloom:peony_pattern") : Crafting.Slot.letters("skybloom:letters_pattern", "Hej");
            var made = Crafting.star(List.of(pattern, Crafting.Slot.of(Crafting.GUNPOWDER), Crafting.Slot.of("minecraft:red_dye"), Crafting.Slot.of(entry.getKey())));
            assert made.isPresent() == ModifierCatalog.fits(m, shape) : m + " on " + shape;

            // The table agrees with the grid and says why not.
            List<Table.Item> table = new ArrayList<>(Collections.nCopies(Table.INPUTS, Table.Item.EMPTY));
            table.set(Table.PATTERN, new Table.Item(pattern.itemId(), 1, null, null, shape == Shapes.PEONY ? "" : "HEJ"));
            table.set(Table.GUNPOWDER, Table.Item.of(Crafting.GUNPOWDER, 1));
            table.set(Table.COLORS, Table.Item.of("minecraft:red_dye", 1));
            table.set(Table.MODIFIERS + 2, Table.Item.of(entry.getKey(), 1));
            var outcome = Table.outcome(table, Table.Settings.DEFAULT);
            assert outcome.ready() == made.isPresent() : m;
            if (made.isPresent()) assert outcome.design().equals(made.get()) && outcome.cost().get(Table.MODIFIERS + 2) == 1;
            else assert outcome.problem() == (shape == Shapes.PEONY ? Table.Problem.WORDS_ONLY : Table.Problem.SHAPES_ONLY) && outcome.cost().stream().allMatch(c -> c == 0);
            table.set(Table.MODIFIERS, Table.Item.of(entry.getKey(), 1));
            if (made.isPresent()) assert Table.outcome(table, Table.Settings.DEFAULT).problem() == Table.Problem.SAME_MODIFIER;
        }
        assert ModifierCatalog.fits(Modifier.HOLD, Shapes.DRAWING) && !ModifierCatalog.fits(Modifier.HOLD, Shapes.HEART);

        // Stars from before these modifiers are the same bytes and the same burst.
        Star old = new Star(Shapes.PEONY, List.of(4, 1), List.of(14), Distribution.CORE, Set.of(Modifier.TRAIL, Modifier.PHANTOM_SLOW_FALL));
        assert Arrays.equals(Crafting.encodeStar(old), new byte[] {3, 2, 4, 1, 1, 14, 5, 2, 0, 5});
        for (Sparks.Spark s : sparks(old)) assert s.style() == Style.PLAIN;
        // A star that has what does nothing to its shape, however it got it, bursts as if it had not.
        assert sparks(star(Shapes.PEONY, Modifier.HOLD)).equals(sparks(star(Shapes.PEONY, Modifier.HOLD, Modifier.SCATTER)));
        for (At at : fly(Shapes.LETTERS, 30, Modifier.STROBE, Modifier.SWARM)) assert at.visible && Math.abs(at.z) < 0.2;
    }

    /** Every allowed choice of up to three modifiers for this shape. */
    private static List<Set<Modifier>> threes(int shape) {
        List<Set<Modifier>> all = new ArrayList<>();
        Modifier[] m = Modifier.values();
        for (int a = 0; a < m.length; a++) for (int b = a; b < m.length; b++) for (int c = b; c < m.length; c++) {
            if (a == b && b != c) continue;
            Set<Modifier> set = EnumSet.of(m[a], m[b], m[c]);
            if (ModifierCatalog.fit(set, shape) && ModifierCatalog.compatibleSelection(set.stream().map(Modifier::key).toList())) all.add(set);
        }
        return all;
    }

    private static void everyThree() {
        List<Integer> shapes = new ArrayList<>(List.of(Shapes.LETTERS, Shapes.OUTLINE_LETTERS, Shapes.DRAWING));
        for (int shape = 0; shape < Shapes.COUNT; shape++) shapes.add(shape);
        Sky.Eye eye = new Sky.Eye(0, 65, 30, 180);
        int n = 0;
        for (int shape : shapes) for (Set<Modifier> three : threes(shape)) {
            Star star = star(shape, three.toArray(new Modifier[0]));
            if (n++ % 9 != 0 && !ALL) continue;
            Caliber caliber = Caliber.values()[n / 9 % 3];
            Sky sky = new Sky(n);
            Watch watch = new Watch();
            sky.burst(shape, star, caliber, 0, 100, 0, 1000, eye, watch);
            for (watch.tick = 1; watch.tick < 45; watch.tick++) sky.tick(1000 + watch.tick, eye, watch);
            assert sky.live() >= 0 && sky.live() <= Sky.MAX_LIVE : three;
            assert watch.sparks.stream().mapToInt(s -> 1 + s.split()).sum() >= 20 && watch.sparks.size() <= (shape == Shapes.DRAWING ? 1024 : 3 * 1.5 * Sparks.MAX_SPARKS) : three + " " + watch.sparks.size();
            for (Sparks.Spark s : watch.sparks) {
                assert s.lifetime() > 0 && s.delay() + s.lifetime() <= 300 && s.style().lit() < s.lifetime() && s.style().pop() < s.lifetime() + s.style().began()
                    && s.style().scatter() < s.lifetime() + s.style().began() && Math.abs(s.gravity()) < 4 : three + " " + s;
            }
            // Everything is over at last, and nothing stays booked.
            for (int t = 45; t < 460; t++) sky.tick(1000 + t, eye, watch);
            assert sky.live() == 0 : three + " leaves " + sky.live();
        }
        assert n > 20_000 : n;

        // Bursts together never pass the shared limit, counted as the loaders' particles behave.
        for (Modifier[] heavy : new Modifier[][] {{Modifier.TRAIL, Modifier.CRACKLE, Modifier.DOUBLE_BURST}, {Modifier.CRACKLE, Modifier.HONEYCOMB_PERSISTENCE, Modifier.SWARM}}) {
            Sky sky = new Sky(9);
            List<int[]> alive = new ArrayList<>();
            Map<int[], Sparks.Spark> of = new IdentityHashMap<>();
            Watch watch = new Watch() {
                @Override public void spark(double x, double y, double z, Sparks.Spark spark, float size) {
                    int[] age = {-spark.delay()};
                    alive.add(age);
                    of.put(age, spark);
                }
            };
            Random random = new Random(1);
            int most = 0;
            for (int t = 0; t < 160; t++) {
                if (t < 60 && t % 2 == 0) for (int shape : new int[] {Shapes.PEONY, Shapes.CROSSETTE})
                    sky.burst(shape, star(shape, heavy), Caliber.EIGHT_INCH, 0, 100, 0, 1000 + t, eye, watch);
                sky.tick(1000 + t, eye, watch);
                List<Sparks.Spark> born = new ArrayList<>();
                alive.removeIf(age -> {
                    Sparks.Spark s = of.get(age);
                    if (++age[0] < 1) return false;
                    int pieces = s.pieces(age[0]);
                    for (int i = 0; i < pieces; i++) born.add(Sparks.piece(s, random));
                    if (pieces == 0 && s.sheds(age[0])) born.add(s.shed(27));
                    if (pieces == 0 && age[0] < s.lifetime()) return false;
                    of.remove(age);
                    return true;
                });
                for (Sparks.Spark s : born) watch.spark(0, 0, 0, s, 1);
                most = Math.max(most, alive.size());
            }
            assert most > 3000 && most <= Sky.MAX_LIVE : most;
        }

        // The table's window shows them all without trouble.
        for (Modifier m : Modifier.values()) for (int shape : new int[] {Shapes.CROSSETTE, Shapes.LETTERS}) {
            TablePreview preview = new TablePreview();
            preview.show(new Rocket(1, List.of(List.of(star(shape, m), star(shape, m)), List.of(star(shape, m)))));
            int most = 0;
            for (int t = 0; t < 250; t++) {
                preview.tick();
                most = Math.max(most, preview.count());
            }
            assert most > 20 && most < 6000 : m + " " + most;
        }
    }
}
