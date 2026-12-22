package dev.skybloom;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Immutable per-burst color behaviour of a star: base colors, fade colors, how the base colors
 * spread over the particles, and modifiers. Built from plain dye ids so it does not depend on any
 * item or network type. Rendering methods run per particle per frame and never allocate.
 */
public final class StarPalette {
    public static final int MAX_COLORS = 4;
    public static final int MAX_FADES = 4;
    public static final int MAX_MODIFIERS = 3;
    /** Hard cap on trail layers any palette can ask for. */
    public static final int MAX_TRAIL_LAYERS = 12;

    /** Burst life fraction where colors start shifting toward the fade colors. */
    static final double FADE_START = 0.35;
    /** Burst life fraction where twinkling starts. */
    static final double TWINKLE_START = 0.5;
    /** Life span over which twinkling particles go from always visible to fully blinking. */
    static final double TWINKLE_RAMP = 0.1;

    private static final int FADE_SALT = 0x5bd1e995;

    private final int[] colorIds;
    private final int[] fadeIds;
    private final Distribution distribution;
    private final Set<Modifier> modifiers;
    private final boolean twinkle;
    private final boolean trail;

    /** Glow colors of the base dyes, plus the first one repeated at the end for cyclic gradients. */
    private final int[] colors;
    private final int[] cyclicColors;
    private final int[] fades;
    private final int[] cyclicFades;

    /**
     * @param colorIds     1..4 base dye ids, each 0..15
     * @param fadeIds      0..4 fade dye ids, each 0..15
     * @param distribution how base (and fade) colors spread over the particles
     * @param modifiers    at most 3 modifiers, no nulls
     * @throws IllegalArgumentException on any invalid argument
     */
    public StarPalette(int[] colorIds, int[] fadeIds, Distribution distribution, Set<Modifier> modifiers) {
        if (colorIds == null || colorIds.length < 1 || colorIds.length > MAX_COLORS) {
            throw new IllegalArgumentException("a star needs 1.." + MAX_COLORS + " colors");
        }
        if (fadeIds == null || fadeIds.length > MAX_FADES) {
            throw new IllegalArgumentException("a star takes 0.." + MAX_FADES + " fade colors");
        }
        if (distribution == null) {
            throw new IllegalArgumentException("distribution must not be null");
        }
        if (modifiers == null || modifiers.size() > MAX_MODIFIERS) {
            throw new IllegalArgumentException("a star takes 0.." + MAX_MODIFIERS + " modifiers");
        }
        EnumSet<Modifier> mods = EnumSet.noneOf(Modifier.class);
        for (Modifier m : modifiers) {
            if (m == null) {
                throw new IllegalArgumentException("modifiers must not contain null");
            }
            mods.add(m);
        }

        this.colorIds = colorIds.clone();
        this.fadeIds = fadeIds.clone();
        this.distribution = distribution;
        this.modifiers = Collections.unmodifiableSet(mods);
        this.twinkle = mods.contains(Modifier.TWINKLE);
        this.trail = mods.contains(Modifier.TRAIL);

        this.colors = glow(this.colorIds);
        this.cyclicColors = cyclic(colors);
        this.fades = glow(this.fadeIds);
        this.cyclicFades = fades.length == 0 ? fades : cyclic(fades);
    }

    /** The palette of a star: its colors, fades, distribution and modifiers. */
    public static StarPalette of(Star star) {
        if (star == null) {
            throw new IllegalArgumentException("star must not be null");
        }
        return new StarPalette(ids(star.colors()), ids(star.fades()), star.distribution(), star.modifiers());
    }

    private static int[] ids(List<Integer> dyes) {
        int[] out = new int[dyes.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = dyes.get(i);
        }
        return out;
    }

    private static int[] glow(int[] ids) {
        int[] out = new int[ids.length];
        for (int i = 0; i < ids.length; i++) {
            out[i] = Dyes.glow(ids[i]); // validates 0..15
        }
        return out;
    }

    private static int[] cyclic(int[] palette) {
        int[] out = new int[palette.length + 1];
        System.arraycopy(palette, 0, out, 0, palette.length);
        out[palette.length] = palette[0];
        return out;
    }

    public int[] colorIds() {
        return colorIds.clone();
    }

    public int[] fadeIds() {
        return fadeIds.clone();
    }

    public Distribution distribution() {
        return distribution;
    }

    /** Unmodifiable view. */
    public Set<Modifier> modifiers() {
        return modifiers;
    }

    /**
     * Display color of one particle.
     *
     * @param index    particle index, 0..tips-1
     * @param tips     particle count of the burst, &gt; 0
     * @param progress burst life 0..1 (clamped); must be finite
     * @return packed {@code 0xRRGGBB}
     */
    public int color(int index, int tips, double progress) {
        if (tips <= 0 || index < 0 || index >= tips) {
            throw new IllegalArgumentException("index must be in 0..tips-1");
        }
        if (!Double.isFinite(progress)) {
            throw new IllegalArgumentException("progress must be finite");
        }
        int base = pick(colors, cyclicColors, index, tips, 0);
        if (fades.length == 0 || progress <= FADE_START) {
            return base;
        }
        double t = Math.min(1.0, (progress - FADE_START) / (1.0 - FADE_START));
        t = t * t * (3.0 - 2.0 * t); // smoothstep: eases in and out of the shift
        return Colors.blend(base, pick(fades, cyclicFades, index, tips, FADE_SALT), t);
    }

    /** Whether {@link Distribution#CORE} puts this particle in the inner burst. */
    static boolean isCore(int index) {
        return index % 4 == 0;
    }

    private int pick(int[] palette, int[] cyclicPalette, int index, int tips, int salt) {
        int n = palette.length;
        if (n == 1) {
            return palette[0];
        }
        return switch (distribution) {
            case ALTERNATING -> palette[index % n];
            case MIXED -> palette[(int) (((mix(index * 0x9E3779B9 + salt) >>> 1) * (long) n) >>> 31)];
            // Whoever places the particles decides what the index follows, see Sparks.
            case RADIAL, LAYERED, SPLIT, SPIRAL -> palette[(int) ((long) index * n / tips)];
            case CORE -> isCore(index) ? palette[0] : palette[1 + index % (n - 1)];
            case GRADIENT -> Colors.gradient(cyclicPalette, index / (double) tips);
        };
    }

    /**
     * Opacity multiplier in [0, 1]. Without {@link Modifier#TWINKLE} it is always 1. With it,
     * from progress 0.5 each particle blinks on and off per 2-tick step, deterministically by
     * index and tick, about half of them visible at any moment; the off level ramps from 1 to 0
     * over progress 0.5..0.6 so the twinkle eases in.
     */
    public double opacity(int index, long tick, double progress) {
        if (!twinkle || !(progress >= TWINKLE_START)) {
            return 1.0;
        }
        int step = (int) (tick >> 1) ^ (int) (tick >>> 33);
        if ((mix(index * 0x9E3779B9 + step * 0x85EBCA6B) & 1) == 0) {
            return 1.0;
        }
        double off = 1.0 - (progress - TWINKLE_START) / TWINKLE_RAMP;
        return off > 0.0 ? Math.min(1.0, off) : 0.0;
    }

    /** Trail layers to draw: {@code base + 4} capped at 12 with {@link Modifier#TRAIL}, else {@code base}. */
    public int trailLayers(int base) {
        if (base < 0) {
            throw new IllegalArgumentException("base must not be negative");
        }
        return trail ? Math.min(MAX_TRAIL_LAYERS, base + 4) : base;
    }

    /** Stable 32-bit avalanche hash (murmur3 finalizer). */
    private static int mix(int h) {
        h ^= h >>> 16;
        h *= 0x85EBCA6B;
        h ^= h >>> 13;
        h *= 0xC2B2AE35;
        h ^= h >>> 16;
        return h;
    }
}
