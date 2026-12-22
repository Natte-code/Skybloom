package dev.skybloom;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

/**
 * What the modifiers do to a burst: how large it is, when it goes off, and the {@link Style} of its
 * sparks. {@link ModifierCatalog} says which of them there are and which go together. A modifier
 * that does nothing to the star's shape is ignored here, however the star came to have it.
 */
final class Effects {
    /** Ticks a late burst waits, and from a burst to its second one. */
    static final int LATE = 14, SECOND = 16;
    /** The second burst against the first. */
    static final double SECOND_SIZE = 0.55, SECOND_SHARE = 0.5;
    /** A second flash this long after the first reads as lightning, and is slow enough for sensitive eyes. */
    static final int THUNDER_FLASH = 9;
    /** How far a word swings to either side, in radians; it can be read all the way. */
    static final double SWING = 0.6;
    private static final int SEA = 0x40c0ff;

    private Effects() {}

    static boolean has(Star star, Modifier modifier) {
        return star != null && star.modifiers().contains(modifier) && ModifierCatalog.fits(modifier, star.shape());
    }

    /** Times as wide as the shape is by itself. */
    static double size(Star star) {
        return has(star, Modifier.SMALL) ? 0.55 : has(star, Modifier.LARGE) ? 1.5 : has(star, Modifier.GIANT) ? 2 : 1;
    }

    /** Ticks between the end of the rocket's flight and the burst. */
    static int wait(Star star) {
        return has(star, Modifier.DELAYED) ? LATE : 0;
    }

    /**
     * Puts the star's modifiers on the sparks of a burst.
     *
     * @param view  which way right, up and towards the viewer are, see {@link Facing#basis}
     * @param order when each spark lights up if they do so in turn; equal ones do together
     */
    static void apply(Star star, List<Sparks.Spark> sparks, double[] view, List<Double> order, long seed) {
        if (star.modifiers().stream().noneMatch(m -> m.id() > Modifier.PHANTOM_SLOW_FALL.id())) return;
        boolean word = Shapes.isWord(star.shape());
        Random random = new Random(seed ^ 0x5DEECE66DL);
        double size = size(star);
        boolean turns = has(star, Modifier.PIECE_BY_PIECE), spins = has(star, Modifier.SPIN), waves = has(star, Modifier.WAVE);
        boolean strobe = has(star, Modifier.STROBE), shift = has(star, Modifier.COLOR_SHIFT);
        int[] lit = turns ? lit(order, word) : null;
        double cos = Math.cos(-SWING), sin = Math.sin(-SWING);
        // All of a word swings at one speed, or it would come apart.
        int longest = sparks.stream().mapToInt(Sparks.Spark::lifetime).max().orElse(1)
            + (has(star, Modifier.HOLD) ? 60 : 0) + (has(star, Modifier.HEAVY) ? 12 : 0) + (turns ? 34 : 0);
        for (int i = 0; i < sparks.size(); i++) {
            // One bee stays one bee: the same for all of its sparks.
            if (star.shape() == Shapes.BEES) random = new Random((seed ^ 0x5DEECE66DL) + i / Bees.LENGTH);
            Sparks.Spark s = sparks.get(i);
            double vx = s.vx() * size, vy = s.vy() * size, vz = s.vz() * size;
            double gravity = s.gravity() * (word ? 1 : Math.sqrt(size));
            int life = word ? s.lifetime() : (int) Math.round(s.lifetime() * (size < 1 ? 0.85 : 1 + 0.3 * (size - 1)));
            if (has(star, Modifier.HEAVY)) {
                // Not all alike, so that a ball hangs down in strands instead of sinking as it is.
                double heavy = (3.2 * gravity + 0.05) * (word ? 1 : 0.5 + 1.3 * random.nextDouble());
                // What already falls and lasts long falls only half again as fast, or it would end far below the ground.
                gravity = Math.min(heavy, Math.max(1.5 * gravity, 90.0 / life));
                life += 12;
            }
            if (has(star, Modifier.RISING)) gravity = (-0.5 * gravity - 0.22) * (word ? 1 : 0.4 + 1.1 * random.nextDouble());
            if (has(star, Modifier.HOLD)) {
                gravity = 0.006;
                life += 60;
            }
            double swim = 0;
            if (has(star, Modifier.SWARM)) {
                gravity *= 0.3;
                life += 14;
                swim = 0.11 * Math.sqrt(size);
            }
            if (turns) life += word ? 34 : 20;
            // From the viewer's left to right a wave is 14 blocks long in a burst of the usual size.
            double right = (s.vx() * view[0] + s.vy() * view[1] + s.vz() * view[2]) * Sparks.REACH;
            double high = waves ? word ? 0.7 * size : 0.9 * size : 0;
            if (spins && word) {
                double x = vx;
                vx = x * cos - vz * sin;
                vz = x * sin + vz * cos;
            }
            List<Integer> colors = shift && s.color() != Sparks.GOLD ? colors(star, s) : List.of();
            if (strobe) colors = colors.stream().map(c -> Colors.blend(c, 0xffffff, 0.6)).toList();
            int color = strobe && colors.isEmpty() ? Colors.blend(s.color(), 0xffffff, 0.6) : colors.isEmpty() ? s.color() : colors.getFirst();
            // With nothing to fade to, the last color of the shift stays.
            int fade = !colors.isEmpty() && star.fades().isEmpty() ? color : strobe ? Colors.blend(s.fade(), 0xffffff, 0.3) : s.fade();
            Style style = new Style((word ? size : 0.4 + 0.6 * size + (size < 1 ? 0.05 : 0)) * (strobe ? 1.35 : 1), random.nextInt() & 0x3fffffff,
                turns ? lit[i] : 0, spins ? word ? 2 * SWING / longest : 0.055 : 0, 0, 0,
                has(star, Modifier.WIND) ? 0.013 : 0, swim, high * view[3], high * view[4], high * view[5], 2 * Math.PI * right / 14,
                has(star, Modifier.SCATTER) ? (int) (life * 0.68) + random.nextInt(4) : 0,
                has(star, Modifier.CRACKLE) ? (int) (life * 0.74) + random.nextInt(8) : 0, strobe, colors, 0);
            sparks.set(i, new Sparks.Spark(vx, vy, vz, (float) gravity, life, color, fade, s.trail(), s.twinkle(), s.split(), s.delay(), s.spinning(), s.swim(), style));
        }
    }

    /** Letter by letter, or a little at a time for everything else; all of it is lit well before it fades. */
    private static int[] lit(List<Double> order, boolean word) {
        double[] steps = order.stream().mapToDouble(Double::doubleValue).sorted().distinct().toArray();
        int[] lit = new int[order.size()];
        if (steps.length < 48) {
            double each = Math.min(6, (word ? 44.0 : 22.0) / steps.length);
            for (int i = 0; i < lit.length; i++) lit[i] = 5 + (int) (each * java.util.Arrays.binarySearch(steps, order.get(i)));
            return lit;
        }
        List<Integer> turn = new ArrayList<>(IntStream.range(0, lit.length).boxed().toList());
        turn.sort(Comparator.comparing(order::get));
        for (int i = 0; i < lit.length; i++) lit[turn.get(i)] = 5 + i * (word ? 44 : 22) / lit.length;
        return lit;
    }

    /**
     * Mixed colors take turns, all sparks in the same one. In the other layouts each spark goes from
     * its own color through the others and back, so the layout moves through the burst. A single color
     * goes once around the color wheel. The pixels of a drawing always go around the wheel, so they stay different.
     */
    private static List<Integer> colors(Star star, Sparks.Spark spark) {
        List<Integer> glow = star.colors().stream().map(Dyes::glow).distinct().toList();
        List<Integer> colors = new ArrayList<>();
        if (glow.size() > 1 && star.shape() != Shapes.DRAWING) {
            if (star.distribution() == Distribution.MIXED) return glow;
            colors.addAll(glow);
            // A gradient has colors in between; those start from the nearest.
            Collections.rotate(colors, -nearest(glow, spark.color()));
            colors.set(0, spark.color());
            colors.add(spark.color());
            return List.copyOf(colors);
        }
        int own = spark.color(), wheel = own;
        if (star.shape() != Shapes.DRAWING && spread(own) < 60) wheel = SEA;
        for (int third = 0; third < 3; third++) {
            int next = wheel >> 8 & 0xffff | (wheel & 255) << 16;
            colors.add(wheel);
            colors.add(Math.max(wheel >> 16, next >> 16) << 16 | Math.max(wheel >> 8 & 255, next >> 8 & 255) << 8 | Math.max(wheel & 255, next & 255));
            wheel = next;
        }
        if (own != colors.getFirst()) colors.addFirst(own);
        colors.add(own);
        return List.copyOf(colors);
    }

    /** How far from gray. */
    private static int spread(int color) {
        int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
        return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
    }

    private static int nearest(List<Integer> colors, int color) {
        int best = 0, least = Integer.MAX_VALUE;
        for (int i = 0; i < colors.size(); i++) {
            int r = (colors.get(i) >> 16 & 255) - (color >> 16 & 255), g = (colors.get(i) >> 8 & 255) - (color >> 8 & 255), b = (colors.get(i) & 255) - (color & 255);
            int off = r * r + g * g + b * b;
            if (off < least) {
                least = off;
                best = i;
            }
        }
        return best;
    }
}
