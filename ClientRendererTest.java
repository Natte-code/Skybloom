import dev.skybloom.*;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

class ClientRendererTest {
    public static void main(String[] args) {
        testExistingRendering();
        testPartialClamping();
        testFairBurstBudget();
        testWillowColors();
        testNonFiniteCamera();
        testPaletteColors();
        testMixedLegacyAndPalette();
        testPaletteBudget();
        testPaletteTrailLayers();
        testPaletteTwinkle();
        testPaletteNull();
        System.out.println("ClientRendererTest: all tests passed");
    }

    private static final Set<Modifier> NONE = EnumSet.noneOf(Modifier.class);

    private static void testPaletteColors() {
        StarPalette palette = new StarPalette(new int[]{14, 11}, new int[0], Distribution.ALTERNATING, NONE);
        ClientRenderer renderer = new ClientRenderer(1);
        assert renderer.launch(ParticleEngine.RING, palette, 0, 0, 0, 1);
        Set<Integer> seen = new HashSet<>();
        int rendered = renderer.render(3, 0, 0, 0, 0, 999, (x, y, z, rgb, opacity) -> {
            assert rgb == Dyes.glow(14) || rgb == Dyes.glow(11) : Integer.toHexString(rgb);
            assert opacity > 0 && opacity <= 1;
            seen.add(rgb);
        });
        assert rendered > 0;
        assert seen.size() == 2;

        // Willow keeps its legacy per-burst color only without a palette.
        ClientRenderer willow = new ClientRenderer(1);
        StarPalette white = new StarPalette(new int[]{0}, new int[0], Distribution.MIXED, NONE);
        assert willow.launch(ParticleEngine.WILLOW, white, 0, 0, 0, 10);
        assert willow.render(11, 0, 0, 0, 0, 24, (x, y, z, rgb, opacity) -> {
            assert rgb == Dyes.glow(0);
        }) > 0;
    }

    private static void testMixedLegacyAndPalette() {
        StarPalette white = new StarPalette(new int[]{0}, new int[0], Distribution.MIXED, NONE);
        ClientRenderer renderer = new ClientRenderer(3);
        assert renderer.launch(ParticleEngine.RING, 0, 0, 0, 1);
        assert renderer.launch(ParticleEngine.PALM, white, 0, 0, 0, 1);
        assert renderer.launch(ParticleEngine.RING, 0, 0, 0, 2);
        int[] legacy = {0};
        int[] paletted = {0};
        int rendered = renderer.render(4, 0.5, 0, 0, 0, 999, (x, y, z, rgb, opacity) -> {
            if (rgb == Dyes.glow(0)) {
                paletted[0]++;
            } else {
                assert rgb == 0x287eff || rgb == 0xffcc18 : Integer.toHexString(rgb);
                legacy[0]++;
            }
        });
        assert legacy[0] > 0 && paletted[0] > 0;
        assert rendered == legacy[0] + paletted[0];

        // With an ample budget the legacy bursts draw exactly what they draw without the palm.
        ClientRenderer alone = new ClientRenderer(2);
        assert alone.launch(ParticleEngine.RING, 0, 0, 0, 1);
        assert alone.launch(ParticleEngine.RING, 0, 0, 0, 2);
        int aloneCount = alone.render(4, 0.5, 0, 0, 0, 999, (x, y, z, rgb, opacity) -> {});
        assert aloneCount == legacy[0] : legacy[0] + " vs " + aloneCount;

        // Pruning keeps palettes aligned with their bursts.
        assert renderer.render(36, 0, 0, 0, 0, 999, (x, y, z, rgb, opacity) -> {
            assert rgb == Dyes.glow(0) : "only the palm is left";
        }) == 12 * 9;
        renderer.clear();
        assert renderer.render(37, 0, 0, 0, 0, 999, (x, y, z, rgb, opacity) -> {
            throw new AssertionError("cleared");
        }) == 0;
    }

    private static void testPaletteBudget() {
        StarPalette white = new StarPalette(new int[]{0}, new int[0], Distribution.MIXED, EnumSet.of(Modifier.TRAIL));
        ClientRenderer renderer = new ClientRenderer(2);
        assert renderer.launch(ParticleEngine.RING, 0, 0, 0, 1);
        assert renderer.launch(ParticleEngine.PALM, white, 1, 0, 0, 1);
        for (int limit : new int[]{0, 1, 7, 20, 100}) {
            int[] ring = {0};
            int[] palm = {0};
            int rendered = renderer.render(10, 0, 0, 0, 0, limit, (x, y, z, rgb, opacity) -> {
                if (rgb == Dyes.glow(0)) palm[0]++;
                else ring[0]++;
            });
            assert rendered <= limit;
            assert rendered == ring[0] + palm[0];
            if (limit >= 20) {
                assert rendered == limit;
                assert ring[0] > 0 && palm[0] > 0;
            }
        }
    }

    private static void testPaletteTrailLayers() {
        StarPalette plain = new StarPalette(new int[]{0}, new int[0], Distribution.MIXED, NONE);
        StarPalette trail = new StarPalette(new int[]{0}, new int[0], Distribution.MIXED, EnumSet.of(Modifier.TRAIL));
        assert renderPalm(plain, 999) == 12 * 9;
        assert renderPalm(trail, 999) == 12 * 12;

        ClientRenderer both = new ClientRenderer(2);
        assert both.launch(ParticleEngine.PALM, 0, 0, 0, 2);
        assert both.launch(ParticleEngine.PALM, trail, 0, 0, 0, 2);
        double[] minOpacity = {1};
        assert both.render(34, 0, 0, 0, 0, 999, (x, y, z, rgb, opacity) -> {
            minOpacity[0] = Math.min(minOpacity[0], opacity);
        }) == 12 * 9 + 12 * 12;
        assert minOpacity[0] > 0;
    }

    private static int renderPalm(StarPalette palette, int limit) {
        ClientRenderer renderer = new ClientRenderer(1);
        assert renderer.launch(ParticleEngine.PALM, palette, 0, 0, 0, 2);
        return renderer.render(34, 0, 0, 0, 0, limit, (x, y, z, rgb, opacity) -> {});
    }

    private static void testPaletteTwinkle() {
        StarPalette twinkle = new StarPalette(new int[]{0}, new int[0], Distribution.MIXED, EnumSet.of(Modifier.TWINKLE));
        ClientRenderer renderer = new ClientRenderer(1);
        assert renderer.launch(ParticleEngine.PEONY, twinkle, 0, 0, 0, 0);
        int[] hidden = {0};
        int[] shown = {0};
        int rendered = renderer.render(30, 0, 0, 0, 0, 64, (x, y, z, rgb, opacity) -> {
            assert opacity >= 0 && opacity <= 1 && !Double.isNaN(opacity);
            if (opacity == 0) hidden[0]++;
            else shown[0]++;
        });
        assert rendered == 64;
        assert hidden[0] > 10 && shown[0] > 10 : hidden[0] + "/" + shown[0];
        int early = renderer.render(2, 0, 0, 0, 0, 64, (x, y, z, rgb, opacity) -> {
            assert opacity > 0 : "no twinkle early";
        });
        assert early > 0;
    }

    private static void testPaletteNull() {
        ClientRenderer renderer = new ClientRenderer(1);
        try {
            renderer.launch(ParticleEngine.RING, null, 0, 0, 0, 1);
            throw new AssertionError("null palette accepted");
        } catch (IllegalArgumentException expected) {
        }
        assert renderer.launch(ParticleEngine.RING, 0, 0, 0, 1) : "a rejected launch uses no capacity";
    }

    private static void testNonFiniteCamera() {
        ClientRenderer renderer = new ClientRenderer(1);
        assert renderer.launch(ParticleEngine.RING, 0, 0, 0, 1);
        ClientRenderer.Sink fail = (x, y, z, rgb, opacity) -> { throw new AssertionError("drew a point"); };
        double[] bad = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 1e200, -1e200};
        for (double v : bad) {
            assert renderer.render(2, 0.5, v, 0, 0, 999, fail) == 0;
            assert renderer.render(2, 0.5, 0, v, 0, 999, fail) == 0;
            assert renderer.render(2, 0.5, 0, 0, v, 999, fail) == 0;
        }
        // A bad frame must leave the renderer usable for the next good one.
        assert renderer.render(2, 0.5, 0, 0, 0, 999, (x, y, z, rgb, opacity) -> {}) > 0;
    }

    private static void testExistingRendering() {
        ClientRenderer r = new ClientRenderer(2);
        var dots = new ArrayList<Double>();
        ClientRenderer.Sink draw = (x,y,z,color,alpha) -> {
            assert Double.isFinite(x+y+z) && alpha > 0 && alpha <= 1;
            dots.add(x);
        };
        assert r.launch(ParticleEngine.RING, 1,0,0,1);
        assert r.launch(ParticleEngine.PALM, 2,0,0,2);
        assert !r.launch(ParticleEngine.PEONY,0,0,0,3);
        assert r.render(0,0,0,0,0,100,draw) == 0;
        assert r.render(1,.25,0,0,0,100,draw) == 32;
        assert Math.abs(dots.getFirst()-1-Ring.tip(0,1).x()*.25)<1e-10;
        assert r.render(7,0,0,0,0,55,draw) == 55;
        assert dots.size() == 87;
        assert r.render(8,0,0,0,100,999,draw) == 0;
        assert r.render(34,0,0,0,0,999,draw) == 12*9;
        assert r.render(47,0,0,0,0,999,draw) == 0;
        assert r.launch(ParticleEngine.WILLOW,0,0,0,48);
        r.clear();
        assert r.render(49,.5,0,0,0,999,draw) == 0;
    }

    private static void testPartialClamping() {
        assert firstX(Double.NaN) == firstX(0.0);
        assert firstX(-0.5) == firstX(0.0);
        assert firstX(Double.NEGATIVE_INFINITY) == firstX(0.0);
        assert firstX(1.5) == firstX(Math.nextDown(1.0));
        assert firstX(Double.POSITIVE_INFINITY) == firstX(Math.nextDown(1.0));
    }

    private static double firstX(double partial) {
        ClientRenderer renderer = new ClientRenderer(1);
        assert renderer.launch(ParticleEngine.RING, 1, 0, 0, 1);
        double[] first = {Double.NaN};
        boolean[] captured = {false};
        int rendered = renderer.render(1, partial, 0, 0, 0, 32, (x, y, z, rgb, opacity) -> {
            if (!captured[0]) {
                first[0] = x;
                captured[0] = true;
            }
        });
        assert rendered > 0;
        assert captured[0];
        return first[0];
    }

    private static void testFairBurstBudget() {
        ClientRenderer renderer = new ClientRenderer(2);
        assert renderer.launch(ParticleEngine.RING, 0, 0, 0, 1);
        assert renderer.launch(ParticleEngine.PALM, 1, 0, 0, 1);
        int[] ringTips = {0};
        int[] palmTips = {0};
        int rendered = renderer.render(1, 0, 0, 0, 0, 20, (x, y, z, rgb, opacity) -> {
            if (rgb == 0x287eff || rgb == 0xffcc18) {
                ringTips[0]++;
            } else {
                palmTips[0]++;
            }
        });

        assert rendered == 20;
        assert ringTips[0] > 0;
        assert palmTips[0] > 0;
        assert ringTips[0] + palmTips[0] == 20;
    }

    private static void testWillowColors() {
        ClientRenderer renderer = new ClientRenderer(1);
        assert renderer.launch(ParticleEngine.WILLOW, 0, 0, 0, 10);
        int[] firstColor = {-1};
        ClientRenderer.Sink capture = (x, y, z, rgb, opacity) -> {
            if (firstColor[0] == -1) {
                firstColor[0] = rgb;
            }
        };

        assert renderer.render(11, 0, 0, 0, 0, 24, capture) > 0;
        assert firstColor[0] == 0xffe464;
        firstColor[0] = -1;
        assert renderer.render(56, 0, 0, 0, 0, 24, capture) > 0;
        assert firstColor[0] == 0xff470a;
    }
}
