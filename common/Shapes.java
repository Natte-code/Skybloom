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
    public static final int BROCADE = 16;
    public static final int JELLYFISH = 17;
    public static final int WATERFALL = 18;
    public static final int CHRYSANTHEMUM = 19;
    public static final int ECHO = 20;
    public static final int BUTTERFLY = 21;
    public static final int CROWN = 22;
    public static final int VORTEX = 23;
    public static final int CUBE = 24;
    public static final int SPRUCE = 25;
    public static final int MOON = 26;
    public static final int LIGHTNING = 27;
    public static final int DRAGON = 28;
    public static final int CLUSTER = 29;
    public static final int VOLCANO = 30;
    public static final int BEES = 31;

    /**
     * Words, see {@link Letters}. Not one of the {@value #COUNT} shapes that look the same every
     * time: it has no trajectory of its own and only means something together with a star's text.
     * Far from the others, so that they can go on from where they are.
     */
    public static final int LETTERS = 64;
    /** Words in thick letters of which only the edge is drawn. */
    public static final int OUTLINE_LETTERS = 65;
    /** A picture, see {@link Drawing}. */
    public static final int DRAWING = 66;

    /** Number of ordinary shapes; their ids are {@code 0..COUNT-1}. */
    public static final int COUNT = 32;

    /** Indexed by id. Lowercase snake case, used for item ids, translation keys and commands. */
    private static final String[] KEYS = {
        "willow", "ring", "palm", "peony",
        "spiral", "saturn", "double_ring", "helix",
        "comet", "crossette", "star", "flower",
        "rain", "snowflake", "dandelion", "heart",
        "brocade", "jellyfish", "waterfall", "chrysanthemum", "echo", "butterfly", "crown", "vortex",
        "cube", "spruce", "moon", "lightning", "dragon", "cluster", "volcano", "bees",
    };

    static {
        if (KEYS.length != COUNT) {
            throw new AssertionError("Shapes.KEYS must have exactly COUNT entries");
        }
    }

    /** Whether stars of this shape carry something of the player's own: a text or a drawing. */
    public static boolean isWord(int id) {
        return id == LETTERS || id == OUTLINE_LETTERS || id == DRAWING;
    }

    /** Whether {@code id} is one of the {@value #COUNT} shape ids or {@linkplain #isWord words}. */
    public static boolean isKnown(int id) {
        return id >= 0 && id < COUNT || isWord(id);
    }

    /** Whether {@code id} is known and has geometry that can be launched and rendered today. */
    public static boolean isDrawable(int id) {
        return isWord(id) || isKnown(id) && engineOrNull(id) != null;
    }

    /** Whether the shape lies in one plane, or has a best side, and should be turned towards the viewer. */
    public static boolean isFlat(int id) {
        return id == SPIRAL || id == STAR || id == FLOWER || id == SNOWFLAKE || id == HEART
            || id == BUTTERFLY || id == CROWN || id == WATERFALL || id == JELLYFISH
            || id == CUBE || id == SPRUCE || id == MOON || id == LIGHTNING || id == DRAGON || isWord(id);
    }

    /**
     * Stable name of a shape, e.g. {@code "willow"} or {@code "double_ring"}.
     *
     * @throws IllegalArgumentException if the id is not known
     */
    public static String key(int id) {
        requireKnown(id);
        return id == LETTERS ? "letters" : id == OUTLINE_LETTERS ? "outline_letters" : id == DRAWING ? "drawing" : KEYS[id];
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
            throw new IllegalArgumentException("shape " + key(id) + " (" + id + ") cannot be drawn yet");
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
            case BROCADE -> ParticleEngine.BROCADE;
            case JELLYFISH -> ParticleEngine.JELLYFISH;
            case WATERFALL -> ParticleEngine.WATERFALL;
            case CHRYSANTHEMUM -> ParticleEngine.CHRYSANTHEMUM;
            case ECHO -> ParticleEngine.ECHO;
            case BUTTERFLY -> ParticleEngine.BUTTERFLY;
            case CROWN -> ParticleEngine.CROWN;
            case VORTEX -> ParticleEngine.VORTEX;
            case CUBE -> ParticleEngine.CUBE;
            case SPRUCE -> ParticleEngine.SPRUCE;
            case MOON -> ParticleEngine.MOON;
            case LIGHTNING -> ParticleEngine.LIGHTNING;
            case DRAGON -> ParticleEngine.DRAGON;
            case CLUSTER -> ParticleEngine.CLUSTER;
            case VOLCANO -> ParticleEngine.VOLCANO;
            case BEES -> ParticleEngine.BEES;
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
