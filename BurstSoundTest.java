import dev.skybloom.BurstSound;
import dev.skybloom.LaunchEvent;

class BurstSoundTest {
    public static void main(String[] args) {
        // Same blasts the data pack has always used.
        assert BurstSound.of(LaunchEvent.WILLOW).equals(new BurstSound("minecraft:entity.firework_rocket.large_blast", 4, 0.9f));
        assert BurstSound.of(LaunchEvent.RING).equals(new BurstSound("minecraft:entity.firework_rocket.blast", 4, 1.2f));
        assert BurstSound.of(LaunchEvent.PALM).equals(new BurstSound("minecraft:entity.firework_rocket.large_blast", 4, 0.8f));
        assert BurstSound.of(LaunchEvent.PEONY).equals(new BurstSound("minecraft:entity.firework_rocket.blast", 4, 1.1f));
        for (int bad : new int[] {-1, 4, Integer.MAX_VALUE}) {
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

        // The queue releases each sound at start tick plus its delay, and never early.
        var q = new BurstSound.Queue(3);
        assert q.add(LaunchEvent.RING, 0, 100, 0, 50, 0, 0, 0);    // 100 blocks: due 56
        assert q.add(LaunchEvent.PEONY, 0, 0, 0, 50, 0, 0, 0);     // here: due 50
        assert q.add(LaunchEvent.WILLOW, 343, 0, 0, 40, 0, 0, 0);  // 343 blocks: due 60
        assert !q.add(LaunchEvent.PALM, 0, 0, 0, 50, 0, 0, 0);     // full: dropped
        assert q.size() == 3;
        assert q.poll(49).isEmpty();
        var at50 = q.poll(50);
        assert at50.size() == 1 && at50.get(0).sound().pitch() == 1.1f && at50.get(0).tick() == 50;
        assert q.poll(55).isEmpty();
        assert q.poll(56).size() == 1;
        assert q.poll(1000).size() == 1 && q.size() == 0;
        // A late poll still releases everything that is due, and clear empties the queue.
        q.add(LaunchEvent.RING, 0, 0, 0, 10, 0, 0, 0);
        q.add(LaunchEvent.RING, 0, 0, 0, 11, 0, 0, 0);
        assert q.poll(500).size() == 2;
        q.add(LaunchEvent.RING, 0, 0, 0, 10, 0, 0, 0);
        q.clear();
        assert q.size() == 0 && q.poll(500).isEmpty();
        try { BurstSound.of(LaunchEvent.RING); new BurstSound.Queue(0); assert false; } catch (IllegalArgumentException expected) {}
        try { q.add(9, 0, 0, 0, 0, 0, 0, 0); assert false; } catch (IllegalArgumentException expected) {}
        assert q.size() == 0;
        System.out.println("BurstSoundTest: all tests passed");
    }
}
