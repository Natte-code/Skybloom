import dev.skybloom.*;
import java.util.List;
import java.util.Set;

class BurstSoundTest {
    // Pin the original wire ids independently of the launch event implementation.
    private static final int WILLOW = 0, RING = 1, PALM = 2, PEONY = 3;

    public static void main(String[] args) {
        // Same blasts the data pack has always used.
        assert BurstSound.of(WILLOW).equals(new BurstSound("minecraft:entity.firework_rocket.large_blast", 4, 0.9f));
        assert BurstSound.of(RING).equals(new BurstSound("minecraft:entity.firework_rocket.blast", 4, 1.2f));
        assert BurstSound.of(PALM).equals(new BurstSound("minecraft:entity.firework_rocket.large_blast", 4, 0.8f));
        assert BurstSound.of(PEONY).equals(new BurstSound("minecraft:entity.firework_rocket.blast", 4, 1.1f));
        var vanilla = Set.of(
            "minecraft:entity.firework_rocket.blast",
            "minecraft:entity.firework_rocket.large_blast",
            "minecraft:entity.firework_rocket.launch",
            "minecraft:entity.firework_rocket.twinkle",
            "minecraft:entity.firework_rocket.twinkle_far");
        for (int id = 0; id < Shapes.COUNT; id++) {
            var sound = BurstSound.of(id);
            assert vanilla.contains(sound.sound()) : id;
            assert sound.pitch() >= 0.5f && sound.pitch() <= 2 : id;
            assert sound.volume() >= 1 && sound.volume() <= 8 : id;
        }
        assert BurstSound.of(8).sound().equals("minecraft:entity.firework_rocket.launch");
        assert BurstSound.of(12).sound().equals("minecraft:entity.firework_rocket.twinkle_far");
        for (int bad : new int[] {-1, Shapes.COUNT, Integer.MAX_VALUE}) {
            try { BurstSound.of(bad); assert false : bad; } catch (IllegalArgumentException expected) {}
        }

        // Speed of sound, rounded to whole ticks, capped, and safe for odd input.
        assert BurstSound.delayTicks(0) == 0;
        assert BurstSound.delayTicks(-5) == 0;
        assert BurstSound.delayTicks(Double.NaN) == 0;
        assert BurstSound.delayTicks(17.15) == 1;
        assert BurstSound.delayTicks(100) == 6;
        assert BurstSound.delayTicks(343) == 20;
        assert BurstSound.delayTicks(1e9) == BurstSound.MAX_DELAY_TICKS;
        assert BurstSound.delayTicks(Double.POSITIVE_INFINITY) == BurstSound.MAX_DELAY_TICKS;

        // The game plays it as loud as asked, wherever the listener is.
        for (double loud = 0.05; loud < 0.95; loud += 0.1) for (double far : new double[] {0, 3, 15, 17, 40, 100, 160}) {
            float volume = BurstSound.volume(loud, far);
            double gain = Math.min(1, volume) * Math.max(0, 1 - far / (16 * Math.max(1, volume)));
            assert Math.abs(gain - loud) < 0.02 : loud + " at " + far + " is " + gain;
        }

        // Twinkling stars crackle 16 ticks after the blast, once for stars that burst together.
        Star plain = star(PEONY, Modifier.TRAIL), twinkling = star(PEONY, Modifier.TWINKLE);
        assert names(Caliber.CAKE, plain, 5).equals(List.of("50 entity.firework_rocket.blast"));
        assert names(Caliber.CAKE, twinkling, 5).equals(List.of("50 entity.firework_rocket.blast", "66 entity.firework_rocket.twinkle"));
        // From 16 blocks away vanilla has other recordings.
        assert names(Caliber.CAKE, twinkling, 100).equals(List.of("56 entity.firework_rocket.blast_far", "72 entity.firework_rocket.twinkle_far"));
        var together = new BurstSound.Queue(64);
        for (int i = 0; i < 3; i++) assert together.addBurst(Caliber.CAKE, PEONY, twinkling, i, 0, 5, 0, 50, 0, 0, 0);
        assert together.size() == 2 : together.size();
        together.addBurst(Caliber.CAKE, WILLOW, star(WILLOW), 0, 0, 5, 0, 50, 0, 0, 0);
        assert together.size() == 3 : "another kind of blast is heard as well";

        // Every shape goes off with a blast. A larger burst is louder and deeper and has more to it; a farther one is softer, duller and later.
        for (int id = 0; id < Shapes.COUNT; id++) for (double far : new double[] {10, 60}) {
            var heard = hear(Caliber.CAKE, star(id), far);
            assert heard.stream().anyMatch(s -> s.sound().sound().contains("blast")) : id;
        }
        float lastPitch = 3, lastLoud = 0;
        for (Modifier size : new Modifier[] {Modifier.SMALL, Modifier.TRAIL, Modifier.LARGE, Modifier.GIANT}) {
            var heard = hear(Caliber.ROCKET, star(PALM, size), 60);
            BurstSound blast = heard.getFirst().sound();
            assert blast.pitch() < lastPitch && blast.volume() > lastLoud : size + " " + blast;
            lastPitch = blast.pitch();
            lastLoud = blast.volume();
            assert (heard.size() > 1) == (size != Modifier.SMALL) : "only a small one has no echo";
            assert heard.stream().anyMatch(s -> s.sound().sound().endsWith("explode")) == (size == Modifier.GIANT);
        }
        var close = hear(Caliber.ROCKET, star(PEONY), 20).getFirst();
        var distant = hear(Caliber.ROCKET, star(PEONY), 150).getFirst();
        assert gain(close, 20) > gain(distant, 150) + 0.2 && gain(distant, 150) > 0.25 && close.sound().pitch() > distant.sound().pitch() && distant.tick() == 59;
        // An echo is softer than its blast.
        var echo = hear(Caliber.EIGHT_INCH, star(PEONY), 60);
        assert echo.getFirst().sound().sound().endsWith("large_blast_far") && gain(echo.getLast(), 60) < 0.4 * gain(echo.getFirst(), 60);

        // What modifiers add.
        assert hear(Caliber.EIGHT_INCH, star(PEONY, Modifier.SILENT, Modifier.CRACKLE, Modifier.TWINKLE), 30).isEmpty();
        assert hear(Caliber.CAKE, star(PEONY, Modifier.DELAYED), 5).getFirst().tick() == 64;
        assert hear(Caliber.CAKE, star(PEONY, Modifier.DOUBLE_BURST), 5).stream().map(BurstSound.Pending::tick).toList().equals(List.of(50L, 66L));
        assert hear(Caliber.CAKE, star(PEONY, Modifier.WHISTLE), 5).stream().filter(s -> s.sound().sound().endsWith("flute")).count() == 8;
        assert hear(Caliber.CAKE, star(PEONY, Modifier.THUNDER), 5).stream().anyMatch(s -> s.sound().sound().endsWith("lightning_bolt.thunder"));
        var pops = hear(Caliber.ROCKET, star(PEONY, Modifier.CRACKLE), 5).stream().filter(s -> s.sound().sound().endsWith("campfire.crackle")).toList();
        assert pops.size() == 6 && pops.getFirst().tick() > 80 && pops.getLast().tick() < 105 : pops;
        // High up a chime has to reach the ground.
        var chime = hear(Caliber.ROCKET, star(PEONY, Modifier.AMETHYST_CHIME), 45).stream().filter(s -> s.sound().sound().endsWith("chime")).findFirst().orElseThrow();
        assert gain(chime, 45) > 0.4 && gain(chime, 45) > 1.5 * gain(chime, 150) : chime;

        // The game's sliders and the player's own setting make every sound softer by the same part, near and far.
        for (double far : new double[] {2, 10, 45, 150}) for (var sound : hear(Caliber.ROCKET, star(PEONY, Modifier.AMETHYST_CHIME, Modifier.WHISTLE), far)) {
            double full = gain(sound, far);
            assert full > 0.02 && full <= 1 : sound + " at " + far;
            for (double part : new double[] {0.5, 0.1}) {
                assert Math.abs(played(sound, far, 100, part) - part * full) < 1e-4 : sound + " at " + far;
                assert Math.abs(played(sound, far, (int) (100 * part), 1) - part * full) < 1e-4 : sound + " at " + far;
            }
            assert Math.abs(played(sound, far, 99, 1) - 0.99 * full) < 1e-4 : "no step between 99 and 100 percent";
        }
        // Whichever of two alike comes first, the larger one is heard.
        for (Modifier[] order : new Modifier[][] {{Modifier.SMALL, Modifier.GIANT}, {Modifier.GIANT, Modifier.SMALL}}) {
            var two = new BurstSound.Queue(64);
            for (Modifier size : order) two.addBurst(Caliber.ROCKET, PALM, star(PALM, size), 3, 0, 60, 0, 50, 0, 0, 0);
            var blasts = two.poll(54).stream().filter(s -> s.sound().sound().endsWith("large_blast_far")).toList();
            assert blasts.size() == 1 && blasts.getFirst().equals(hear(Caliber.ROCKET, star(PALM, Modifier.GIANT), 60).getFirst()) : blasts;
        }
        // However much whistles and crackles, there is room for the next blast.
        var full = new BurstSound.Queue(64);
        for (int i = 0; i < 20; i++) assert full.addBurst(Caliber.CAKE, PEONY, star(PEONY, Modifier.WHISTLE, Modifier.CRACKLE), i, i, 5, 0, 50, 0, 0, 0) : i;

        // Some shapes add a sound of their own, softer than the blast and never in a cake.
        int accents = 0;
        for (int id = 0; id < Shapes.COUNT; id++) {
            var own = hear(Caliber.ROCKET, star(id), 45).stream().filter(s -> s.sound().sound().startsWith("skybloom:burst.")).toList();
            assert hear(Caliber.CAKE, star(id), 45).stream().noneMatch(s -> s.sound().sound().startsWith("skybloom:")) : id;
            if (own.isEmpty()) continue;
            accents++;
            double blast = hear(Caliber.ROCKET, star(id), 45).stream().filter(s -> s.sound().sound().contains("blast")).mapToDouble(s -> gain(s, 45)).max().orElseThrow();
            for (var s : own) assert s.tick() > 50 && gain(s, 45) > 0.05 && gain(s, 45) < blast : s;
        }
        assert accents == 13 : "every shape with a sound of its own exists: " + accents;
        var large = hear(Caliber.SIXTEEN_INCH, star(PEONY), 80).stream().map(s -> s.sound().sound()).toList();
        assert large.contains(Noise.BOOM.id()) && large.contains(Noise.RUMBLE.id()) : large;

        // The queue releases each sound at start tick plus its delay, and never early.
        var q = new BurstSound.Queue(3);
        assert q.add(RING, 0, 100, 0, 50, 0, 0, 0);    // 100 blocks: due 56
        assert q.add(PEONY, 0, 0, 0, 50, 0, 0, 0);     // here: due 50
        assert q.add(WILLOW, 343, 0, 0, 40, 0, 0, 0);  // 343 blocks: due 60
        assert !q.add(PALM, 0, 0, 0, 50, 0, 0, 0);     // full: dropped
        assert q.size() == 3;
        assert q.poll(49).isEmpty();
        var at50 = q.poll(50);
        assert at50.size() == 1 && at50.get(0).sound().pitch() == 1.1f && at50.get(0).tick() == 50;
        assert q.poll(55).isEmpty();
        assert q.poll(56).size() == 1;
        assert q.poll(1000).size() == 1 && q.size() == 0;
        // A late poll still releases everything that is due, and clear empties the queue.
        q.add(RING, 0, 0, 0, 10, 0, 0, 0);
        q.add(RING, 0, 0, 0, 11, 0, 0, 0);
        assert q.poll(500).size() == 2;
        q.add(RING, 0, 0, 0, 10, 0, 0, 0);
        q.clear();
        assert q.size() == 0 && q.poll(500).isEmpty();
        try { BurstSound.of(RING); new BurstSound.Queue(0); assert false; } catch (IllegalArgumentException expected) {}
        try { q.add(Shapes.COUNT, 0, 0, 0, 0, 0, 0, 0); assert false; } catch (IllegalArgumentException expected) {}
        assert q.size() == 0;
        System.out.println("BurstSoundTest: all tests passed");
    }

    private static Star star(int shape, Modifier... modifiers) {
        return new Star(shape, List.of(1), List.of(), Distribution.MIXED, Set.of(modifiers));
    }

    /** All that is heard this many blocks below a burst at tick 50, in order. */
    private static List<BurstSound.Pending> hear(Caliber caliber, Star star, double far) {
        var queue = new BurstSound.Queue(64);
        assert queue.addBurst(caliber, star.shape(), star, 3, 0, far, 0, 50, 0, 0, 0);
        List<BurstSound.Pending> heard = new java.util.ArrayList<>();
        for (int tick = 0; tick < 300; tick++) heard.addAll(queue.poll(tick));
        for (var s : heard) assert s.sound().pitch() >= 0.5f && s.sound().pitch() <= 2 && s.sound().volume() > 0 && s.sound().volume() < Math.max(64, 1.1 * far) : s;
        return heard;
    }

    private static List<String> names(Caliber caliber, Star star, double far) {
        return hear(caliber, star, far).stream().map(s -> s.tick() + " " + s.sound().sound().replace("minecraft:", "")).toList();
    }

    /** How loud the game plays it. */
    private static double gain(BurstSound.Pending sound, double far) {
        return played(sound, far, 100, 1);
    }

    /** What the game makes of it: its own volume for that sound times what is asked for times the slider, never above 1. */
    private static double played(BurstSound.Pending sound, double far, int percent, double slider) {
        double recorded = sound.sound().sound().equals("minecraft:block.amethyst_block.chime") ? 0.2
            : java.util.Arrays.stream(Noise.values()).filter(n -> n.id().equals(sound.sound().sound())).anyMatch(n -> n == Noise.BUZZ || n == Noise.ICE) ? 0.8
            : sound.sound().sound().equals(Noise.WINGS.id()) ? 0.9 : 1;
        return Math.min(1, ClientSettings.DEFAULT.withVolume(percent).gain(sound.sound(), far) * recorded * slider);
    }
}
