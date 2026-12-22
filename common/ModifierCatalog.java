package dev.skybloom;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Loader-neutral data for the four modifiers made from other vanilla items.
 *
 * <p>These string keys are catalog keys, not serialized ids. The ids saved in worlds and sent
 * over the network are in {@link Modifier}, where {@link Modifier#TRAIL} stays 0 and
 * {@link Modifier#TWINKLE} stays 1.
 */
public final class ModifierCatalog {
    public static final String TRAIL_KEY = "trail";
    public static final String TWINKLE_KEY = "twinkle";
    public static final int MAX_SELECTION = 3;

    private static final ModifierSpec AMETHYST_CHIME = new ModifierSpec(
        "amethyst_chime",
        "minecraft:amethyst_shard",
        "Amethyst Chime",
        "Ametistklang",
        "Adds one soft amethyst chime near the burst start.",
        "Lägger till en mjuk ametistklang nära krevadens början.",
        "minecraft:block.amethyst_block.chime",
        Set.of());
    private static final ModifierSpec GOLD_GLITTER = new ModifierSpec(
        "gold_glitter",
        "minecraft:gold_nugget",
        "Gold Glitter",
        "Guldglitter",
        "Adds a few small golden spark specks.",
        "Lägger till några små gyllene gnistor.",
        "",
        Set.of("honeycomb_persistence", TRAIL_KEY));
    private static final ModifierSpec HONEYCOMB_PERSISTENCE = new ModifierSpec(
        "honeycomb_persistence",
        "minecraft:honeycomb",
        "Honeycomb",
        "Bikaka",
        "Extends the faint spark tail by a short, capped duration.",
        "Förlänger den svaga gnistans svans en kort, begränsad tid.",
        "",
        Set.of("gold_glitter", TRAIL_KEY));
    private static final ModifierSpec PHANTOM_SLOW_FALL = new ModifierSpec(
        "phantom_slow_fall",
        "minecraft:phantom_membrane",
        "Phantom Slow-Fall",
        "Fantomfall",
        "Reduces downward acceleration without changing the burst origin.",
        "Minskar fallaccelerationen utan att flytta krevadens startpunkt.",
        "",
        Set.of());

    private static final List<ModifierSpec> ENTRIES = List.of(
        AMETHYST_CHIME,
        GOLD_GLITTER,
        HONEYCOMB_PERSISTENCE,
        PHANTOM_SLOW_FALL);
    private static final Map<String, ModifierSpec> BY_KEY = Map.of(
        AMETHYST_CHIME.key(), AMETHYST_CHIME,
        GOLD_GLITTER.key(), GOLD_GLITTER,
        HONEYCOMB_PERSISTENCE.key(), HONEYCOMB_PERSISTENCE,
        PHANTOM_SLOW_FALL.key(), PHANTOM_SLOW_FALL);

    /** Returns the four new specifications in stable display order. */
    public static List<ModifierSpec> entries() {
        return ENTRIES;
    }

    /** Finds a new modifier by its stable catalog key; old wire ids are not catalog entries. */
    public static Optional<ModifierSpec> find(String key) {
        return key == null ? Optional.empty() : Optional.ofNullable(BY_KEY.get(key));
    }

    /**
     * Whether two distinct known modifiers can be combined. This includes the existing
     * {@code trail} and {@code twinkle} catalog keys. Unknown keys are rejected.
     */
    public static boolean compatible(String firstKey, String secondKey) {
        requireKnown(firstKey);
        requireKnown(secondKey);
        if (firstKey.equals(secondKey)) {
            return false;
        }
        ModifierSpec first = BY_KEY.get(firstKey);
        ModifierSpec second = BY_KEY.get(secondKey);
        return (first == null || !first.incompatibleKeys().contains(secondKey))
            && (second == null || !second.incompatibleKeys().contains(firstKey));
    }

    /**
     * Validates a proposed modifier selection against the existing three-modifier cap,
     * duplicate rule, and pairwise compatibility. Unknown or null keys are rejected.
     */
    public static boolean compatibleSelection(Collection<String> keys) {
        Objects.requireNonNull(keys, "keys");
        if (keys.size() > MAX_SELECTION) {
            return false;
        }
        String[] selected = new String[keys.size()];
        int count = 0;
        for (String key : keys) {
            requireKnown(key);
            for (int i = 0; i < count; i++) {
                if (selected[i].equals(key)) {
                    return false;
                }
                if (!compatible(selected[i], key)) {
                    return false;
                }
            }
            selected[count++] = key;
        }
        return true;
    }

    /**
     * Produces deterministic, bounded parameters for one modifier and burst seed.
     * Irrelevant fields use neutral values documented by {@link EffectParameters}.
     */
    public static EffectParameters parameters(String key, long burstSeed) {
        requireNewKey(key);
        return switch (key) {
            case "amethyst_chime" -> new EffectParameters(
                0.85 + bounded(burstSeed, 0x2C1B3C6D, 31) * 0.01,
                bounded(burstSeed, 0x19F17A0B, 5),
                0,
                0.0,
                0,
                1.0,
                1.0);
            case "gold_glitter" -> new EffectParameters(
                1.0,
                0,
                1 + bounded(burstSeed, 0x6A09E667, 3),
                0.60 + bounded(burstSeed, 0xBB67AE85, 5) * 0.05,
                0,
                1.0,
                1.0);
            case "honeycomb_persistence" -> new EffectParameters(
                1.0,
                0,
                0,
                0.0,
                4 + bounded(burstSeed, 0x3C6EF372, 9),
                0.65 + bounded(burstSeed, 0xA54FF53A, 7) * 0.04,
                1.0);
            case "phantom_slow_fall" -> new EffectParameters(
                1.0,
                0,
                0,
                0.0,
                0,
                1.0,
                0.55 + bounded(burstSeed, 0x510E527F, 26) * 0.01);
            default -> throw new IllegalStateException("unhandled catalog key " + key);
        };
    }

    private static int bounded(long seed, int salt, int bound) {
        long value = mix64(seed ^ salt);
        return (int) Long.remainderUnsigned(value, bound);
    }

    private static long mix64(long value) {
        value += 0x9E3779B97F4A7C15L;
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    private static void requireKnown(String key) {
        Objects.requireNonNull(key, "key");
        if (!BY_KEY.containsKey(key) && !key.equals(TRAIL_KEY) && !key.equals(TWINKLE_KEY)) {
            throw new IllegalArgumentException("unknown modifier key " + key);
        }
    }

    private static void requireNewKey(String key) {
        requireKnown(key);
        if (!BY_KEY.containsKey(key)) {
            throw new IllegalArgumentException("no new effect parameters for existing modifier " + key);
        }
    }

    /**
     * Catalog metadata. Keys are stable names for integration, never network ids.
     *
     * @param incompatibleKeys keys which may not be selected with this modifier
     */
    public record ModifierSpec(
        String key,
        String ingredient,
        String labelEnglish,
        String labelSwedish,
        String effectEnglish,
        String effectSwedish,
        String soundId,
        Set<String> incompatibleKeys
    ) {
        public ModifierSpec {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(ingredient, "ingredient");
            Objects.requireNonNull(labelEnglish, "labelEnglish");
            Objects.requireNonNull(labelSwedish, "labelSwedish");
            Objects.requireNonNull(effectEnglish, "effectEnglish");
            Objects.requireNonNull(effectSwedish, "effectSwedish");
            Objects.requireNonNull(soundId, "soundId");
            incompatibleKeys = Set.copyOf(incompatibleKeys);
            if (key.isBlank() || ingredient.isBlank() || labelEnglish.isBlank() || labelSwedish.isBlank()) {
                throw new IllegalArgumentException("modifier key, ingredient and labels must not be blank");
            }
        }
    }

    /**
     * Bounded per-burst effect values: pitch 0.85..1.15, sound delay 0..4 ticks, glitter
     * 1..3 specks at scale 0.60..0.80, persistence +4..12 ticks at opacity 0.65..0.89,
     * and gravity scale 0.55..0.80. Neutral values are pitch 1, delay 0, glitter count/scale
     * 0, persistence ticks 0 with opacity 1, and gravity scale 1.
     */
    public record EffectParameters(
        double soundPitch,
        int soundDelayTicks,
        int glitterSpecks,
        double glitterScale,
        int persistenceTicks,
        double persistenceOpacity,
        double gravityScale
    ) {
        public EffectParameters {
            if (!Double.isFinite(soundPitch) || soundPitch < 0.85 || soundPitch > 1.15
                || soundDelayTicks < 0 || soundDelayTicks > 4
                || glitterSpecks < 0 || glitterSpecks > 3
                || !Double.isFinite(glitterScale) || glitterScale < 0.0 || glitterScale > 0.8
                || (glitterSpecks == 0 && glitterScale != 0.0)
                || (glitterSpecks > 0 && glitterScale < 0.60)
                || persistenceTicks < 0 || persistenceTicks > 12
                || !Double.isFinite(persistenceOpacity)
                || persistenceOpacity < 0.65 || persistenceOpacity > 1.0
                || (persistenceTicks == 0 && persistenceOpacity != 1.0)
                || (persistenceTicks > 0 && persistenceOpacity > 0.89)
                || !Double.isFinite(gravityScale) || gravityScale < 0.55 || gravityScale > 1.0) {
                throw new IllegalArgumentException("modifier effect parameter is outside its safe bounds");
            }
        }
    }

    private ModifierCatalog() {
    }
}
