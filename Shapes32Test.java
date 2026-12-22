import dev.skybloom.*;
import java.util.*;

/** The eight shapes after Vortex: size, sparks, motion, and that none can be taken for another shape. */
class Shapes32Test {
    static final int FIRST = Shapes.CUBE;
    static final double[] FRONT = {1, 0, 0, 0, 1, 0, 0, 0, 1};
    /** Moments and heights (degrees below the burst) from which the silhouettes are compared. */
    static final int[] TICKS = {12, 24, 40}, BELOW = {10, 45, 75};
    static final int GRID = 56;

    public static void main(String[] args) {
        engines();
        sparks();
        distributions();
        motion();
        volcano();
        cluster();
        silhouettes();
        table();
        System.out.println("Shapes32Test passed");
    }

    private static void engines() {
        for (int shape = FIRST; shape < Shapes.COUNT; shape++) {
            ParticleEngine engine = Shapes.engine(shape);
            String name = Shapes.key(shape);
            assert engine.tips() >= 8 && engine.tips() <= 100 && engine.ticks() >= 20 && engine.ticks() <= 60 : name;
            for (int t = 0; t <= engine.ticks(); t++) {
                int tick = t;
                engine.emit(t, engine.tips(), (i, x, y, z) -> {
                    assert Double.isFinite(x + y + z) && Math.sqrt(x * x + y * y + z * z) <= 13 : name + " " + i + " at " + tick;
                    assert tick > 0 || Double.doubleToRawLongBits(x) == 0 && Double.doubleToRawLongBits(y) == 0 && Double.doubleToRawLongBits(z) == 0 : name;
                });
            }
        }
        for (int[] bad : new int[][] {{-1, 0}, {1000, 0}, {0, -1}, {0, 1000}, {Integer.MIN_VALUE, Integer.MAX_VALUE}}) {
            rejects(() -> Figures.at(Figures.CUBE, bad[0], bad[1]));
            rejects(() -> Cluster.tip(bad[0], bad[1]));
            rejects(() -> Volcano.tip(bad[0], bad[1]));
            rejects(() -> Bees.tip(bad[0], bad[1]));
        }
    }

    private static void rejects(Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("accepted");
    }

    private static void sparks() {
        for (int shape = FIRST; shape < Shapes.COUNT; shape++) {
            String name = Shapes.key(shape);
            for (long seed : new long[] {0, 1, -1, 42, Long.MIN_VALUE, Long.MAX_VALUE}) {
                var burst = Sparks.of(shape, Showcase.star(shape), FRONT, seed);
                assert burst.equals(Sparks.of(shape, Showcase.star(shape), FRONT, seed)) : name;
                assert !burst.equals(Sparks.of(shape, Showcase.star(shape), FRONT, seed + 1)) : name + " looks the same every time";
                // Pieces count too: together they are what the game has to draw.
                int most = burst.stream().mapToInt(s -> Math.max(1, s.split())).sum();
                assert burst.size() <= Sparks.MAX_SPARKS && most <= Sparks.MAX_SPARKS && most >= 200 : name + " " + most;
                for (int tick = 4; tick <= 60; tick += 8) {
                    for (double[] p : fly(burst, tick, seed)) {
                        assert Double.isFinite(p[0] + p[1] + p[2]) && Math.hypot(p[0], p[2]) < 17 && p[1] < 17 && p[1] > -22 : name + " at " + tick + " " + Arrays.toString(p);
                    }
                }
            }
            // A burst without a star, as a data pack may send, has a color too.
            assert Sparks.of(shape, null, FRONT, 1).stream().allMatch(s -> s.color() != 0) : name;
        }
    }

    /** Copying a spark to color or change it must not lose how it moves. */
    private static void distributions() {
        for (int shape = FIRST; shape < Shapes.COUNT; shape++) {
            for (Distribution way : Distribution.values()) {
                Star star = new Star(shape, List.of(1, 4, 14), List.of(0), way, Set.of(Modifier.HONEYCOMB_PERSISTENCE, Modifier.PHANTOM_SLOW_FALL));
                var burst = Sparks.of(shape, star, FRONT, 3);
                assert burst.stream().map(Sparks.Spark::color).distinct().count() >= 2 : Shapes.key(shape) + " " + way;
                assert burst.stream().allMatch(s -> (s.swim() != 0) == (Shapes.key(star.shape()).equals("bees"))) : Shapes.key(shape) + " " + way;
            }
        }
    }

    private static void motion() {
        var bees = Sparks.of(Shapes.BEES, Showcase.star(Shapes.BEES), FRONT, 5);
        assert bees.stream().map(Sparks.Spark::swim).distinct().count() == Bees.TIPS : "every bee its own way";
        // The tail is exactly where the head was, a tick later for each spark.
        for (int i = 1; i < 7; i++) {
            assert bees.get(i).delay() == i && bees.get(i).swim() == bees.get(0).swim();
            double[] head = fly(bees.subList(0, 1), 30 - i, 0).getFirst(), tail = fly(bees.subList(i, i + 1), 30, 0).getFirst();
            for (int axis = 0; axis < 3; axis++) assert head[axis] == tail[axis] : i;
        }
        // They bend, but neither stop nor run away.
        for (int swim : new int[] {1, 6, 7, 12345, Integer.MAX_VALUE, Integer.MIN_VALUE, -3}) {
            double[] v = Sparks.Spark.steer(swim, 0.3, 0.2, -0.4);
            double before = Math.sqrt(0.29), after = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]) * Sparks.DRAG;
            assert after < before && after > 0.95 * before : after;
            assert Arrays.stream(Sparks.Spark.steer(swim, 0, 0, 0)).allMatch(axis -> axis == 0) : "at rest";
        }
        double straight = 0, flown = 0;
        for (int bee = 0; bee < bees.size(); bee += 7) {
            double[] last = {0, 0, 0};
            for (int t = 1; t <= 50; t++) {
                double[] p = fly(bees.subList(bee, bee + 1), t, 0).getFirst();
                flown += Math.sqrt(Math.pow(p[0] - last[0], 2) + Math.pow(p[1] - last[1], 2) + Math.pow(p[2] - last[2], 2));
                last = p;
            }
            straight += Math.sqrt(last[0] * last[0] + last[1] * last[1] + last[2] * last[2]);
        }
        assert straight < 0.8 * flown : "bees fly crooked: " + straight + " of " + flown;
        // Large shells open over several ticks; whoever starts late must fly the same way as the rest.
        for (int shape : new int[] {Shapes.BEES, Shapes.VOLCANO}) {
            var seen = new ArrayList<Integer>();
            var sky = new Sky(4);
            var eye = new Sky.Eye(0, 60, 0, 0);
            Sky.Stage stage = new Sky.Stage() {
                public void spark(double x, double y, double z, Sparks.Spark s, float size) {
                    assert Double.isFinite(x + y + z + s.vx() + s.vy() + s.vz()) && s.lifetime() > 0 && s.delay() >= 0;
                    seen.add(s.swim());
                }
                public void flash(double x, double y, double z, int color) {}
                public void sound(BurstSound sound, double x, double y, double z) {}
            };
            sky.burst(shape, Showcase.star(shape), Caliber.EIGHT_INCH, 0, 110, 30, 10, eye, stage);
            for (long t = 11; t < 40; t++) sky.tick(t, eye, stage);
            assert !seen.isEmpty() && seen.stream().allMatch(s -> (s != 0) == (shape == Shapes.BEES)) : Shapes.key(shape);
        }
    }

    private static void volcano() {
        var burst = Sparks.of(Shapes.VOLCANO, Showcase.star(Shapes.VOLCANO), FRONT, 5);
        assert burst.stream().mapToInt(Sparks.Spark::delay).distinct().count() >= 30 : "keeps erupting";
        assert burst.stream().allMatch(s -> s.vy() > 1.3 * Math.hypot(s.vx(), s.vz())) : "straight up";
        double early = fly(burst, 14, 0).stream().mapToDouble(p -> p[1]).max().orElseThrow(), late = fly(burst, 58, 0).stream().mapToDouble(p -> p[1]).min().orElseThrow();
        assert early > 7 && late < -3 : "up " + early + ", and down past the start " + late;
    }

    private static void cluster() {
        var burst = Sparks.of(Shapes.CLUSTER, Showcase.star(Shapes.CLUSTER), FRONT, 5);
        assert burst.size() == Cluster.BALLS;
        var whole = burst.getFirst();
        double speed = Math.sqrt(whole.vx() * whole.vx() + whole.vy() * whole.vy() + whole.vz() * whole.vz());
        var random = new Random(1);
        double[] middle = new double[3];
        for (int i = 0; i < whole.split(); i++) {
            var piece = Sparks.piece(whole, random);
            double v = Math.sqrt(piece.vx() * piece.vx() + piece.vy() * piece.vy() + piece.vz() * piece.vz());
            assert piece.split() == 0 && piece.color() == whole.color() && v > 0.25 * speed && v < 0.45 * speed : "a ball, not a cloud";
            middle[0] += piece.vx();
            middle[1] += piece.vy();
            middle[2] += piece.vz();
        }
        for (double m : middle) assert Math.abs(m / whole.split()) < 0.3 * speed;
        // The balls stay apart: their middles are further from each other than a ball is wide.
        var centers = fly(burst, Sparks.SPLIT_AGE - 1, 0);
        for (int i = 0; i < centers.size(); i++) for (int j = 0; j < i; j++) {
            double[] a = centers.get(i), b = centers.get(j);
            assert Math.sqrt(Math.pow(a[0] - b[0], 2) + Math.pow(a[1] - b[1], 2) + Math.pow(a[2] - b[2], 2)) > 5 : i + " and " + j;
        }
    }

    /**
     * Every new shape against all others, centered and at the same size, so only the form counts.
     * The difference is 0 for the same picture and about 1 for pictures with nothing in common; two
     * bursts of the same shape show how much is chance.
     */
    private static void silhouettes() {
        double[][][] pictures = new double[Shapes.COUNT][][], again = new double[Shapes.COUNT][][];
        for (int shape = 0; shape < Shapes.COUNT; shape++) {
            pictures[shape] = pictures(shape, 11);
            again[shape] = pictures(shape, 12);
        }
        // The measure sees what is alike: two plain balls.
        double balls = difference(pictures[Shapes.PEONY], pictures[Shapes.DANDELION]);
        double least = 1;
        String closest = "";
        for (int shape = FIRST; shape < Shapes.COUNT; shape++) {
            double chance = difference(pictures[shape], again[shape]);
            for (int other = 0; other < Shapes.COUNT; other++) {
                if (other == shape) continue;
                double d = difference(pictures[shape], pictures[other]);
                String pair = Shapes.key(shape) + " and " + Shapes.key(other);
                if (d < least) {
                    least = d;
                    closest = pair;
                }
                assert d > 0.2 : pair + " differ by " + d;
                // A volcano and bees throw their sparks anew each time; what sets them apart is how they move.
                assert shape == Shapes.VOLCANO || shape == Shapes.BEES || d > 2 * chance : pair + " differ by " + d + ", chance " + chance;
            }
        }
        assert balls < least : balls;
        System.out.println("Two balls: " + balls + ". Most alike: " + closest + ", " + least);
    }

    private static double difference(double[][] a, double[][] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) {
            double both = 0;
            for (int k = 0; k < a[i].length; k++) both += a[i][k] * b[i][k];
            sum += (1 - both) / a.length;
        }
        return sum;
    }

    private static double[][] pictures(int shape, long seed) {
        double[][] pictures = new double[TICKS.length * BELOW.length][];
        for (int v = 0; v < BELOW.length; v++) {
            double angle = Math.toRadians(BELOW[v]);
            double[] basis = Facing.basis(0, 0, 0, 0, -40 * Math.sin(angle), 40 * Math.cos(angle), 180);
            var burst = Sparks.of(shape, Showcase.star(shape), basis, seed);
            for (int t = 0; t < TICKS.length; t++) pictures[v * TICKS.length + t] = picture(fly(burst, TICKS[t], seed), basis);
        }
        return pictures;
    }

    /** How much light falls on each square of a grid, a little blurred, with length 1. */
    private static double[] picture(List<double[]> at, double[] basis) {
        int n = at.size();
        double[] px = new double[n], py = new double[n];
        double mx = 0, my = 0, size = 0;
        for (int i = 0; i < n; i++) {
            double[] p = at.get(i);
            px[i] = p[0] * basis[0] + p[1] * basis[1] + p[2] * basis[2];
            py[i] = p[0] * basis[3] + p[1] * basis[4] + p[2] * basis[5];
            mx += px[i] / n;
            my += py[i] / n;
        }
        for (int i = 0; i < n; i++) size += (Math.pow(px[i] - mx, 2) + Math.pow(py[i] - my, 2)) / n;
        double scale = GRID / (5 * Math.sqrt(size));
        double[] light = new double[GRID * GRID];
        for (int i = 0; i < n; i++) {
            double x = (px[i] - mx) * scale + GRID / 2.0, y = (py[i] - my) * scale + GRID / 2.0;
            for (int gy = Math.max(0, (int) y - 2); gy <= Math.min(GRID - 1, (int) y + 2); gy++)
                for (int gx = Math.max(0, (int) x - 2); gx <= Math.min(GRID - 1, (int) x + 2); gx++)
                    light[gy * GRID + gx] += Math.exp(-(Math.pow(gx + 0.5 - x, 2) + Math.pow(gy + 0.5 - y, 2)));
        }
        // The eye sees where there is light more than how much. Around the mean, 1 is the same and 0 is chance.
        double mean = 0, length = 0;
        for (int i = 0; i < light.length; i++) mean += (light[i] = Math.min(1, light[i])) / light.length;
        for (int i = 0; i < light.length; i++) length += Math.pow(light[i] -= mean, 2);
        for (int i = 0; i < light.length; i++) light[i] /= Math.sqrt(length);
        return light;
    }

    /** Where the sparks and their pieces are after some ticks, by the game's rules. */
    private static List<double[]> fly(List<Sparks.Spark> sparks, int ticks, long seed) {
        List<double[]> at = new ArrayList<>();
        Random random = new Random(seed);
        for (Sparks.Spark s : sparks) fly(s, 0, 0, 0, ticks - s.delay(), random, at);
        return at;
    }

    private static void fly(Sparks.Spark s, double x, double y, double z, int ticks, Random random, List<double[]> at) {
        double vx = s.vx(), vy = s.vy(), vz = s.vz();
        for (int t = 0; t < ticks; t++) {
            if (s.spinning()) {
                double old = vx;
                vx = Sparks.Spark.turnX(old, vz);
                vz = Sparks.Spark.turnZ(old, vz);
            }
            if (s.swim() != 0) {
                double[] v = Sparks.Spark.steer(s.swim() + t, vx, vy, vz);
                vx = v[0];
                vy = v[1];
                vz = v[2];
            }
            vy -= 0.04 * s.gravity();
            x += vx;
            y += vy;
            z += vz;
            vx *= Sparks.DRAG;
            vy *= Sparks.DRAG;
            vz *= Sparks.DRAG;
            if (s.split() > 0 && t + 1 == Sparks.SPLIT_AGE) {
                for (int i = 0; i < s.split(); i++) fly(Sparks.piece(s, random), x, y, z, ticks - t - 1, random, at);
                return;
            }
        }
        if (ticks > 0) at.add(new double[] {x, y, z});
    }

    /** The table's window plays every one of them without running full. */
    private static void table() {
        for (int shape = FIRST; shape < Shapes.COUNT; shape++) {
            var preview = new TablePreview();
            preview.show(Showcase.star(shape));
            int most = 0;
            for (int t = 0; t < 200; t++) {
                preview.tick();
                most = Math.max(most, preview.count());
            }
            assert most >= 200 && most < 1500 : Shapes.key(shape) + " " + most;
        }
    }
}
