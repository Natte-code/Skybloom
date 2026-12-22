package dev.skybloom;

/**
 * How big a burst is. A bigger one throws its sparks further and draws them larger instead of
 * throwing as many more as the area would need.
 */
public enum Caliber {
    /** Also what rockets use: one star exactly as {@link Sparks} makes it. */
    ROCKET(1, 1, 1, 1, 1, 160, 1.15f, 1),
    CAKE(0.7, 0.85, 0.9f, 1, 1, 160, 0.85f, 1.12f),
    EIGHT_INCH(2.8, 1.5, 2.1f, 3, 4, 256, 1.8f, 0.7f);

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

    Caliber(double spread, double life, float sparkSize, int layers, int openTicks, double range, float volume, float pitch) {
        this.spread = spread;
        this.life = life;
        this.sparkSize = sparkSize;
        this.layers = layers;
        this.openTicks = openTicks;
        this.range = range;
        this.volume = volume;
        this.pitch = pitch;
    }
}
