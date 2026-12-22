import dev.skybloom.*;
import java.util.*;

/** The Launch Rack: firing orders, being interrupted anywhere, settings, hoppers and where rockets go. */
public final class RackTest {
    public static void main(String[] args) {
        orders();
        signals();
        timing();
        interrupted();
        broken();
        settings();
        hoppers();
        aim();
        boost();
        System.out.println("RackTest passed");
    }

    private static Rack.Settings with(Rack.Mode mode, Rack.Fuse fuse) {
        return new Rack.Settings(mode, fuse, Rack.Angle.STRAIGHT);
    }

    /** The sets of tubes fired by a rack that nobody touches. */
    private static List<Integer> fired(Rack.Mode mode, int loaded, int signal, long seed) {
        List<Integer> fired = new ArrayList<>();
        RackRun run = RackRun.start(with(mode, Rack.Fuse.FAST), loaded, signal, seed);
        for (int tick = 0; run != null && !run.done(); tick++) {
            assert tick < 1000 : mode;
            int due = run.tick();
            if (due != 0) fired.add(due);
        }
        return fired;
    }

    private static List<Integer> tubes(int... tubes) {
        return Arrays.stream(tubes).mapToObj(tube -> 1 << tube).toList();
    }

    private static void orders() {
        assert fired(Rack.Mode.SEQUENTIAL, Rack.ALL, 1, 0).equals(tubes(0, 1, 2, 3, 4, 5, 6, 7, 8));
        assert fired(Rack.Mode.SEQUENTIAL, 0b100000101, 15, 0).equals(tubes(0, 2, 8)) : "empty tubes take no time";
        assert fired(Rack.Mode.SIMULTANEOUS, Rack.ALL, 1, 0).equals(List.of(Rack.ALL));
        assert fired(Rack.Mode.WAVE, Rack.ALL, 1, 0).equals(List.of(0b001001001, 0b010010010, 0b100100100));
        assert fired(Rack.Mode.WAVE, 0b100000001, 1, 0).equals(tubes(0, 8));
        assert fired(Rack.Mode.MIRROR, Rack.ALL, 1, 0).equals(List.of(1 << 4, 1 << 3 | 1 << 5, 1 << 2 | 1 << 6, 1 << 1 | 1 << 7, 1 | 1 << 8));
        assert fired(Rack.Mode.MIRROR, 1 << 7, 1, 0).equals(tubes(7)) : "one of a pair fires alone";
        Set<List<Integer>> random = new HashSet<>();
        for (long seed = 0; seed < 100; seed++) random.add(fired(Rack.Mode.RANDOM, Rack.ALL, 1, seed));
        assert random.size() > 90 : random.size();
        // Whatever is loaded, every loaded tube fires exactly once and no other does.
        for (Rack.Mode mode : Rack.Mode.values()) {
            if (mode == Rack.Mode.SIGNAL) continue;
            for (int loaded = 0; loaded <= Rack.ALL; loaded++) {
                int seen = 0;
                for (int due : fired(mode, loaded, 1 + loaded % 15, loaded)) {
                    assert (seen & due) == 0 && due != 0 : mode + " " + loaded;
                    seen |= due;
                }
                assert seen == loaded : mode + " " + loaded + " fired " + seen;
                assert RackRun.start(with(mode, Rack.Fuse.SLOW), loaded, 1, 0).shots() == Integer.bitCount(loaded);
            }
        }
    }

    private static void signals() {
        for (int signal = 1; signal <= 9; signal++) {
            assert fired(Rack.Mode.SIGNAL, Rack.ALL, signal, 0).equals(tubes(signal - 1)) : signal;
            assert RackRun.start(with(Rack.Mode.SIGNAL, Rack.Fuse.FAST), Rack.ALL & ~(1 << signal - 1), signal, 0) == null : "empty tube";
        }
        for (int signal : new int[] {10, 11, 12, 13, 14, 15, 16, 32, 33, -1, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            assert RackRun.start(with(Rack.Mode.SIGNAL, Rack.Fuse.FAST), Rack.ALL, signal, 0) == null : signal;
        }
        assert fired(Rack.Mode.SIGNAL, 0b110100000, Rack.NO_SIGNAL, 0).equals(tubes(5)) : "by hand the first loaded one";
        assert RackRun.start(with(Rack.Mode.SIGNAL, Rack.Fuse.FAST), 0, Rack.NO_SIGNAL, 0) == null;
    }

    private static void timing() {
        for (Rack.Fuse fuse : Rack.Fuse.values()) for (int loaded : new int[] {0, 1, 0b101, Rack.ALL}) {
            RackRun run = RackRun.start(with(Rack.Mode.SEQUENTIAL, fuse), loaded, 1, 0);
            int shots = Math.max(1, Integer.bitCount(loaded)), last = 0;
            for (int tick = 1; !run.done(); tick++) {
                int due = run.tick();
                assert (due != 0) == (tick % fuse.gap == 0 && loaded != 0) : fuse + " " + tick;
                last = tick;
            }
            assert last == shots * fuse.gap : "done with the last shot, an empty rack after one gap: " + last;
            for (int i = 0; i < 100; i++) assert run.tick() == 0 && run.done() : "fires again";
        }
        // The pulse must be over before the same rack can finish again, or the next one misses it.
        for (Rack.Fuse fuse : Rack.Fuse.values()) assert fuse.gap > Rack.PULSE_TICKS;
    }

    /** Saves and loads between all ticks while a hopper and a player change what is inside. */
    private static void interrupted() {
        Random random = new Random(7);
        for (int round = 0; round < 3000; round++) {
            int[] rack = new int[Rack.TUBES];
            int loaded = 0, before = 0, launched = 0, taken = 0;
            for (int i = 0; i < rack.length; i++) {
                rack[i] = random.nextInt(4);
                if (rack[i] > 0) loaded |= 1 << i;
                before += rack[i];
            }
            Rack.Settings settings = Rack.Settings.unpack(random.nextInt(128));
            RackRun run = RackRun.start(settings, loaded, random.nextInt(16), round);
            if (run == null) continue;
            int planned = run.shots();
            boolean touched = false;
            while (!run.done()) {
                if (random.nextInt(3) == 0) {
                    int shots = run.shots();
                    run = RackRun.load(run.save());
                    assert run != null && run.shots() == shots && !run.done();
                }
                if (round % 2 == 0 && random.nextInt(20) == 0) {
                    int i = random.nextInt(rack.length);
                    taken += rack[i];
                    rack[i] = 0;
                    touched = true;
                }
                int due = run.tick();
                for (int i = 0; i < rack.length; i++) {
                    if ((due >> i & 1) == 0 || rack[i] == 0) continue;
                    rack[i]--;
                    launched++;
                }
            }
            assert launched + taken + Arrays.stream(rack).sum() == before : "lost or doubled";
            assert touched ? launched <= planned : launched == planned;
        }
    }

    private static void broken() {
        int[] fine = RackRun.start(with(Rack.Mode.SEQUENTIAL, Rack.Fuse.SLOW), Rack.ALL, 1, 0).save();
        assert fine.length == 11 && Arrays.equals(RackRun.load(fine).save(), fine);
        List<int[]> bad = new ArrayList<>(List.of(new int[0], new int[1], new int[] {1}, new int[12], new int[] {0, 10, 1},
            new int[] {21, 10, 1}, new int[] {5, 0, 1}, new int[] {5, Integer.MAX_VALUE, 1}, new int[] {5, 5, 0}, new int[] {5, 5, 512}, new int[] {5, 5, -1}));
        for (int[] data : bad) assert RackRun.load(data) == null : Arrays.toString(data);
        RackRun empty = RackRun.load(new int[] {3, 4});
        assert empty != null && !empty.done() && empty.tick() + empty.tick() + empty.tick() == 0 && empty.done();
    }

    private static void settings() {
        Set<Integer> packed = new HashSet<>();
        Set<Integer> buttons = new HashSet<>();
        for (Rack.Mode mode : Rack.Mode.values()) for (Rack.Fuse fuse : Rack.Fuse.values()) for (Rack.Angle angle : Rack.Angle.values()) {
            Rack.Settings s = new Rack.Settings(mode, fuse, angle);
            for (boolean waterproof : new boolean[] {false, true}) {
                var state = new RackView.State(s, waterproof);
                assert state.pack() >= 0 && state.pack() <= Short.MAX_VALUE && packed.add(state.pack());
                assert RackView.State.unpack(state.pack()).equals(state);
            }
            assert Rack.Settings.named(Rack.name(mode), Rack.name(fuse), Rack.name(angle)).equals(s);
            Rack.Settings pressed = Rack.Settings.DEFAULT.press(Rack.BUTTON_MODE + mode.ordinal())
                .press(Rack.BUTTON_FUSE + fuse.ordinal()).press(Rack.BUTTON_ANGLE + angle.ordinal());
            assert pressed.equals(s);
        }
        for (int button = -300; button < 300; button++) if (Rack.Settings.DEFAULT.press(button) != null) buttons.add(button);
        assert buttons.size() == 12 : buttons;
        assert Rack.Settings.DEFAULT.press(Integer.MIN_VALUE) == null && Rack.Settings.DEFAULT.press(Integer.MAX_VALUE) == null;
        for (int data = -70000; data < 70000; data += 7) assert RackView.State.unpack(data) != null;
        assert Rack.Settings.named("", "SLOW", "nonsense").equals(Rack.Settings.DEFAULT);
        // Every button can be clicked, no two overlap, and nothing else is one.
        Set<Integer> found = new HashSet<>();
        for (int x = -20; x < 300; x++) for (int y = -20; y < 300; y++) {
            int button = RackView.buttonAt(x, y);
            if (button >= 0) found.add(button);
            for (int slot = 0; slot < RackView.PLAYER + RackView.PLAYER_SLOTS; slot++) {
                boolean inSlot = x >= RackView.slotX(slot) && x < RackView.slotX(slot) + 16 && y >= RackView.slotY(slot) && y < RackView.slotY(slot) + 16;
                assert !inSlot || button < 0 && x > 3 && y > 3 && x < RackView.WIDTH - 4 && y < RackView.HEIGHT - 4 : slot + " at " + x + ", " + y;
            }
        }
        assert found.equals(buttons);
        // Saved in worlds and sent by menus.
        assert Arrays.toString(Rack.Mode.values()).equals("[SEQUENTIAL, SIMULTANEOUS, RANDOM, WAVE, MIRROR, SIGNAL]");
    }

    private static void hoppers() {
        int[] same = new int[Rack.TUBES];
        same[4] = Rack.OTHER;
        for (int i = 0; i < 8 * 3; i++) {
            int tube = 0;
            while (!Rack.spreads(same, tube)) tube++;
            same[tube]++;
        }
        for (int tube = 0; tube < same.length; tube++) assert same[tube] == (tube == 4 ? Rack.OTHER : 3) : Arrays.toString(same);
        Arrays.fill(same, Rack.OTHER);
        for (int tube = 0; tube < same.length; tube++) assert !Rack.spreads(same, tube);
    }

    private static void aim() {
        int[][] directions = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        for (int d = 0; d < 4; d++) {
            int fx = directions[d][0], fz = directions[d][1];
            int[] right = directions[(d + 1) % 4];
            Set<String> places = new HashSet<>();
            for (int tube = 0; tube < Rack.TUBES; tube++) {
                double[] at = Rack.tube(tube, fx, fz);
                assert Math.abs(at[0]) < 0.4 && Math.abs(at[1]) < 0.4 && places.add(at[0] + " " + at[1]);
                assert Math.abs(at[0] * right[0] + at[1] * right[1] - (tube % 3 - 1) * 0.3125) < 1e-9 : "left to right";
                assert Math.abs(at[0] * fx + at[1] * fz - (1 - tube / 3) * 0.3125) < 1e-9 : "the first row is in front";
            }
            for (Rack.Angle angle : Rack.Angle.values()) {
                double[] way = Rack.direction(angle, fx, fz);
                assert Math.abs(Math.hypot(Math.hypot(way[0], way[1]), way[2]) - 1) < 1e-9 && way[1] > 0.7;
                assert Math.abs(Math.toDegrees(Math.atan2(way[0] * fx + way[2] * fz, way[1])) - angle.degrees) < 1e-6;
                assert Math.abs(way[0] * right[0] + way[2] * right[1]) < 1e-9;
            }
        }
        // A leaning rocket flies about as far as vanilla's own accelerating one.
        for (int flight = 1; flight <= 3; flight++) {
            double speed = 0.05, height = 0;
            int ticks = 10 * (1 + flight) + 5;
            for (int i = 0; i < ticks; i++) height += speed += 0.04;
            assert Math.abs(Rack.speed(flight) * ticks / height - 1) < 0.1 : flight + ": " + Rack.speed(flight) * ticks + " and " + height;
        }
        assert Rack.speed(-5) == Rack.speed(0) && Rack.speed(255) == Rack.speed(3) && Rack.speed(3) < 1.1;
    }

    private static void boost() {
        double[] behind = Boost.burst(10, 100, -10, 1.5, 0, 0);
        assert behind[0] < 0 && behind[1] == 100 && behind[2] == -10 : Arrays.toString(behind);
        for (double[] v : new double[][] {{0, 0, 0}, {0.1, -0.1, 0}, {Double.NaN, 0, 0}, {Double.POSITIVE_INFINITY, 0, 0}, {Double.MAX_VALUE, 0, 0}}) {
            double[] above = Boost.burst(1, 64, 2, v[0], v[1], v[2]);
            assert above[0] == 1 && above[1] > 70 && above[2] == 2 : Arrays.toString(v);
        }
        // No shape reaches the glider, wherever they are heading.
        double[] at = Boost.burst(0, 0, 0, 0.5, 0.6, -0.7);
        double away = Math.sqrt(at[0] * at[0] + at[1] * at[1] + at[2] * at[2]), most = 0;
        java.util.Random random = new java.util.Random(1);
        for (int shape = 0; shape < Shapes.COUNT; shape++) for (int seed = 0; seed < 5; seed++)
            for (Sparks.Spark s : Sparks.of(shape, Showcase.star(shape), new double[] {1, 0, 0, 0, 1, 0, 0, 0, 1}, seed))
                most = Math.max(most, reach(s, 0, 0, 0, random));
        assert most > 10;
        assert away > most : "a burst reaches " + most;
    }

    /** How far from the middle a spark or the pieces it breaks into get. */
    private static double reach(Sparks.Spark s, double x, double y, double z, java.util.Random random) {
        double vx = s.vx(), vy = s.vy(), vz = s.vz(), most = 0;
        for (int i = 0, swim = s.swim(), end = s.split() > 0 ? Sparks.SPLIT_AGE : s.lifetime(); i < end; i++) {
            if (swim != 0) {
                double[] v = Sparks.Spark.steer(swim++, vx, vy, vz);
                vx = v[0];
                vy = v[1];
                vz = v[2];
            }
            vy -= 0.04 * s.gravity();
            most = Math.max(most, Math.sqrt((x += vx) * x + (y += vy) * y + (z += vz) * z));
            vx *= Sparks.DRAG;
            vy *= Sparks.DRAG;
            vz *= Sparks.DRAG;
        }
        for (int i = 0; i < s.split(); i++) most = Math.max(most, reach(Sparks.piece(s, random), x, y, z, random));
        return most;
    }
}
