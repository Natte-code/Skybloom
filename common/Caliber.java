package dev.skybloom;

import java.util.Arrays;
import java.util.List;

/**
 * How big a burst is. A bigger one throws its sparks further and draws them larger instead of
 * throwing as many more as the area would need.
 */
public enum Caliber {
    /** Also what rockets use: one star exactly as {@link Sparks} makes it. */
    ROCKET(1, 1, 1, 1, 1, 160, 1.15f, 1),
    CAKE(0.7, 0.85, 0.9f, 1, 1, 160, 0.85f, 1.12f),
    EIGHT_INCH(2.8, 1.5, 2.1f, 3, 4, 256, 1.8f, 0.7f, "eight_inch_shell", 60, 48, 1.6),
    THREE_INCH(1.4, 1.1, 1.3f, 1, 1, 192, 1.3f, 0.9f, "three_inch_shell", 38, 38, 0),
    FIVE_INCH(2, 1.3, 1.7f, 2, 3, 224, 1.55f, 0.8f, "five_inch_shell", 49, 43, 1),
    SIXTEEN_INCH(4.2, 1.8, 3, 4, 5, 384, 2.1f, 0.62f, "sixteen_inch_shell", 80, 60, 2),
    /** Fills the sky. */
    THIRTY_TWO_INCH(6.5, 2.3, 4.6f, 5, 6, 512, 2.5f, 0.55f, "thirty_two_inch_shell", 110, 78, 2.6);

    /** What a mortar takes, smallest first. */
    public static final List<Caliber> SHELLS = Arrays.stream(values()).filter(Caliber::isShell)
        .sorted(java.util.Comparator.comparingDouble(c -> c.spread)).toList();

    /** Times as wide as a rocket's burst. */
    final double spread;
    /** Times as long as a rocket's sparks last. */
    final double life;
    /** Times as large as a rocket's sparks are drawn. */
    final float sparkSize;
    /** Times {@link Sparks#of} is thrown, each a little inside the one before. */
    final int layers;
    /** Ticks over which the sparks are created, so no single frame pays for all of them. */
    final int openTicks;
    /** Blocks from the burst within which players are told about it. */
    public final double range;
    /** How loud its blast is, against 1 for the loudest there is up close; also what {@code pitch} is multiplied with. */
    final float volume;
    final float pitch;
    /** Path of the shell's item id, or null for what no mortar fires. */
    public final String item;
    /** Blocks a mortar throws it. */
    public final int height;
    /** Ticks that takes. */
    public final int rise;
    /** How loud the explosion under its blast is; 0 for none. */
    final double bang;

    Caliber(double spread, double life, float sparkSize, int layers, int openTicks, double range, float volume, float pitch) {
        this(spread, life, sparkSize, layers, openTicks, range, volume, pitch, null, 0, 0, 0);
    }

    Caliber(double spread, double life, float sparkSize, int layers, int openTicks, double range, float volume, float pitch,
            String item, int height, int rise, double bang) {
        this.spread = spread;
        this.life = life;
        this.sparkSize = sparkSize;
        this.layers = layers;
        this.openTicks = openTicks;
        this.range = range;
        this.volume = volume;
        this.pitch = pitch;
        this.item = item;
        this.height = height;
        this.rise = rise;
        this.bang = bang;
    }

    public boolean isShell() {
        return item != null;
    }

    /** Whether only a large mortar can throw it. */
    public boolean isLarge() {
        return spread > EIGHT_INCH.spread;
    }

    /** What the shell is called after. */
    public int inches() {
        return switch (this) {
            case THREE_INCH -> 3;
            case FIVE_INCH -> 5;
            case EIGHT_INCH -> 8;
            case SIXTEEN_INCH -> 16;
            case THIRTY_TWO_INCH -> 32;
            default -> throw new IllegalStateException(this + " is no shell");
        };
    }
}
