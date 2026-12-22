import dev.skybloom.*;

import java.util.*;

/** One client's sky with other settings, a server that lags and more fireworks than anyone needs. */
class SkyTest {
    private static final Sky.Eye EYE = new Sky.Eye(0, 65, 0, 0);

    private static final class Seen implements Sky.Stage {
        final List<Sparks.Spark> sparks = new ArrayList<>();
        final List<String> sounds = new ArrayList<>();
        final List<Double> sizes = new ArrayList<>();
        int flashes, game, soundsNow;

        public void spark(double x, double y, double z, Sparks.Spark s, float size) {
            assert Double.isFinite(x + y + z) && size > 0 && size < 12 : size;
            sparks.add(s);
            sizes.add((double) size);
        }
        public void flash(double x, double y, double z, int color) { flashes++; }
        public void sound(BurstSound sound, double x, double y, double z) {
            sounds.add(sound.sound());
            soundsNow++;
        }
        @Override public int particles() { return game; }
    }

    private static Star star(int shape, Modifier... modifiers) {
        return new Star(shape, List.of(14, 4), List.of(11), Distribution.MIXED, Set.of(modifiers));
    }

    private static LaunchEvent at(Star star, double z, long tick) {
        return new LaunchEvent(star.shape(), 0, 90, z, tick, 0, star);
    }

    private static Seen burst(Star star, double z, int game) {
        Seen seen = new Seen();
        seen.game = game;
        new Sky(1).burst(star.shape(), star, Caliber.ROCKET, 0, 90, z, 10, EYE, seen);
        return seen;
    }

    public static void main(String[] args) {
        try {
            lag();
            flashes();
            amounts();
            distance();
            crowd();
            breaking();
            voices();
            jump();
        } finally {
            ClientSettings.use(ClientSettings.DEFAULT);
        }
    }

    /**
     * A server at 7 ticks a second: the client's clock runs ahead until it is set back. Every burst
     * must be seen once, soon after it arrives, and what still burns must stay counted.
     */
    private static void lag() {
        for (double tps : new double[] {20, 15, 10, 7}) {
            Sky sky = new Sky(1);
            Seen seen = new Seen();
            Star star = star(Shapes.PEONY);
            double server = 5000;
            long client = 5000, told = 5000, set = 5000;
            int sent = 0, before = 0;
            for (int t = 0; t < 1200; t++) {
                server += tps / 20;
                client++;
                if ((long) server >= set + 20) client = set = (long) server;
                for (; told < (long) server; told++) {
                    if (t > 1000 || told % 21 != 0) continue;
                    assert sky.add(at(star, 30, told + 1), client, EYE) : tps + " TPS: dropped at " + (told + 1) + " of " + client;
                    sent++;
                }
                int live = sky.live();
                sky.tick(client, EYE, seen);
                assert seen.flashes >= before && sent - seen.flashes <= 1 : "each burst starts at once";
                assert live == 0 || seen.flashes > before || sky.live() > live - 200 : "forgot sparks that still burn";
                before = seen.flashes;
            }
            assert seen.flashes == sent && sent > 5 && sky.live() == 0 : tps + " TPS: " + seen.flashes + " of " + sent;
            long blasts = seen.sounds.stream().filter(s -> s.endsWith(".blast_far")).count();
            assert blasts == sent : blasts + " blasts for " + sent;
        }

        // Late, the blast still comes after the flash by as much as the distance says.
        for (boolean delay : new boolean[] {true, false}) {
            ClientSettings.use(ClientSettings.DEFAULT.withSoundDelay(delay));
            Sky sky = new Sky(1);
            Seen seen = new Seen();
            assert sky.add(at(star(Shapes.PEONY), 137, 100), 140, EYE) && !sky.add(at(star(Shapes.PEONY), 137, 100), 141, EYE);
            int heard = -1;
            for (int t = 0; t < 20 && heard < 0; t++) {
                sky.tick(141 + t, EYE, seen);
                assert seen.flashes == 1;
                if (!seen.sounds.isEmpty()) heard = t;
            }
            assert heard == (delay ? 7 : 0) : "heard after " + heard;
        }
        ClientSettings.use(ClientSettings.DEFAULT);

        // The clock set back while a big shell opens and another climbs: nothing waits for it.
        Sky sky = new Sky(1);
        Seen seen = new Seen();
        Star star = star(Shapes.PEONY);
        assert sky.add(ShellEvent.fire(Caliber.EIGHT_INCH, star, 0, 64, 40, 0, 0, 60, 1000, 48), 1000, EYE);
        for (int t = 1001; t <= 1049; t++) sky.tick(t, EYE, seen);
        assert seen.flashes == 1;
        int half = seen.sparks.size();
        for (int t = 1015; t < 1019; t++) sky.tick(t, EYE, seen);
        assert seen.sparks.size() > 1.5 * half : "opens in four ticks";
    }

    private static void flashes() {
        for (int shape = 0; shape < Shapes.COUNT; shape++) {
            Seen usual = burst(star(shape), 20, 0);
            ClientSettings.use(ClientSettings.DEFAULT.withReducedFlashes(true));
            Seen calm = burst(star(shape), 20, 0);
            ClientSettings.use(ClientSettings.DEFAULT);
            assert usual.sparks.size() == calm.sparks.size() : shape;
            for (int i = 0; i < calm.sparks.size(); i++) {
                Sparks.Spark a = usual.sparks.get(i), b = calm.sparks.get(i);
                assert a.vx() == b.vx() && a.swim() == b.swim() && a.spinning() == b.spinning() && a.split() == b.split()
                    && a.delay() == b.delay() && a.lifetime() == b.lifetime() : "calm only changes the light, shape " + shape;
            }
        }
        Star star = star(Shapes.PEONY, Modifier.TWINKLE, Modifier.TRAIL);
        Seen usual = burst(star, 30, 0);
        assert usual.flashes == 1 && usual.sparks.stream().allMatch(Sparks.Spark::twinkle);
        ClientSettings.use(ClientSettings.DEFAULT.withReducedFlashes(true));
        for (int shape = 0; shape < Shapes.COUNT; shape++) {
            for (Modifier modifier : Modifier.values()) {
                Seen calm = new Seen();
                Sky sky = new Sky(1);
                sky.burst(shape, star(shape, modifier), Caliber.ROCKET, 0, 90, 30, 10, EYE, calm);
                for (int t = 11; t < 40; t++) sky.tick(t, EYE, calm);
                assert calm.flashes == 0 && calm.sparks.stream().noneMatch(s -> s.twinkle() || s.style().strobe()) && !calm.sparks.isEmpty() : shape + " " + modifier;
                for (Sparks.Spark s : calm.sparks.subList(0, Math.min(20, calm.sparks.size()))) if (s.split() > 0 || s.style().pop() > 0)
                    assert !Sparks.piece(s, new Random(1)).twinkle() && !Sparks.piece(s, new Random(1)).style().strobe() : shape + " " + modifier;
            }
        }
        Seen calm = burst(star, 30, 0);
        assert calm.sparks.size() == usual.sparks.size() : "as many sparks as before";
        for (int i = 0; i < calm.sparks.size(); i++) {
            for (int shift = 0; shift <= 16; shift += 8) {
                int now = calm.sparks.get(i).color() >> shift & 255, was = usual.sparks.get(i).color() >> shift & 255;
                assert now == was * 7 / 10 && calm.sparks.get(i).fade() >> 24 == 0;
            }
        }
        // Not even a sky without room may flash.
        Sky sky = new Sky(1);
        Seen many = new Seen();
        for (int i = 0; i < 100; i++) sky.burst(star.shape(), star, Caliber.EIGHT_INCH, 0, 90, 30, 10, EYE, many);
        assert many.flashes == 0;
        ClientSettings.use(ClientSettings.DEFAULT);
    }

    /** What is seen in the end, when some have broken up. */
    private static int ends(Seen seen) {
        return seen.sparks.stream().mapToInt(s -> Math.max(1, s.split())).sum();
    }

    /** Fewer sparks, but every letter and picture still whole. */
    private static void amounts() {
        for (int shape = 0; shape < Shapes.COUNT; shape++) {
            int all = ends(burst(star(shape), 30, 0)), some = ends(burst(star(shape), 30, 1)), few = ends(burst(star(shape), 30, 2));
            assert few > 0 && few < some && some < all && few <= all * 0.3 + 1 : Shapes.key(shape) + " " + few + " " + some + " " + all;
        }
        ClientSettings.use(ClientSettings.DEFAULT.withParticles(ParticleBudget.Amount.HIGH));
        assert burst(star(Shapes.PEONY), 30, 2).sparks.size() == burst(star(Shapes.PEONY), 30, 0).sparks.size() : "high does not follow the game";
        ClientSettings.use(ClientSettings.DEFAULT);

        List<Star> words = new ArrayList<>();
        for (int shape : new int[] {Shapes.LETTERS, Shapes.OUTLINE_LETTERS}) {
            for (String text : List.of("I", "HEJ", "HAPPY NEW YEAR!!", "MWMWMWMWMWMWMWMW")) {
                words.add(new Star(shape, List.of(1), List.of(), Distribution.MIXED, Set.of(Modifier.TRAIL), text));
            }
        }
        for (String picture : Drawing.EXAMPLES) {
            for (int size : Drawing.SIZES) words.add(new Star(Shapes.DRAWING, List.of(1), List.of(), Distribution.MIXED, Set.of(Modifier.TRAIL), Drawing.resize(picture, size)));
        }
        for (Star word : words) {
            Seen all = burst(word, 30, 0), few = burst(word, 30, 2);
            assert few.sparks.size() <= all.sparks.size() && few.sparks.stream().filter(Sparks.Spark::trail).count() * 2 <= Math.max(8, all.sparks.stream().filter(Sparks.Spark::trail).count()) : word;
            // Every spark there was still has one nearby, so no part is missing.
            double gap = 0;
            for (Sparks.Spark a : all.sparks) {
                double near = few.sparks.stream().mapToDouble(b -> Math.hypot(Math.hypot(a.vx() - b.vx(), a.vy() - b.vy()), a.vz() - b.vz())).min().orElse(99);
                gap = Math.max(gap, near * 11);
            }
            assert gap < (word.shape() == Shapes.DRAWING ? 5.5 : 1.8) : word + " has a hole of " + gap;
        }
    }

    private static void distance() {
        ClientSettings.use(ClientSettings.DEFAULT.withDistance(64));
        assert burst(star(Shapes.PEONY), 50, 0).flashes == 1;
        Seen none = burst(star(Shapes.PEONY), 70, 0);
        assert none.flashes == 0 && none.sparks.isEmpty();
        // Tails are not drawn either, but everything is still heard.
        Sky sky = new Sky(1);
        Seen seen = new Seen();
        assert sky.add(ShellEvent.fire(Caliber.CAKE, star(Shapes.PEONY), 0, 64, 100, 0, 0, 25, 100, 25), 100, EYE);
        for (int t = 100; t < 160; t++) sky.tick(t, EYE, seen);
        assert seen.sparks.isEmpty() && seen.flashes == 0 && seen.sounds.size() == 2 : seen.sounds;
        ClientSettings.use(ClientSettings.DEFAULT);
    }

    /** Ten players emptying their inventories: bounded, and what is written is whole or not there. */
    private static void crowd() {
        Star word = new Star(Shapes.LETTERS, List.of(1), List.of(), Distribution.MIXED, Set.of(Modifier.TRAIL), "HAPPY NEW YEAR!!");
        Star art = new Star(Shapes.DRAWING, List.of(1), List.of(), Distribution.MIXED, Set.of(), Drawing.resize(Drawing.EXAMPLES.get(1), 32));
        Star heavy = star(Shapes.PEONY, Modifier.TRAIL);
        for (int game = 0; game < 3; game++) {
            Sky sky = new Sky(1);
            Set<Integer> wordSizes = new TreeSet<>();
            int most = 0, taken = 0, loudest = 0;
            Seen seen = new Seen();
            seen.game = game;
            for (int t = 0; t < 400; t++) {
                long now = 1000 + t;
                for (int k = 0; t < 200 && k < 10; k++) {
                    Star star = k % 5 == 0 ? word : k % 5 == 1 ? art : heavy;
                    if (sky.add(new LaunchEvent(star.shape(), 9 * k, 90, 30, now + 1 + k % 3 * 10, 0, star), now, EYE)) taken++;
                }
                seen.soundsNow = 0;
                sky.tick(now, EYE, seen);
                loudest = Math.max(loudest, seen.soundsNow);
                most = Math.max(most, sky.live());
                if (t % 20 == 0) {
                    Seen one = new Seen();
                    one.game = game;
                    sky.burst(word.shape(), word, Caliber.ROCKET, 0, 90, 30, now, EYE, one);
                    wordSizes.add(one.sparks.size());
                }
            }
            assert taken == 2000 && seen.flashes == taken : "every rocket bursts, " + taken + " " + seen.flashes;
            assert most <= 14_000 && most > 2000 : most;
            assert loudest <= 24 : loudest;
            int whole = fewest(word);
            for (int size : wordSizes) assert size == 0 || size >= whole : wordSizes + " but the word needs " + whole;
            for (int t = 1400; t < 1700; t++) sky.tick(t, EYE, seen);
            assert sky.live() == 0;
        }
        // More than can wait are refused rather than kept for ever.
        Sky sky = new Sky(1);
        int room = 0;
        while (room < 5000 && sky.add(at(heavy, 30, 1100), 1000, EYE)) room++;
        assert room == 512 : room;
        sky.clear();
        assert sky.add(at(heavy, 30, 3), 1, EYE) : "a new world starts empty";
    }

    /** A cluster keeps all its balls and a crossette all its arms, however far away and however few sparks are wanted. */
    private static void breaking() {
        for (int shape : new int[] {Shapes.CLUSTER, Shapes.CROSSETTE}) for (Caliber caliber : Caliber.values()) for (Modifier twice : new Modifier[] {Modifier.SILENT, Modifier.DOUBLE_BURST})
            for (double far : new double[] {30, 130, 250}) for (int game = 0; game < 3; game++) {
                Seen seen = new Seen();
                seen.game = game;
                Sky sky = new Sky(1);
                sky.burst(shape, star(shape, twice), caliber, 0, 90, far, 10, EYE, seen);
                for (int t = 11; t < 40; t++) sky.tick(t, EYE, seen);
                assert seen.sparks.size() == (shape == Shapes.CLUSTER ? 8 : 20) * switch (caliber) {
                    case THIRTY_TWO_INCH -> 5;
                    case SIXTEEN_INCH -> 4;
                    case EIGHT_INCH -> 3;
                    case FIVE_INCH -> 2;
                    default -> 1;
                } * (twice == Modifier.SILENT ? 1 : 2) : caliber + " at " + far + ": " + seen.sparks.size();
                for (Sparks.Spark s : seen.sparks) {
                    // Still a ball as wide as it is fast, or the loose arms of a crossette.
                    double speed = Math.sqrt(s.vx() * s.vx() + s.vy() * s.vy() + s.vz() * s.vz());
                    Sparks.Spark piece = Sparks.piece(s, new Random(3));
                    double v = Math.sqrt(piece.vx() * piece.vx() + piece.vy() * piece.vy() + piece.vz() * piece.vz());
                    assert shape == Shapes.CLUSTER ? s.split() >= 12 && v > 0.25 * speed && v < 0.45 * speed : s.split() >= 2 && s.split() <= 9 : s;
                }
            }
    }

    /** More sounds than voices: whistles make way for blasts. */
    private static void voices() {
        Sky sky = new Sky(1);
        for (int i = 0; i < 30; i++) sky.add(new LaunchEvent(Shapes.PEONY, 20 * Math.cos(i), 125, 20 * Math.sin(i), 1001, 0, star(Shapes.PEONY, Modifier.WHISTLE)), 1000, EYE);
        for (int i = 0; i < 10; i++) sky.add(new LaunchEvent(Shapes.PEONY, 20 * Math.cos(i + 0.5), 125, 20 * Math.sin(i + 0.5), 1006, 0, star(Shapes.PEONY)), 1000, EYE);
        for (int t = 1; t < 40; t++) {
            Seen seen = new Seen();
            sky.tick(1000 + t, EYE, seen);
            assert seen.soundsNow <= 24;
            if (t == 5) assert seen.sounds.stream().filter(s -> s.endsWith(".blast_far")).count() == 24 : seen.sounds;
            if (t == 10) assert seen.sounds.stream().filter(s -> s.endsWith(".blast_far")).count() == 10 : seen.sounds;
        }
    }

    /** The game stood still and the server sets its clock ahead: what burns still burns. */
    private static void jump() {
        for (int ahead : new int[] {60, 5000}) {
            Sky sky = new Sky(1);
            Seen seen = new Seen();
            for (int i = 0; i < 40; i++) sky.burst(Shapes.PEONY, star(Shapes.PEONY, Modifier.TRAIL), Caliber.ROCKET, i, 90, 30, 1000, EYE, seen);
            int live = sky.live();
            sky.tick(1000 + ahead, EYE, seen);
            assert live > 5000 && sky.live() == live : live + " and then " + sky.live();
            for (int t = 1; t < 200; t++) sky.tick(1000 + ahead + t, EYE, seen);
            assert sky.live() == 0;
        }
        // A shell that is heard of just before it bursts, as the first thing in a world.
        assert new Sky(1).add(ShellEvent.fire(Caliber.CAKE, star(Shapes.PEONY), 0, 64, 40, 0, 0, 60, 10, 100), 145, EYE);
    }

    /** Fewest sparks the text can be read with. */
    private static int fewest(Star word) {
        return Letters.dots(word.text(), 1).size();
    }
}
