package dev.skybloom;

import java.util.List;

/**
 * What modifiers do to one spark after it has been thrown. {@link Flight} moves it by these numbers;
 * {@link Sparks.Spark} says when it shows and in which color. Ages are in ticks since the burst.
 *
 * @param size    times as large as it would be drawn
 * @param salt    a number of its own, so that sparks do not all do the same at the same time
 * @param lit     age at which it lights up; it flies unseen until then
 * @param spin    radians it turns around the burst's upright axis each tick
 * @param axisX   where it starts from that axis; also {@code axisZ}
 * @param wind    blocks per tick it speeds up towards the west, each tick
 * @param swim    how hard it steers about, in blocks per tick
 * @param waveX   how far the wave lifts it; also {@code waveY}, {@code waveZ}
 * @param phase   where on the wave it is, in radians
 * @param scatter age at which it is blown away, 0 for never
 * @param pop     age at which it ends in {@link Sparks#POPS} small ones, 0 for never
 * @param strobe  dark except for short flashes
 * @param colors  the colors it runs through from its first to its last or until it fades; empty to keep one
 * @param began   ticks of its life that had passed when the game got it
 */
public record Style(double size, int salt, int lit, double spin, double axisX, double axisZ, double wind, double swim,
                    double waveX, double waveY, double waveZ, double phase, int scatter, int pop, boolean strobe,
                    List<Integer> colors, int began) {
    public static final Style PLAIN = new Style(1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, false, List.of(), 0);

    /** For a burst this much wider whose sparks live this much longer. */
    Style scaled(double wide, double life) {
        return this == PLAIN ? this : new Style(size, salt, ticks(lit, life), spin / life, axisX * wide, axisZ * wide, wind * wide, swim * Math.sqrt(wide),
            waveX * wide, waveY * wide, waveZ * wide, phase, ticks(scatter, life), ticks(pop, life), strobe, colors, began);
    }

    private static int ticks(int age, double life) {
        return (int) Math.round(age * life);
    }

    /** Without strobing and in gentler colors. */
    Style calm(ClientSettings settings) {
        return this == PLAIN ? this : new Style(size, salt, lit, spin, axisX, axisZ, wind, swim, waveX, waveY, waveZ, phase, scatter, pop, false,
            colors.stream().map(settings::color).toList(), began);
    }

    /** The same after some ticks, this far from the axis. */
    Style after(int ticks, double x, double z) {
        return this == PLAIN ? this : new Style(size, salt, lit, spin, x, z, wind, swim, waveX, waveY, waveZ, phase, scatter, pop, strobe, colors, began + ticks);
    }

    /** Only its size, for the pieces and trails it leaves. */
    Style left() {
        return size == 1 ? PLAIN : new Style(size, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, false, List.of(), 0);
    }

    boolean steers() {
        return spin != 0 || wind != 0 || swim != 0 || waveX != 0 || waveY != 0 || waveZ != 0 || scatter > 0;
    }
}
