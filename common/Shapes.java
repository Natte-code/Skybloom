package dev.skybloom;

/**
 * The one table of burst shapes: stable effect ids, their names, and which of them can be drawn.
 *
 * <p>Ids are part of the network format, saved items and recipes, so they never change meaning.
 * Every id in {@code 0..COUNT-1} is <em>known</em>: items, stars and recipes may use it. An id is
 * <em>drawable</em> once a {@link ParticleEngine} exists for it; only drawable ids may be sent in
 * a {@link LaunchEvent} or rendered.
 *
 * <p>Adding the geometry for a shape later is one line: its {@code case} in {@link #engineOrNull}.
 * Adding a brand-new shape means a new constant here, a key at the end of {@code KEYS}, and a
 * larger {@link #COUNT}.
 */
public final class Shapes {
    public static final int WILLOW = 0;
    public static final int RING = 1;
    public static final int PALM = 2;
    public static final int PEONY = 3;
    public static final int SPIRAL = 4;
    public static final int SATURN = 5;
    public static final int DOUBLE_RING = 6;
    public static final int HELIX = 7;
    public static final int COMET = 8;
    public static final int CROSSETTE = 9;
    public static final int STAR = 10;
    public static final int FLOWER = 11;
    public static final int RAIN = 12;
    public static final int SNOWFLAKE = 13;
    public static final int DANDELION = 14;
    public static final int HEART = 15;

    /** Number of known ids; valid ids are {@code 0..COUNT-1}. */
    public static final int COUNT = 16;

    /** Indexed by id. Lowercase snake case, used for item ids, translation keys and commands. */
    private static final String[] KEYS = {
        "willow", "ring", "palm", "peony",
        "spiral", "saturn", "double_ring", "helix",
        "comet", "crossette", "star", "flower",
        "rain", "snowflake", "dandelion", "heart",
    };

    static {
        if (KEYS.length != COUNT) {
            throw new AssertionError("Shapes.KEYS must have exactly COUNT entries");
        }
    }

    /** Whether {@code id} is one of the {@value #COUNT} shape ids. */
    public static boolean isKnown(int id) {
        return id >= 0 && id < COUNT;
    }

    /** Whether {@code id} is known and has geometry that can be launched and rendered today. */
    public static boolean isDrawable(int id) {
        return isKnown(id) && engineOrNull(id) != null;
    }

    /** Whether the shape lies in one plane and should be turned towards the viewer. */
    public static boolean isFlat(int id) {
        return id == SPIRAL || id == STAR || id == FLOWER || id == SNOWFLAKE || id == HEART;
    }

    /**
     * Stable name of a shape, e.g. {@code "willow"} or {@code "double_ring"}.
     *
     * @throws IllegalArgumentException if the id is not known
     */
    public static String key(int id) {
        requireKnown(id);
        return KEYS[id];
    }

    /**
     * The trajectory of a drawable shape.
     *
     * @throws IllegalArgumentException if the id is unknown or has no geometry yet
     */
    public static ParticleEngine engine(int id) {
        requireKnown(id);
        ParticleEngine engine = engineOrNull(id);
        if (engine == null) {
            throw new IllegalArgumentException("shape " + KEYS[id] + " (" + id + ") cannot be drawn yet");
        }
        return engine;
    }

    /** Add one {@code case} here when a shape gets its geometry. */
    private static ParticleEngine engineOrNull(int id) {
        return switch (id) {
            case WILLOW -> ParticleEngine.WILLOW;
            case RING -> ParticleEngine.RING;
            case PALM -> ParticleEngine.PALM;
            case PEONY -> ParticleEngine.PEONY;
            case SPIRAL -> ParticleEngine.SPIRAL;
            case SATURN -> ParticleEngine.SATURN;
            case DOUBLE_RING -> ParticleEngine.DOUBLE_RING;
            case HELIX -> ParticleEngine.HELIX;
            case COMET -> ParticleEngine.COMET;
            case CROSSETTE -> ParticleEngine.CROSSETTE;
            case STAR -> ParticleEngine.STAR;
            case FLOWER -> ParticleEngine.FLOWER;
            case RAIN -> ParticleEngine.RAIN;
            case SNOWFLAKE -> ParticleEngine.SNOWFLAKE;
            case DANDELION -> ParticleEngine.DANDELION;
            case HEART -> ParticleEngine.HEART;
            default -> null;
        };
    }

    private static void requireKnown(int id) {
        if (!isKnown(id)) {
            throw new IllegalArgumentException("unknown shape id " + id);
        }
    }

    private Shapes() {
    }
}
