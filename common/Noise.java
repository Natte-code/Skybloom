package dev.skybloom;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Skybloom's own sounds. Each plays one of vanilla's under a name of its own, so that it fits in,
 * has a subtitle that says what really happened, and can be replaced by a resource pack.
 */
public enum Noise {
    FUSE("block.fuse.burn", "Fuse burns", "entity.tnt.primed"),
    LOAD("block.mortar.load", "Shell slides into a mortar", "block.decorated_pot.insert"),
    UNLOAD("block.mortar.unload", "Shell is taken out", "item.bundle.drop_contents"),
    REFUSE("block.mortar.refuse", "Shell does not fit", "block.decorated_pot.insert_fail"),
    FIRE("block.mortar.fire", "Mortar fires", "entity.generic.explode"),
    BURN_OUT("block.cake.burn_out", "Cake burns out", "block.fire.extinguish"),
    CRAFT("ui.pyrotechnic_table.take_result", "Firework is made", "ui.loom.take_result"),
    WORK("entity.villager.work_pyrotechnician", "Pyrotechnician works", "entity.villager.work_fletcher"),
    BOOM("burst.shell", "Shell explodes", "entity.generic.explode"),
    RUMBLE("burst.rumble", "Explosion rolls over the land", "entity.lightning_bolt.thunder"),
    // What some shapes add to their blast.
    RAIN("burst.rain", "Sparks drip", "block.pointed_dripstone.drip_water"),
    ICE("burst.snowflake", "Sparks tinkle", "block.amethyst_cluster.break", 0.8),
    LEAVES("burst.flower", "Sparks rustle", "block.cherry_leaves.break"),
    SIZZLE("burst.sizzle", "Sparks sizzle", "block.fire.ambient"),
    SQUIRT("burst.jellyfish", "Jellyfish glides", "entity.squid.squirt"),
    WATER("burst.waterfall", "Sparks pour down", "entity.player.splash"),
    WINGS("burst.butterfly", "Wings flutter", "entity.phantom.flap", 0.9),
    WIND("burst.vortex", "Sparks whirl", "entity.breeze.wind_burst"),
    MOON("burst.moon", "Moon hums", "block.amethyst_block.resonate"),
    GROWL("burst.dragon", "Firework dragon growls", "entity.ender_dragon.growl"),
    LAVA("burst.volcano", "Sparks pop", "block.lava.pop"),
    BUZZ("burst.bees", "Firework bees buzz", "entity.bee.pollinate", 0.8);

    /** What is heard together with, or shortly after, the blast of one shape. */
    record Accent(Noise noise, double level, double pitch, int... ticks) {}

    /** By {@link Shapes#key}. */
    static final Map<String, Accent> ACCENTS = Map.ofEntries(
        Map.entry("willow", new Accent(SIZZLE, 0.3, 1.6, 16)),
        Map.entry("brocade", new Accent(SIZZLE, 0.4, 1.4, 14, 40)),
        Map.entry("rain", new Accent(RAIN, 0.35, 1.2, 10, 15, 19, 26, 32)),
        Map.entry("snowflake", new Accent(ICE, 0.6, 1.5, 3)),
        Map.entry("flower", new Accent(LEAVES, 0.6, 1.1, 3, 9)),
        Map.entry("jellyfish", new Accent(SQUIRT, 0.45, 0.8, 8)),
        Map.entry("waterfall", new Accent(WATER, 0.35, 1.2, 14)),
        Map.entry("butterfly", new Accent(WINGS, 0.45, 1.6, 6, 18)),
        Map.entry("vortex", new Accent(WIND, 0.4, 0.9, 2)),
        Map.entry("moon", new Accent(MOON, 0.5, 0.8, 4)),
        Map.entry("dragon", new Accent(GROWL, 0.5, 1.3, 6)),
        Map.entry("volcano", new Accent(LAVA, 0.45, 0.9, 4, 8, 11, 17, 21, 28)),
        Map.entry("bees", new Accent(BUZZ, 0.45, 1.2, 5, 20)));

    private static final Map<String, Noise> BY_ID = Arrays.stream(values()).collect(Collectors.toMap(Noise::id, noise -> noise));

    /** The path of its id. */
    public final String path;
    public final String subtitle;
    /** The path of vanilla's sound. */
    public final String vanilla;
    /** How loud the game plays that one if nothing else is asked for. */
    final double recorded;

    Noise(String path, String subtitle, String vanilla) {
        this(path, subtitle, vanilla, 1);
    }

    Noise(String path, String subtitle, String vanilla, double recorded) {
        this.path = path;
        this.subtitle = subtitle;
        this.vanilla = vanilla;
        this.recorded = recorded;
    }

    public String id() {
        return "skybloom:" + path;
    }

    public String subtitleKey() {
        return "subtitles.skybloom." + path;
    }

    /** For a sound that may as well be vanilla's own; 1 for those. */
    static double recorded(String id) {
        Noise noise = BY_ID.get(id);
        return noise == null ? 1 : noise.recorded;
    }
}
