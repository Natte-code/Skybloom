package dev.skybloom;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * The blast each effect makes, shared by the data pack and the mod's client so both sound the
 * same, and a small queue that plays it late by distance: sound travels at about 343 m/s, so a
 * burst 100 blocks away is heard roughly six ticks after it is seen. The delay is capped.
 */
public record BurstSound(String sound, float volume, float pitch) {
    public static final double BLOCKS_PER_TICK = 343.0 / 20.0;
    public static final int MAX_DELAY_TICKS = 40;
    /** Ticks from the blast to the crackle of twinkling stars, as in vanilla. */
    static final int TWINKLE_TICKS = 16;
    /** Blocks from which vanilla uses its distant crackle. */
    private static final double TWINKLE_FAR = 16;

    private static final BurstSound[] BY_EFFECT = {
        new BurstSound("minecraft:entity.firework_rocket.large_blast", 4, 0.9f),
        new BurstSound("minecraft:entity.firework_rocket.blast", 4, 1.2f),
        new BurstSound("minecraft:entity.firework_rocket.large_blast", 4, 0.8f),
        new BurstSound("minecraft:entity.firework_rocket.blast", 4, 1.1f),
        new BurstSound("minecraft:entity.firework_rocket.blast", 4, 1.35f), // Spiral
        new BurstSound("minecraft:entity.firework_rocket.large_blast", 4, 0.75f), // Saturn
        new BurstSound("minecraft:entity.firework_rocket.large_blast", 4, 0.95f), // Double Ring
        new BurstSound("minecraft:entity.firework_rocket.twinkle", 4, 1.25f), // Helix
        new BurstSound("minecraft:entity.firework_rocket.launch", 4, 0.7f), // Comet
        new BurstSound("minecraft:entity.firework_rocket.blast", 4, 1.45f), // Crossette
        new BurstSound("minecraft:entity.firework_rocket.large_blast", 4, 1.15f), // Star
        new BurstSound("minecraft:entity.firework_rocket.large_blast", 4, 1.05f), // Flower
        new BurstSound("minecraft:entity.firework_rocket.twinkle_far", 4, 0.85f), // Rain
        new BurstSound("minecraft:entity.firework_rocket.large_blast", 4, 1.25f), // Snowflake
        new BurstSound("minecraft:entity.firework_rocket.large_blast", 4, 1.1f), // Dandelion
        new BurstSound("minecraft:entity.firework_rocket.large_blast", 4, 1.0f), // Heart
        new BurstSound("minecraft:entity.firework_rocket.large_blast", 4, 0.82f), // Brocade
        new BurstSound("minecraft:entity.firework_rocket.twinkle", 4, 1.08f), // Jellyfish
        new BurstSound("minecraft:entity.firework_rocket.twinkle_far", 4, 0.72f), // Waterfall
        new BurstSound("minecraft:entity.firework_rocket.large_blast", 4, 1.02f), // Chrysanthemum
        new BurstSound("minecraft:entity.firework_rocket.blast", 4, 0.88f), // Echo
        new BurstSound("minecraft:entity.firework_rocket.twinkle", 4, 1.4f), // Butterfly
        new BurstSound("minecraft:entity.firework_rocket.large_blast", 4, 1.18f), // Crown
        new BurstSound("minecraft:entity.firework_rocket.launch", 4, 1.12f), // Vortex
        new BurstSound("minecraft:entity.firework_rocket.blast", 4, 1.0f), // Cube
        new BurstSound("minecraft:entity.firework_rocket.large_blast", 4, 0.88f), // Spruce
        new BurstSound("minecraft:entity.firework_rocket.twinkle_far", 4, 1.2f), // Moon
        new BurstSound("minecraft:entity.firework_rocket.blast", 4, 1.6f), // Lightning
        new BurstSound("minecraft:entity.firework_rocket.large_blast", 4, 0.6f), // Dragon
        new BurstSound("minecraft:entity.firework_rocket.large_blast", 4, 0.7f), // Cluster
        new BurstSound("minecraft:entity.firework_rocket.launch", 4, 0.55f), // Volcano
        new BurstSound("minecraft:entity.firework_rocket.twinkle", 4, 1.6f), // Bees
    };

    private static final BurstSound LETTERS = new BurstSound("minecraft:entity.firework_rocket.large_blast", 4, 1.2f);

    /** @param effect a LaunchEvent effect id */
    public static BurstSound of(int effect) {
        if (Shapes.isWord(effect)) return LETTERS;
        if (effect < 0 || effect >= BY_EFFECT.length) {
            throw new IllegalArgumentException("unknown effect " + effect);
        }
        return BY_EFFECT[effect];
    }

    /** Ticks between seeing and hearing a burst at this distance; NaN or negative counts as 0. */
    public static int delayTicks(double distance) {
        if (!(distance > 0)) return 0;
        return (int) Math.min(MAX_DELAY_TICKS, Math.round(distance / BLOCKS_PER_TICK));
    }

    /** One sound due at a game tick, at a world position. */
    public record Pending(BurstSound sound, double x, double y, double z, long tick) {}

    /** Bounded queue of sounds waiting for their tick. Not thread safe; use the client thread. */
    public static final class Queue {
        private final int capacity;
        private final ArrayDeque<Pending> pending = new ArrayDeque<>();
        /** Whether what is added from now on is heard late by distance. */
        boolean delayed = true;

        public Queue(int capacity) {
            if (capacity < 1) throw new IllegalArgumentException("capacity must be >= 1");
            this.capacity = capacity;
        }

        /**
         * Schedules the blast of one burst for a listener at (lx, ly, lz). Returns false, and
         * drops the sound, when the queue is full.
         */
        public boolean add(int effect, double x, double y, double z, long startTick,
                           double lx, double ly, double lz) {
            return add(of(effect), x, y, z, startTick, lx, ly, lz);
        }

        public boolean add(LaunchEvent event, double lx, double ly, double lz) {
            if (!addBurst(event.effect(), event.star(), 1, 1, event.x(), event.y(), event.z(), event.startTick(), lx, ly, lz)) return false;
            chime(event.star(), event.seed(), event.x(), event.y(), event.z(), event.startTick(), lx, ly, lz);
            return true;
        }

        void chime(Star star, long seed, double x, double y, double z, long tick, double lx, double ly, double lz) {
            if (star != null && star.modifiers().contains(Modifier.AMETHYST_CHIME)) {
                String key = Modifier.AMETHYST_CHIME.key();
                var params = ModifierCatalog.parameters(key, seed);
                var chime = new BurstSound(ModifierCatalog.find(key).orElseThrow().soundId(), 1, (float) params.soundPitch());
                add(chime, x, y, z, tick + params.soundDelayTicks(), lx, ly, lz);
            }
        }

        /**
         * The blast of a burst and, if its star twinkles, the crackle after it. Stars bursting
         * together crackle once, as in vanilla.
         *
         * @param star   null for a burst of the data pack
         * @param volume times the usual volume; also {@code pitch}
         */
        public boolean addBurst(int effect, Star star, float volume, float pitch, double x, double y, double z,
                                long startTick, double lx, double ly, double lz) {
            BurstSound blast = of(effect);
            boolean added = add(new BurstSound(blast.sound, blast.volume * volume, Math.max(0.5f, blast.pitch * pitch)),
                x, y, z, startTick, lx, ly, lz);
            if (star == null || !star.modifiers().contains(Modifier.TWINKLE)) return added;
            double dx = x - lx, dy = y - ly, dz = z - lz;
            boolean far = dx * dx + dy * dy + dz * dz >= TWINKLE_FAR * TWINKLE_FAR;
            // Vanilla varies the pitch at random between 0.9 and 1.05.
            BurstSound crackle = new BurstSound("minecraft:entity.firework_rocket.twinkle" + (far ? "_far" : ""),
                blast.volume * volume, 0.9f + 0.05f * (startTick & 3));
            boolean heard = pending.stream().anyMatch(p -> p.x == x && p.y == y && p.z == z && p.sound.equals(crackle));
            return heard ? added : add(crackle, x, y, z, startTick + TWINKLE_TICKS, lx, ly, lz) && added;
        }

        /** The same for any other sound. */
        public boolean add(BurstSound sound, double x, double y, double z, long startTick,
                                double lx, double ly, double lz) {
            double dx = x - lx, dy = y - ly, dz = z - lz;
            long due = startTick + (delayed ? delayTicks(Math.sqrt(dx * dx + dy * dy + dz * dz)) : 0);
            Pending next = new Pending(sound, x, y, z, due);
            // Several stars bursting as one are heard as one, as in vanilla, and not as many times as loud.
            if (pending.contains(next)) return true;
            if (pending.size() >= capacity) return false;
            pending.add(next);
            return true;
        }

        /** Removes and returns every sound due at or before this tick, oldest first. */
        public List<Pending> poll(long now) {
            List<Pending> due = new ArrayList<>();
            pending.removeIf(p -> {
                if (p.tick() > now) return false;
                due.add(p);
                return true;
            });
            return due;
        }

        public void clear() {
            pending.clear();
        }

        public int size() {
            return pending.size();
        }
    }
}
