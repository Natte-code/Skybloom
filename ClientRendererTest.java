import dev.skybloom.*;
import java.util.ArrayList;

class ClientRendererTest {
    public static void main(String[] args) {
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
}
