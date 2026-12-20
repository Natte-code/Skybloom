import dev.skybloom.*;
import java.util.ArrayList;

class ClientRendererTest {
    public static void main(String[] args) {
        testExistingRendering();
        testPartialClamping();
        testFairBurstBudget();
        testWillowColors();
        testNonFiniteCamera();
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
