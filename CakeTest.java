import dev.skybloom.*;
import java.util.*;

/** Firework cakes and shells: the shows, their recipes, where they are found and what they cost to draw. */
public final class CakeTest {
    public static void main(String[] args) {
        plans();
        interrupted();
        shells();
        crafting();
        loot();
        settings();
        themes();
        sky();
        System.out.println("CakeTest passed");
    }

    private static Star star(int shape, int color, Modifier... modifiers) {
        return new Star(shape, List.of(color), List.of(), Distribution.MIXED, Set.of(modifiers));
    }

    private static final List<Star> FOUR = List.of(star(Shapes.PEONY, 1), star(Shapes.RING, 2), star(Shapes.PALM, 3), star(Shapes.WILLOW, 4));

    private static void plans() {
        int[] seconds = {10, 18, 28, 45};
        for (Cake.Size size : Cake.Size.values()) for (Cake.Aim aim : Cake.Aim.values()) for (Cake.Finale finale : Cake.Finale.values())
            for (int stars = 1; stars <= 4; stars++) for (long seed = 0; seed < 10; seed++) {
                Cake cake = new Cake(FOUR.subList(0, stars), aim, finale, Cake.Rarity.COMMON, "");
                CakePlan plan = CakePlan.of(size, cake, seed);
                List<CakePlan.Shot> shots = plan.shots();
                String what = size + " " + aim + " " + finale + " " + stars;
                assert shots.size() == size.shots : what + " fires " + shots.size();
                assert shots.equals(CakePlan.of(size, cake, seed).shots()) : "not repeatable";
                assert shots.getFirst().tick() == CakePlan.FUSE_TICKS : what;
                int length = shots.getLast().tick() - CakePlan.FUSE_TICKS;
                assert Math.abs(length - 20 * seconds[size.ordinal()]) <= 1 : what + " lasts " + length;
                Set<Star> seen = new HashSet<>();
                Map<Integer, Integer> atOnce = new HashMap<>();
                int gap = 0;
                for (int i = 0; i < shots.size(); i++) {
                    CakePlan.Shot shot = shots.get(i);
                    seen.add(shot.star());
                    atOnce.merge(shot.tick(), 1, Integer::sum);
                    assert Math.abs(shot.tilt()) <= 35 && shot.height() >= 20 && shot.rise() >= 1 : what;
                    if (i > 0) gap = Math.max(gap, shot.tick() - shots.get(i - 1).tick());
                    assert shot.fire(0.5, 64, 0.5, 90, 1000).y() > 80 : what;
                }
                assert seen.size() == Math.min(stars, 4) : what + " shows " + seen.size() + " effects";
                assert Collections.max(atOnce.values()) <= 7 : what;
                if (finale == Cake.Finale.GRAND) {
                    int last = atOnce.get(shots.getLast().tick());
                    assert last >= 2 && last == Collections.max(atOnce.values()) : what + " ends with " + last;
                }
                assert !plan.done(shots.getLast().tick() - 1) && plan.done(shots.getLast().tick()) : what;
            }
        // The tempo rises: the first half of a show without a finale takes longer than the second.
        List<CakePlan.Shot> calm = CakePlan.of(Cake.Size.GRAND, new Cake(FOUR, Cake.Aim.UP, Cake.Finale.NONE, Cake.Rarity.COMMON, ""), 1).shots();
        assert calm.get(24).tick() - calm.get(0).tick() > calm.get(48).tick() - calm.get(24).tick();
        // A fan points both ways, evenly.
        List<CakePlan.Shot> fan = CakePlan.of(Cake.Size.LARGE, new Cake(FOUR, Cake.Aim.FAN, Cake.Finale.NONE, Cake.Rarity.COMMON, ""), 1).shots();
        assert fan.get(0).tilt() < -25 && Math.abs(fan.get(2).tilt()) < 5 && fan.get(4).tilt() > 25;
    }

    /** Ticking through a show fires every tube once, wherever it is saved and loaded. */
    private static void interrupted() {
        Cake cake = new Cake(FOUR, Cake.Aim.V, Cake.Finale.GRAND, Cake.Rarity.EPIC, "love");
        for (int saved = 0; saved < 960; saved += 7) {
            CakePlan plan = CakePlan.of(Cake.Size.GRAND, cake, 42);
            List<CakePlan.Shot> fired = new ArrayList<>();
            int age = 0;
            while (!plan.done(age)) {
                if (age == saved) plan = CakePlan.of(Cake.Size.GRAND, cake, 42);
                fired.addAll(plan.at(++age));
            }
            assert fired.equals(plan.shots()) : "saved at " + saved;
        }
    }

    private static void shells() {
        Random random = new Random(7);
        for (int i = 0; i < 2000; i++) {
            ShellEvent shell = ShellEvent.fire(Caliber.values()[i % 3], FOUR.get(i % 4), random.nextInt(1000) - 500, 64, random.nextInt(1000), random.nextInt(360), random.nextInt(60) - 30, 20 + random.nextInt(60), i, 1 + i % 100);
            assert ShellEvent.decode(shell.encode()).equals(shell);
            byte[] bad = shell.encode();
            bad[random.nextInt(bad.length)] ^= (byte) (1 << random.nextInt(8));
            for (byte[] data : List.of(bad, Arrays.copyOf(bad, random.nextInt(bad.length)), Arrays.copyOf(bad, bad.length + 1))) {
                try {
                    ShellEvent read = ShellEvent.decode(data);
                    assert Arrays.equals(read.encode(), data) : "not canonical";
                } catch (IllegalArgumentException expected) {
                    // The only thing it may throw.
                }
            }
        }
        // Facing south, a tilt to the right leans west.
        ShellEvent south = ShellEvent.fire(Caliber.CAKE, FOUR.get(0), 0, 0, 0, 0, 30, 20, 0, 20);
        assert Math.abs(south.x() + 10) < 1e-9 && Math.abs(south.z()) < 1e-9 && south.y() > 17;
        ShellEvent up = ShellEvent.fire(Caliber.CAKE, FOUR.get(0), 0, 0, 0, 0, 0, 20, 100, 20);
        ShellEvent roof = up.stoppedAt(0, 5, 0);
        assert roof.y() == 5 && roof.rise() < 5 && roof.launchTick() == 100 : roof;
        assert up.stoppedAt(0, 0, 0).rise() == 1 && up.stoppedAt(0, 20, 0).equals(up);
        for (double bad : new double[] {Double.NaN, Double.POSITIVE_INFINITY, 1e9}) {
            try {
                ShellEvent.fire(Caliber.CAKE, FOUR.get(0), bad, 0, 0, 0, 0, 20, 0, 20);
                assert false : bad;
            } catch (IllegalArgumentException expected) {
                // Outside the world.
            }
        }
    }

    private static List<Crafting.Slot> grid(Object... items) {
        List<Crafting.Slot> grid = new ArrayList<>();
        for (Object item : items) grid.add(item instanceof Star s ? Crafting.Slot.star(s) : item == null ? null : Crafting.Slot.of((String) item));
        return grid;
    }

    private static void crafting() {
        String string = CakeCrafting.FUSE, powder = CakeCrafting.POWDER;
        Star a = FOUR.get(0), b = FOUR.get(1), c = FOUR.get(2), d = FOUR.get(3);
        var small = CakeCrafting.cake(grid(null, "minecraft:paper", a, string)).orElseThrow();
        assert small.size() == Cake.Size.SMALL && small.cake().equals(new Cake(List.of(a), Cake.Aim.UP, Cake.Finale.NONE, Cake.Rarity.COMMON, ""));
        var full = CakeCrafting.cake(grid(string, "minecraft:diamond", a, b, c, d, "minecraft:feather", powder, powder)).orElseThrow();
        assert full.size() == Cake.Size.GRAND && full.cake().equals(new Cake(List.of(a, b, c, d), Cake.Aim.FAN, Cake.Finale.GRAND, Cake.Rarity.EPIC, ""));
        // Four of the same star is not a rare cake, and no recipe makes a legendary one.
        assert CakeCrafting.cake(grid(string, "minecraft:paper", a, a, a, a)).orElseThrow().cake().rarity() == Cake.Rarity.COMMON;
        for (List<Crafting.Slot> bad : List.of(grid(), grid(string, "minecraft:paper"), grid("minecraft:paper", a), grid(string, a),
                grid(string, string, "minecraft:paper", a), grid(string, "minecraft:paper", "minecraft:diamond", a),
                grid(string, "minecraft:paper", a, a, a, a, a), grid(string, "minecraft:paper", a, powder, powder, powder),
                grid(string, "minecraft:paper", a, "minecraft:feather", "minecraft:flint"), grid(string, "minecraft:paper", a, "minecraft:dirt"),
                grid(string, "minecraft:paper", Crafting.STAR_ITEM)))
            assert CakeCrafting.cake(bad).isEmpty() && CakeCrafting.shell(bad).isEmpty() : bad;
        List<Crafting.Slot> shell = grid("minecraft:paper", string, CakeCrafting.CHARGE, a, b);
        assert CakeCrafting.shell(shell).orElseThrow().equals(new CakeCrafting.Shell(Caliber.EIGHT_INCH, Rocket.single(3, List.of(a, b))));
        String gun = Crafting.GUNPOWDER, tnt = CakeCrafting.CHARGE;
        var sixteen = CakeCrafting.shell(grid("minecraft:paper", string, tnt, tnt, tnt, a, b, c)).orElseThrow();
        var largest = CakeCrafting.shell(grid("minecraft:paper", string, tnt, tnt, tnt, CakeCrafting.CORE, a, b, c)).orElseThrow();
        assert sixteen.caliber() == Caliber.SIXTEEN_INCH && sixteen.count() == 1 && largest.caliber() == Caliber.THIRTY_TWO_INCH && largest.count() == 1;
        assert CakeCrafting.shell(shell).orElseThrow().count() == 2;
        assert CakeCrafting.shell(grid("minecraft:paper", string, gun, a)).orElseThrow().caliber() == Caliber.THREE_INCH;
        assert CakeCrafting.shell(grid("minecraft:paper", string, gun, gun, gun, a, b, c)).orElseThrow().caliber() == Caliber.FIVE_INCH;
        for (List<Crafting.Slot> bad : List.of(grid("minecraft:paper", string, a), grid("minecraft:paper", string, gun, gun, a),
                grid("minecraft:paper", string, gun, gun, gun, gun, a), grid("minecraft:paper", string, gun, CakeCrafting.CHARGE, a),
                grid("minecraft:paper", string, tnt, tnt, a), grid("minecraft:paper", string, tnt, CakeCrafting.CORE, a),
                grid("minecraft:paper", string, tnt, tnt, tnt, CakeCrafting.CORE, CakeCrafting.CORE, a), grid("minecraft:paper", string, CakeCrafting.CORE, a),
                grid("minecraft:paper", string, tnt, tnt, tnt, gun, a), grid("minecraft:paper", string, gun), grid(string, gun, a)))
            assert CakeCrafting.shell(bad).isEmpty() : bad;
        assert Caliber.SHELLS.equals(List.of(Caliber.THREE_INCH, Caliber.FIVE_INCH, Caliber.EIGHT_INCH, Caliber.SIXTEEN_INCH, Caliber.THIRTY_TWO_INCH));
        assert CakeCrafting.shell(grid("minecraft:paper", string, CakeCrafting.CHARGE, a, a, a, a)).isEmpty();
        // No grid may match two of our recipes: which one wins would be chance.
        List<Object> pool = new ArrayList<>(List.of(string, powder, CakeCrafting.CHARGE, Crafting.GUNPOWDER, "minecraft:red_dye", "skybloom:ring_pattern", a, b));
        pool.addAll(CakeCrafting.BOXES.keySet());
        pool.addAll(CakeCrafting.AIMS.keySet());
        Random random = new Random(3);
        int made = 0;
        for (int i = 0; i < 300_000; i++) {
            Object[] items = new Object[1 + random.nextInt(6)];
            for (int k = 0; k < items.length; k++) items[k] = pool.get(random.nextInt(pool.size()));
            List<Crafting.Slot> g = grid(items);
            int matches = (Crafting.star(g).isPresent() ? 1 : 0) + (Crafting.fade(g).isPresent() ? 1 : 0) + (Crafting.rocket(g).isPresent() ? 1 : 0)
                + (CakeCrafting.cake(g).isPresent() ? 1 : 0) + (CakeCrafting.shell(g).isPresent() ? 1 : 0);
            assert matches <= 1 : g;
            made += matches;
        }
        assert made > 1000 : made;
    }

    private static void loot() {
        Map<String, CakeLoot.Source> places = new LinkedHashMap<>();
        places.put("village/village_mason", CakeLoot.Source.VILLAGE);
        places.put("shipwreck_supply", CakeLoot.Source.SHIPWRECK);
        places.put("abandoned_mineshaft", CakeLoot.Source.MINESHAFT);
        places.put("simple_dungeon", CakeLoot.Source.DUNGEON);
        places.put("desert_pyramid", CakeLoot.Source.DESERT_TEMPLE);
        places.put("jungle_temple", CakeLoot.Source.JUNGLE_TEMPLE);
        places.put("stronghold_library", CakeLoot.Source.STRONGHOLD);
        places.put("bastion_treasure", CakeLoot.Source.BASTION);
        places.put("end_city_treasure", CakeLoot.Source.END_CITY);
        places.put("ancient_city_ice_box", CakeLoot.Source.ANCIENT_CITY);
        assert CakeLoot.source(Workshop.CHEST).orElseThrow() == CakeLoot.Source.WORKSHOP;
        assert places.size() + 1 == CakeLoot.Source.values().length;
        places.forEach((path, source) -> {
            assert CakeLoot.source("minecraft:chests/" + path).orElseThrow() == source : path;
        });
        for (String none : List.of("minecraft:chests/jungle_temple_dispenser", "minecraft:chests/igloo_chest", "minecraft:blocks/chest", "other:chests/simple_dungeon", "minecraft:entities/zombie"))
            assert CakeLoot.source(none).isEmpty() : none;

        int n = 200_000;
        for (CakeLoot.Source source : CakeLoot.Source.values()) {
            double found = share(source, "", n);
            for (String[] change : new String[][] {{"loot.rate=0.5", "0.5"}, {"loot.rate=2", "2"}, {"loot.rate=0", "0"},
                    {"loot.enabled=false", "0"}, {"loot.in." + source.name().toLowerCase(Locale.ROOT) + "=false", "0"}}) {
                double now = share(source, change[0], n);
                assert Math.abs(now - Math.min(1, found * Double.parseDouble(change[1]))) < 0.01 : source + " " + change[0] + ": " + found + " -> " + now;
            }
        }
        // Turning one rarity or size off leaves the others as they were.
        Random random = new Random(5);
        double epic = 0, epicAlone = 0, grand = 0;
        for (int i = 0; i < n; i++) {
            var all = CakeLoot.roll(CakeLoot.Source.END_CITY, CakeLoot.Settings.DEFAULT, random::nextDouble);
            var some = CakeLoot.roll(CakeLoot.Source.END_CITY, set("loot.rarity.legendary=0\nloot.size.grand=0"), random::nextDouble);
            if (all.isPresent() && all.get().rarity() == Cake.Rarity.EPIC && all.get().size() != Cake.Size.GRAND) epic++;
            if (some.isPresent()) {
                assert some.get().rarity() != Cake.Rarity.LEGENDARY && some.get().size() != Cake.Size.GRAND;
                if (some.get().rarity() == Cake.Rarity.EPIC) epicAlone++;
            }
            if (all.isPresent() && all.get().size() == Cake.Size.GRAND) grand++;
            assert CakeLoot.roll(CakeLoot.Source.VILLAGE, CakeLoot.Settings.DEFAULT, random::nextDouble)
                .filter(f -> f.rarity().compareTo(Cake.Rarity.UNCOMMON) > 0).isEmpty();
        }
        assert Math.abs(epic - epicAlone) / n < 0.004 && grand > 0 : epic + " " + epicAlone;
        // Always one cake at most, and always one when the rate says so.
        assert share(CakeLoot.Source.DUNGEON, "loot.rate=100", 1000) == 1;
    }

    private static CakeLoot.Settings set(String text) {
        Properties file = new Properties();
        try {
            file.load(new java.io.StringReader(text));
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
        return CakeLoot.Settings.parse(file);
    }

    private static double share(CakeLoot.Source source, String settings, int n) {
        CakeLoot.Settings read = set(settings);
        Random random = new Random(11);
        int found = 0;
        for (int i = 0; i < n; i++) if (CakeLoot.roll(source, read, random::nextDouble).isPresent()) found++;
        return (double) found / n;
    }

    private static void settings() {
        assert set(CakeLoot.defaultFile()).equals(CakeLoot.Settings.DEFAULT);
        assert set("").equals(CakeLoot.Settings.DEFAULT);
        assert set("loot.rate=lots\nloot.rarity.epic=-3\nloot.size.small=NaN\nloot.enabled=maybe").equals(CakeLoot.Settings.DEFAULT);
        assert !set(" loot.enabled = FALSE ").enabled();
        // Every setting there is stands in the file, so nobody has to guess names.
        for (String line : CakeLoot.defaultFile().lines().filter(l -> !l.isBlank() && !l.startsWith("#")).toList()) {
            String other = line.endsWith("=true") ? line.replace("=true", "=false") : line.replace("=1", "=3");
            assert !set(other).equals(CakeLoot.Settings.DEFAULT) : line + " does nothing";
        }
    }

    private static void themes() {
        Set<String> names = new HashSet<>();
        Map<Cake.Rarity, Integer> count = new EnumMap<>(Cake.Rarity.class);
        for (CakeThemes.Theme theme : CakeThemes.ALL) {
            Cake cake = theme.cake();
            assert !cake.theme().isEmpty() && names.add(cake.theme()) && theme.weight() > 0 : cake;
            assert new HashSet<>(cake.stars()).size() == cake.stars().size() : cake;
            count.merge(cake.rarity(), 1, Integer::sum);
            int stars = cake.stars().size();
            assert switch (cake.rarity()) {
                case COMMON -> stars <= 2 && cake.finale() == Cake.Finale.NONE;
                case UNCOMMON -> stars >= 2 && stars <= 3 && cake.finale() == Cake.Finale.BURST;
                case RARE -> stars == 3 && cake.finale() == Cake.Finale.BURST;
                case EPIC, LEGENDARY -> stars == 4 && cake.finale() == Cake.Finale.GRAND;
            } : cake;
        }
        assert count.size() == 5 && Collections.min(count.values()) >= 3 : count;
        for (String bad : List.of("Love", "a b", "x".repeat(33), "a.b")) assert !Cake.isTheme(bad);
    }

    /** Counts particles the way the loaders' sparks behave, trails and pieces included. */
    private static class Counter implements Sky.Stage {
        final List<int[]> alive = new ArrayList<>(); // {age, life, trail, split}
        int sparks, flashes, sounds, thisTick, worstTick;
        int delayed, spinning, chimes;
        double farthest;

        public void spark(double x, double y, double z, Sparks.Spark s, float size) {
            assert Double.isFinite(x + y + z + s.vx() + s.vy() + s.vz()) && size > 0 && size < 8 && s.lifetime() > 0;
            if (s.delay() > 0) {
                assert s.delay() > 0 && s.delay() <= 40;
                delayed++;
            }
            if (s.spinning()) spinning++;
            alive.add(new int[] {-s.delay(), s.lifetime(), s.trail() ? 1 : 0, s.split()});
            farthest = Math.max(farthest, Math.sqrt(s.vx() * s.vx() + s.vy() * s.vy() + s.vz() * s.vz()));
            sparks++;
            thisTick++;
        }
        public void flash(double x, double y, double z, int color) { flashes++; }
        public void sound(BurstSound sound, double x, double y, double z) {
            assert sound.pitch() >= 0.5 && sound.pitch() <= 2 && sound.volume() > 0;
            if (sound.sound().equals("minecraft:block.amethyst_block.chime")) chimes++;
            sounds++;
        }
        void tick() {
            worstTick = Math.max(worstTick, thisTick);
            thisTick = 0;
            List<int[]> born = new ArrayList<>();
            alive.removeIf(p -> {
                if (++p[0] >= p[1]) return true;
                if (p[3] > 0 && p[0] == Sparks.SPLIT_AGE) {
                    for (int i = 0; i < p[3]; i++) born.add(new int[] {0, 30, 0, 0});
                    return true;
                }
                if (p[2] == 1 && p[0] < p[1] / 2 && (p[0] + p[1]) % 2 == 0) born.add(new int[] {0, 27, 0, 0});
                return false;
            });
            alive.addAll(born);
        }
    }

    private static void sky() {
        Sky.Eye near = new Sky.Eye(0, 65, 0, 0);
        // A rocket nearby is drawn exactly as before.
        for (int shape = 0; shape < Shapes.COUNT; shape++) {
            Counter one = new Counter();
            Star star = Showcase.star(shape);
            new Sky(1).burst(shape, star, Caliber.ROCKET, 0, 100, 30, 10, near, one);
            assert one.sparks == Sparks.of(shape, star, Facing.basis(0, 100, 30, 0, 65, 0, 0), 1).size() && one.flashes == 1 : Shapes.key(shape) + " " + one.sparks;
        }

        for (var caliber : List.of(Caliber.CAKE, Caliber.THREE_INCH, Caliber.FIVE_INCH, Caliber.EIGHT_INCH, Caliber.SIXTEEN_INCH, Caliber.THIRTY_TWO_INCH)) {
            for (int shape = 0; shape < Shapes.COUNT; shape++) {
                var demo = new Sky(17);
                var seen = new Counter();
                Star design = star(shape, 1, Modifier.AMETHYST_CHIME);
                var shot = ShellEvent.fire(caliber, design, 0, 64, 20, 0, 0, 48, 10, 44);
                assert demo.add(shot, 10, near);
                for (long tick = shot.burstTick(); tick <= shot.burstTick() + 12; tick++) {
                    demo.tick(tick, near, seen);
                }
                assert seen.sparks > 0 && seen.chimes == 1 : Shapes.key(shape);
                assert (seen.delayed > 0) == (shape == Shapes.ECHO || shape == Shapes.VOLCANO || shape == Shapes.BEES);
                assert (seen.spinning > 0) == (shape == Shapes.VORTEX);
            }
        }

        // The worst there is: eight of the biggest shows ending together, twelve mortars and rockets on top.
        Star heavy = star(Shapes.PEONY, 4, Modifier.TRAIL, Modifier.TWINKLE);
        Cake cake = new Cake(List.of(heavy, star(Shapes.WILLOW, 1, Modifier.TRAIL)), Cake.Aim.FAN, Cake.Finale.GRAND, Cake.Rarity.UNCOMMON, "");
        Sky sky = new Sky(2);
        Counter counter = new Counter();
        CakePlan plan = CakePlan.of(Cake.Size.GRAND, cake, 9);
        int most = 0, bursts = 0;
        long slowest = 0;
        for (int age = 600; age < 1200; age++) {
            long now = 5000 + age;
            for (CakePlan.Shot shot : plan.at(age)) for (int box = 0; box < 8; box++) if (sky.add(shot.fire(box * 4, 64, 40, 0, now), now, near)) bursts++;
            if (age == 930) for (int m = 0; m < 12; m++)
                if (sky.add(ShellEvent.fire(Caliber.EIGHT_INCH, heavy, m * 5, 64, 60, 0, 0, 60, now, 48), now, near)) bursts++;
            if (age == 970) {
                sky.burst(Shapes.PEONY, heavy, Caliber.ROCKET, 0, 90, 20, now, near, counter);
                bursts++;
            }
            long start = System.nanoTime();
            sky.tick(now, near, counter);
            if (age > 700) slowest = Math.max(slowest, System.nanoTime() - start);
            counter.tick();
            most = Math.max(most, counter.alive.size());
        }
        assert bursts > 200 && counter.flashes == bursts : bursts + " " + counter.flashes;
        assert most > 4000 && most <= 14_000 : "particles alive at once: " + most;
        assert sky.live() == 0 && counter.alive.isEmpty() : "left over: " + sky.live();
        System.out.printf("Worst case: %d bursts, %d particles alive at most, %d new in one tick, slowest tick %.1f ms%n",
            bursts, most, counter.worstTick, slowest / 1e6);

        // Every larger size is wider, higher and drawn with at least as many sparks than the one before.
        double width = 0;
        int sparks = 0, height = 0;
        for (Caliber caliber : Caliber.SHELLS) {
            Counter seen = new Counter();
            Sky one = new Sky(3);
            one.burst(Shapes.PEONY, star(Shapes.PEONY, 1), caliber, 0, 110, 30, 10, near, seen);
            for (int t = 11; t < 18; t++) one.tick(t, near, seen);
            System.out.printf("%s: %d sparks, thrown at %.2f%n", caliber, seen.sparks, seen.farthest);
            assert seen.farthest > 1.2 * width && seen.sparks >= sparks && caliber.height > height : caliber;
            width = seen.farthest;
            sparks = seen.sparks;
            height = caliber.height;
        }

        // Six of the very largest at once, with trails, stay within the limit and burn out.
        Sky huge = new Sky(8);
        Counter all = new Counter();
        for (int i = 0; i < 6; i++) assert huge.add(ShellEvent.fire(Caliber.THIRTY_TWO_INCH, heavy, i * 9, 64, 60, 0, 0, Caliber.THIRTY_TWO_INCH.height,
            2000 + i, Caliber.THIRTY_TWO_INCH.rise), 2000 + i, near);
        int peak = 0;
        long worst = 0;
        for (int t = 2006; t < 2700; t++) {
            long start = System.nanoTime();
            huge.tick(t, near, all);
            worst = Math.max(worst, System.nanoTime() - start);
            all.tick();
            peak = Math.max(peak, all.alive.size());
        }
        assert all.flashes == 6 && peak > 3000 && peak <= 14_000 && huge.live() == 0 && all.alive.isEmpty() : all.flashes + " " + peak + " " + huge.live();
        System.out.printf("Six thirty-two-inch shells: %d particles alive at most, slowest tick %.1f ms%n", peak, worst / 1e6);

        // An eight-inch shell opens wider than a rocket, over several ticks, and thins out far away.
        Counter big = new Counter(), far = new Counter(), small = new Counter();
        new Sky(3).burst(Shapes.PEONY, star(Shapes.PEONY, 1), Caliber.ROCKET, 0, 100, 30, 10, near, small);
        Sky wide = new Sky(3), distant = new Sky(3);
        wide.burst(Shapes.PEONY, star(Shapes.PEONY, 1), Caliber.EIGHT_INCH, 0, 110, 30, 10, near, big);
        int first = big.sparks;
        for (int t = 11; t < 15; t++) wide.tick(t, near, big);
        assert first * 2 < big.sparks && big.sparks > small.sparks && big.sparks <= 3 * small.sparks : first + " " + big.sparks;
        assert big.farthest > 2.5 * small.farthest;
        distant.burst(Shapes.PEONY, star(Shapes.PEONY, 1), Caliber.EIGHT_INCH, 0, 110, 240, 10, near, far);
        for (int t = 11; t < 15; t++) distant.tick(t, near, far);
        assert far.sparks < big.sparks * 0.8 && far.sparks > 100 : far.sparks + " of " + big.sparks;

        // Its explosion is heard with the burst, not with the launch, and only big shells have one.
        for (Caliber caliber : List.of(Caliber.CAKE, Caliber.THREE_INCH, Caliber.FIVE_INCH, Caliber.EIGHT_INCH, Caliber.SIXTEEN_INCH, Caliber.THIRTY_TWO_INCH)) {
            Sky loud = new Sky(5);
            List<String> heard = new ArrayList<>();
            Counter listen = new Counter() {
                @Override public void sound(BurstSound sound, double x, double y, double z) {
                    super.sound(sound, x, y, z);
                    if (y > 100) heard.add(sound.sound());
                }
            };
            loud.add(ShellEvent.fire(caliber, star(Shapes.PEONY, 1), 0, 64, 0, 0, 0, 60, 100, 48), 100, near);
            for (long t = 100; t < 148; t++) loud.tick(t, near, listen);
            assert heard.isEmpty() : heard;
            for (long t = 148; t < 160; t++) loud.tick(t, near, listen);
            assert heard.contains("minecraft:entity.generic.explode") == (caliber != Caliber.CAKE && caliber != Caliber.THREE_INCH) && heard.stream().anyMatch(s -> s.contains("blast")) : heard;
        }

        // Late, early and too many shots are dropped; a new world starts empty.
        Sky strict = new Sky(4);
        ShellEvent shot = ShellEvent.fire(Caliber.CAKE, heavy, 0, 64, 0, 0, 0, 25, 1000, 25);
        assert !strict.add(shot, 1100, near) && !strict.add(shot, 700, near) && strict.add(shot, 1000, near);
        int taken = 1;
        while (strict.add(shot, 1000, near)) taken++;
        assert taken == 256 : taken;
        strict.clear();
        Counter none = new Counter();
        for (long t = 1000; t < 1100; t++) strict.tick(t, near, none);
        assert none.sparks + none.flashes + none.sounds == 0;
    }
}
