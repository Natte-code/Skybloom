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
    /** Blocks from which vanilla uses the distant kind of these sounds. */
    private static final double FAR = 16;
    private static final String BLAST = "minecraft:entity.firework_rocket.blast", LARGE_BLAST = "minecraft:entity.firework_rocket.large_blast",
        TWINKLE = "minecraft:entity.firework_rocket.twinkle", EXPLODE = "minecraft:entity.generic.explode",
        CHIME = ModifierCatalog.find(Modifier.AMETHYST_CHIME.key()).orElseThrow().soundId();
    private static final java.util.Set<String> HAS_FAR = java.util.Set.of(BLAST, LARGE_BLAST, TWINKLE);
    /** Pitches of a whistling star, two ticks apart: it rises and then runs out of breath. */
    private static final double[] WHISTLE = {1.2, 1.4, 1.6, 1.8, 1.95, 1.85, 1.65, 1.4};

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

    /**
     * The volume that makes the game play a sound this loud, 0 to 1, for someone at this distance.
     * The game takes a volume above 1 as reach, not as loudness: up close it plays at full strength
     * and falls evenly to nothing at 16 blocks times the volume.
     */
    public static float volume(double loudness, double distance) {
        double loud = Math.max(0, Math.min(0.94, loudness));
        double reach = distance / (16 * (1 - loud));
        return (float) (reach > 1 ? reach : loud / (1 - Math.min(0.99, distance / 16)));
    }

    /** How loud it is, 0 to 1, for someone at this distance: the other way around from {@link #volume}. */
    double loudness(double distance) {
        return Math.max(0, Math.min(1, 1 - distance / (16 * Math.max(1, volume)))) * Math.min(1, volume);
    }

    /** The game plays every sound at a volume of its own on top of the one asked for. */
    double recorded() {
        return sound.equals(CHIME) ? 0.2 : Noise.recorded(sound);
    }

    /** From 0 to 1, evenly spread and the same for the same burst. */
    private static double share(long seed, double place) {
        return new java.util.Random(seed * 31 + Double.doubleToLongBits(place)).nextDouble();
    }

    /** A burst and whoever listens to it. */
    private record Ear(double x, double y, double z, double lx, double ly, double lz) {
        double distance() {
            double dx = x - lx, dy = y - ly, dz = z - lz;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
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
            return addBurst(Caliber.ROCKET, event.effect(), event.star(), event.seed(), event.x(), event.y(), event.z(), event.startTick(), lx, ly, lz);
        }

        /**
         * Everything that is heard of one burst: the blast, what lies under it if it is big, its
         * echo, the crackle of twinkling stars and what the star's modifiers add. Stars that burst
         * together sound alike only once, as in vanilla.
         *
         * @param star null for a burst of the data pack
         * @param seed for what varies a little from one burst to the next
         * @return false if the queue was too full for the blast
         */
        public boolean addBurst(Caliber caliber, int effect, Star star, long seed, double x, double y, double z,
                                long tick, double lx, double ly, double lz) {
            BurstSound shape = of(effect);
            if (Effects.has(star, Modifier.SILENT)) return true;
            Ear ear = new Ear(x, y, z, lx, ly, lz);
            long start = tick + Effects.wait(star);
            double wide = Effects.size(star);
            boolean shell = caliber.isShell(), big = shell || wide > 1;
            // What is wider is louder and deeper.
            double level = caliber.volume * (0.4 + 0.6 * wide), pitch = caliber.pitch * Math.pow(wide, -0.3) * (0.97 + 0.06 * share(seed ^ start, x));

            // Some shapes hiss or whistle; they too go off with a blast, only a softer one.
            boolean blasts = shape.sound.endsWith("blast");
            boolean added = hear(big && shape.sound.endsWith(".blast") ? LARGE_BLAST : shape.sound, level, shape.pitch * pitch, start, ear);
            if (!blasts) hear(big ? LARGE_BLAST : BLAST, 0.6 * level, pitch, start, ear);
            // The last places are for the blasts of other bursts.
            if (pending.size() >= capacity - capacity / 4) return added;
            if (caliber.bang > 0) hear(Noise.BOOM.id(), caliber.bang, 0.86 * caliber.pitch, start, ear);
            // The very largest roll on over the land.
            if (caliber.bang >= 2) hear(Noise.RUMBLE.id(), 0.5 * caliber.bang, 0.5, start + 4, ear);
            if (caliber.bang == 0 && wide == 2) hear(EXPLODE, 0.7, 0.8, start, ear);
            // It comes back from the hills, the later the further away it is. A cake has too many shots for that.
            if (caliber != Caliber.CAKE && wide >= 1) {
                int echo = 7 + (int) Math.min(8, ear.distance() / 24);
                hear(LARGE_BLAST, 0.2 * level, 0.72 * pitch, start + echo, ear);
                if (shell) hear(LARGE_BLAST, 0.1 * level, 0.6 * pitch, start + 2L * echo, ear);
            }
            // Some shapes sound like what they show. In a cake that would be too much of it.
            Noise.Accent accent = caliber == Caliber.CAKE || Shapes.isWord(effect) ? null : Noise.ACCENTS.get(Shapes.key(effect));
            if (accent != null) for (int after : accent.ticks()) {
                hear(accent.noise().id(), accent.level() * level, accent.pitch() * (0.94 + 0.12 * share(seed + after, z)), start + after, ear);
            }
            if (Effects.has(star, Modifier.DOUBLE_BURST)) hear(shape.sound, 0.7 * level, 1.2 * shape.pitch * pitch, start + Effects.SECOND, ear);
            if (star == null) return added;

            // Vanilla varies the pitch at random between 0.9 and 1.05.
            if (Effects.has(star, Modifier.TWINKLE)) hear(TWINKLE, 0.85 * level, 0.9 + 0.05 * (start & 3), start + TWINKLE_TICKS, ear);
            if (Effects.has(star, Modifier.AMETHYST_CHIME)) {
                var params = ModifierCatalog.parameters(Modifier.AMETHYST_CHIME.key(), seed);
                hear(CHIME, 0.9, params.soundPitch(), start + params.soundDelayTicks(), ear);
            }
            if (Effects.has(star, Modifier.CRACKLE)) {
                int[] pops = Sparks.popTicks(star, caliber, caliber == Caliber.CAKE ? 3 : 6);
                for (int i = 0; i < pops.length; i++) hear("minecraft:block.campfire.crackle", 1.1, 1.1 + 0.7 * share(seed + i, x), start + pops[i], ear);
            }
            if (Effects.has(star, Modifier.WHISTLE)) {
                for (int i = 0; i < WHISTLE.length; i++) hear("minecraft:block.note_block.flute", 0.45, WHISTLE[i], start + 3 + 2 * i, ear);
            }
            if (Effects.has(star, Modifier.THUNDER)) {
                hear("minecraft:entity.lightning_bolt.impact", 0.6, 0.8, start, ear);
                hear("minecraft:entity.lightning_bolt.thunder", 1.2, 0.85 + 0.1 * share(seed, z), start + 3, ear);
            }
            return added;
        }

        /** What is heard where a cake or a mortar throws its shot. */
        void lift(Caliber caliber, double x, double y, double z, long tick, double lx, double ly, double lz) {
            Ear ear = new Ear(x, y, z, lx, ly, lz);
            boolean mortar = caliber.isShell();
            // The tubes of a cake are never quite alike.
            double vary = mortar ? 0.95 + 0.1 * share(tick, x) : 0.85 + 0.3 * share(tick, x);
            if (mortar) hear(Noise.FIRE.id(), caliber.volume / Caliber.EIGHT_INCH.volume, 0.79 * caliber.pitch, tick, ear);
            // A thud, and then nothing until it bursts.
            if (caliber == Caliber.THIRTY_TWO_INCH) return;
            hear("minecraft:entity.firework_rocket.launch", mortar ? 0.8 : 0.45, (mortar ? 0.7 : 1.25) * vary, tick, ear);
        }

        /** Late, softer and a little duller by distance. The same sound at the same place and time is heard once, as loud as the loudest. */
        private boolean hear(String sound, double level, double pitch, long tick, Ear ear) {
            double distance = ear.distance();
            String name = distance >= FAR && HAS_FAR.contains(sound) ? sound + "_far" : sound;
            double dull = 1 - Math.min(0.12, distance / 1500);
            BurstSound heard = new BurstSound(name, volume(level / (1 + distance / 90), distance), (float) Math.max(0.5, Math.min(2, pitch * dull)));
            var same = pending.stream().filter(p -> p.x == ear.x && p.y == ear.y && p.z == ear.z && p.sound.sound.equals(name)
                && p.tick == tick + (delayed ? delayTicks(distance) : 0)).findFirst();
            if (same.isPresent()) {
                if (same.get().sound.volume >= heard.volume) return true;
                pending.remove(same.get());
            }
            return add(heard, ear.x, ear.y, ear.z, tick, ear.lx, ear.ly, ear.lz);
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
