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

        // Twinkling stars crackle 16 ticks after the blast, once for stars that burst together.
        Star plain = new Star(PEONY, List.of(1), List.of(), Distribution.MIXED, Set.of(Modifier.TRAIL));
        Star twinkling = new Star(PEONY, List.of(1), List.of(), Distribution.MIXED, Set.of(Modifier.TWINKLE));
        var crackling = new BurstSound.Queue(9);
        assert crackling.addBurst(PEONY, plain, 1, 1, 0, 0, 0, 50, 0, 0, 0);
        assert crackling.addBurst(WILLOW, null, 1, 1, 0, 0, 0, 50, 0, 0, 0) && crackling.size() == 2;
        assert crackling.poll(50).size() == 2 && crackling.size() == 0;
        for (int i = 0; i < 3; i++) assert crackling.addBurst(PEONY, twinkling, 1, 1, 0, 5, 0, 50, 0, 0, 0);
        assert crackling.poll(65).stream().allMatch(p -> p.sound().equals(BurstSound.of(PEONY)));
        var crackle = crackling.poll(66);
        assert crackle.size() == 1 && crackle.get(0).sound().sound().equals("minecraft:entity.firework_rocket.twinkle") : crackle;
        // The next stage and a burst elsewhere crackle on their own; far away it is the distant one, and later.
        crackling.addBurst(PEONY, twinkling, 2, 0.1f, 0, 100, 0, 50, 0, 0, 0);
        crackling.addBurst(PEONY, twinkling, 1, 1, 0, 108, 0, 60, 0, 0, 0);
        assert crackling.size() == 4;
        var blast = crackling.poll(56).get(0).sound();
        assert blast.volume() == 8 && blast.pitch() == 0.5f;
        assert crackling.poll(71).stream().noneMatch(p -> p.sound().sound().contains("twinkle"));
        assert crackling.poll(72).get(0).sound().sound().equals("minecraft:entity.firework_rocket.twinkle_far");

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
}
