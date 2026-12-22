import dev.skybloom.*;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

class StarPaletteTest {
    private static final Set<Modifier> NONE = EnumSet.noneOf(Modifier.class);
    private static final int TIPS = 48;

    public static void main(String[] args) {
        testValidation();
        testDefensiveCopies();
        testAlternating();
        testMixed();
        testGradient();
        testSingleColor();
        testFadeTiming();
        testFadeDistribution();
        testTwinkle();
        testTrailLayers();
        System.out.println("StarPaletteTest: all tests passed");
    }

    private static StarPalette palette(int[] colors, int[] fades, Distribution d, Set<Modifier> mods) {
        return new StarPalette(colors, fades, d, mods);
    }

    private static void testValidation() {
        expectIae(() -> palette(null, new int[0], Distribution.MIXED, NONE));
        expectIae(() -> palette(new int[0], new int[0], Distribution.MIXED, NONE));
        expectIae(() -> palette(new int[]{1, 2, 3, 4, 5}, new int[0], Distribution.MIXED, NONE));
        expectIae(() -> palette(new int[]{1}, null, Distribution.MIXED, NONE));
        expectIae(() -> palette(new int[]{1}, new int[]{1, 2, 3, 4, 5}, Distribution.MIXED, NONE));
        expectIae(() -> palette(new int[]{16}, new int[0], Distribution.MIXED, NONE));
        expectIae(() -> palette(new int[]{-1}, new int[0], Distribution.MIXED, NONE));
        expectIae(() -> palette(new int[]{1}, new int[]{16}, Distribution.MIXED, NONE));
        expectIae(() -> palette(new int[]{1}, new int[0], null, NONE));
        expectIae(() -> palette(new int[]{1}, new int[0], Distribution.MIXED, null));
        Set<Modifier> withNull = new HashSet<>();
        withNull.add(null);
        expectIae(() -> palette(new int[]{1}, new int[0], Distribution.MIXED, withNull));
        // Upper bounds are accepted.
        palette(new int[]{0, 1, 2, 3}, new int[]{4, 5, 6, 7}, Distribution.GRADIENT, EnumSet.of(Modifier.TRAIL, Modifier.TWINKLE, Modifier.AMETHYST_CHIME));
        palette(new int[]{0}, new int[]{15}, Distribution.ALTERNATING, NONE);

        StarPalette p = palette(new int[]{1}, new int[0], Distribution.MIXED, NONE);
        expectIae(() -> p.color(-1, TIPS, 0));
        expectIae(() -> p.color(TIPS, TIPS, 0));
        expectIae(() -> p.color(0, 0, 0));
        expectIae(() -> p.color(0, TIPS, Double.NaN));
        expectIae(() -> p.trailLayers(-1));
    }

    private static void testDefensiveCopies() {
        int[] colors = {1, 2};
        int[] fades = {3};
        Set<Modifier> mods = EnumSet.of(Modifier.TRAIL);
        StarPalette p = palette(colors, fades, Distribution.ALTERNATING, mods);
        colors[0] = 15;
        fades[0] = 15;
        mods.add(Modifier.TWINKLE);
        assert p.color(0, TIPS, 0) == Dyes.glow(1);
        assert p.colorIds()[0] == 1 && p.fadeIds()[0] == 3;
        p.colorIds()[0] = 9;
        assert p.colorIds()[0] == 1;
        assert p.modifiers().equals(EnumSet.of(Modifier.TRAIL));
        try {
            p.modifiers().add(Modifier.TWINKLE);
            throw new AssertionError("modifiers must be unmodifiable");
        } catch (UnsupportedOperationException expected) {
        }
        assert p.opacity(1, 1, 0.9) == 1.0 : "twinkle added after construction must not apply";
    }

    private static void testAlternating() {
        int[] ids = {14, 4, 11};
        StarPalette p = palette(ids, new int[0], Distribution.ALTERNATING, NONE);
        for (int i = 0; i < TIPS; i++) {
            assert p.color(i, TIPS, 0.0) == Dyes.glow(ids[i % 3]);
            assert p.color(i, TIPS, 1.0) == Dyes.glow(ids[i % 3]) : "no fades keeps base";
        }
    }

    private static void testMixed() {
        int[] ids = {14, 4, 11, 5};
        StarPalette p = palette(ids, new int[0], Distribution.MIXED, NONE);
        StarPalette q = palette(ids, new int[0], Distribution.MIXED, NONE);
        int tips = 400;
        int[] counts = new int[4];
        int sameAsAlternating = 0;
        for (int i = 0; i < tips; i++) {
            int c = p.color(i, tips, 0.2);
            assert c == q.color(i, tips, 0.2) : "deterministic";
            int k = indexOf(ids, c);
            assert k >= 0 : "mixed picks a base color";
            counts[k]++;
            if (k == i % 4) sameAsAlternating++;
        }
        for (int n : counts) {
            assert n > tips / 4 * 0.6 && n < tips / 4 * 1.4 : "well spread " + n;
        }
        assert sameAsAlternating < tips * 0.5 : "mixed is not just alternating";
    }

    private static void testGradient() {
        int[] ids = {14, 11};
        StarPalette p = palette(ids, new int[0], Distribution.GRADIENT, NONE);
        int red = Dyes.glow(14);
        int blue = Dyes.glow(11);
        assert p.color(0, TIPS, 0) == red;
        assert p.color(TIPS / 2, TIPS, 0) == blue : "halfway around is the second color";
        assert p.color(TIPS / 4, TIPS, 0) == Colors.blend(red, blue, 0.5);
        // Wraps smoothly: the last particle is close to the first color, not to the second.
        int last = p.color(TIPS - 1, TIPS, 0);
        assert distance(last, red) < distance(last, blue);
        assert distance(last, red) < 40;
        // Neighbours differ only slightly all the way round.
        for (int i = 0; i < TIPS; i++) {
            assert distance(p.color(i, TIPS, 0), p.color((i + 1) % TIPS, TIPS, 0)) < 60 : "smooth at " + i;
        }
    }

    private static void testSingleColor() {
        for (Distribution d : Distribution.values()) {
            StarPalette p = palette(new int[]{9}, new int[0], d, NONE);
            for (int i = 0; i < TIPS; i++) {
                assert p.color(i, TIPS, 0.5) == Dyes.glow(9);
            }
        }
    }

    private static void testFadeTiming() {
        StarPalette p = palette(new int[]{4}, new int[]{14}, Distribution.MIXED, NONE);
        int yellow = Dyes.glow(4);
        int red = Dyes.glow(14);
        assert p.color(0, TIPS, 0.0) == yellow;
        assert p.color(0, TIPS, 0.35) == yellow : "burst opens in base colors";
        int mid = p.color(0, TIPS, 0.675);
        assert mid != yellow && mid != red;
        assert p.color(0, TIPS, 1.0) == red;
        assert p.color(0, TIPS, 2.0) == red : "progress clamps";
        assert p.color(0, TIPS, -1.0) == yellow;
        // Monotone shift toward the fade color.
        double prev = distance(yellow, red) + 1;
        for (int s = 0; s <= 20; s++) {
            double d = distance(p.color(0, TIPS, s / 20.0), red);
            assert d <= prev + 1e-9 : "monotone at " + s;
            prev = d;
        }
    }

    private static void testFadeDistribution() {
        StarPalette p = palette(new int[]{0}, new int[]{14, 11}, Distribution.ALTERNATING, NONE);
        for (int i = 0; i < TIPS; i++) {
            assert p.color(i, TIPS, 1.0) == Dyes.glow(i % 2 == 0 ? 14 : 11);
        }
        StarPalette m = palette(new int[]{0}, new int[]{14, 11, 5}, Distribution.MIXED, NONE);
        int[] counts = new int[3];
        int[] fadeIds = {14, 11, 5};
        for (int i = 0; i < 300; i++) {
            int k = indexOf(fadeIds, m.color(i, 300, 1.0));
            assert k >= 0;
            counts[k]++;
        }
        for (int n : counts) assert n > 50 : "fades spread " + n;
    }

    private static void testTwinkle() {
        StarPalette plain = palette(new int[]{1}, new int[0], Distribution.MIXED, NONE);
        StarPalette tw = palette(new int[]{1}, new int[0], Distribution.MIXED, EnumSet.of(Modifier.TWINKLE));
        for (long tick = 0; tick < 50; tick++) {
            for (int i = 0; i < TIPS; i++) {
                assert plain.opacity(i, tick, 0.9) == 1.0;
                assert tw.opacity(i, tick, 0.2) == 1.0 : "no twinkle early";
                assert tw.opacity(i, tick, 0.5) == 1.0 : "twinkle eases in";
            }
        }
        long[] ticks = {0, 1, 7, 1000, Long.MAX_VALUE, Long.MIN_VALUE, -5};
        int visible = 0;
        int total = 0;
        boolean sawZero = false;
        for (long tick : ticks) {
            for (int i = 0; i < 1000; i++) {
                double o = tw.opacity(i, tick, 0.8);
                assert !Double.isNaN(o) && o >= 0 && o <= 1;
                assert o == tw.opacity(i, tick, 0.8) : "deterministic";
                if (o > 0.5) visible++;
                if (o == 0) sawZero = true;
                total++;
                double ramp = tw.opacity(i, tick, 0.55);
                assert ramp >= 0.5 - 1e-9 && ramp <= 1;
            }
        }
        assert sawZero;
        assert visible > total * 0.4 && visible < total * 0.6 : "about half visible " + visible + "/" + total;
        // A particle changes state over time.
        int changes = 0;
        for (long tick = 0; tick < 200; tick++) {
            if (tw.opacity(3, tick, 0.9) != tw.opacity(3, tick + 2, 0.9)) changes++;
        }
        assert changes > 40 : "flickers " + changes;
        assert tw.opacity(0, 0, Double.NaN) == 1.0;
    }

    private static void testTrailLayers() {
        StarPalette plain = palette(new int[]{1}, new int[0], Distribution.MIXED, NONE);
        StarPalette trail = palette(new int[]{1}, new int[0], Distribution.MIXED, EnumSet.of(Modifier.TRAIL));
        assert plain.trailLayers(9) == 9;
        assert plain.trailLayers(0) == 0;
        assert trail.trailLayers(9) == 12;
        assert trail.trailLayers(5) == 9;
        assert trail.trailLayers(100) == 12;
    }

    /** Position in {@code ids} of the dye whose glow color is {@code glow}, or -1. */
    private static int indexOf(int[] ids, int glow) {
        for (int i = 0; i < ids.length; i++) {
            if (Dyes.glow(ids[i]) == glow) return i;
        }
        return -1;
    }

    private static double distance(int a, int b) {
        int dr = ((a >> 16) & 255) - ((b >> 16) & 255);
        int dg = ((a >> 8) & 255) - ((b >> 8) & 255);
        int db = (a & 255) - (b & 255);
        return Math.sqrt(dr * dr + dg * dg + db * db);
    }

    private static void expectIae(Runnable r) {
        try {
            r.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("expected IllegalArgumentException");
    }
}
