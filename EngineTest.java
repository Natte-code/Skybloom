import dev.skybloom.*;
import java.util.*;

class EngineTest {
    public static void main(String[] args) {
        for (ParticleEngine e : ParticleEngine.values()) {
            ParticleEngine.Sink unexpected = (i,x,y,z) -> { throw new AssertionError(); };
            assert e.emit(-0.1, 1, unexpected) == 0;
            assert e.emit(e.ticks() + 0.1, 1, unexpected) == 0;
            assert e.emit(1, 0, unexpected) == 0;
            try {
                e.emit(Double.NaN, 1, unexpected);
                throw new AssertionError();
            } catch (IllegalArgumentException expected) {}
            for (int tick = 0; tick <= e.ticks(); tick++) {
                int t = tick;
                assert e.emit(t, Integer.MAX_VALUE, (i,x,y,z) -> {
                    double[] p = point(e, i, t);
                    assert x == p[0] && y == p[1] && z == p[2];
                }) == e.tips();
                if (t == e.ticks()) break;
                Set<Integer> ids = new HashSet<>();
                assert e.emit(t + .5, 7, (i,x,y,z) -> {
                    assert ids.add(i);
                    double[] a = point(e, i, t), b = point(e, i, t + 1);
                    double[] actual = {x, y, z};
                    for (int d = 0; d < 3; d++)
                        assert Math.abs(actual[d] - (a[d] + b[d]) * .5) < 1e-12;
                }) == 7;
                assert ids.size() == 7;
            }
        }
    }

    static double[] point(ParticleEngine e, int i, int t) {
        return switch (e) {
            case WILLOW -> {
                Willow p = Willow.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case PALM -> {
                Palm p = Palm.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case PEONY -> {
                Peony p = Peony.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case RING -> {
                Ring p = Ring.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case SPIRAL -> {
                Spiral p = Spiral.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case SATURN -> {
                Saturn p = Saturn.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case DOUBLE_RING -> {
                DoubleRing p = DoubleRing.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case HELIX -> {
                Helix p = Helix.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case COMET -> {
                Comet p = Comet.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case CROSSETTE -> {
                Crossette p = Crossette.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case STAR -> {
                StarShape p = StarShape.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case FLOWER -> {
                Flower p = Flower.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case RAIN -> {
                Rain p = Rain.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case SNOWFLAKE -> {
                Snowflake p = Snowflake.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case DANDELION -> {
                Dandelion p = Dandelion.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case HEART -> {
                Heart p = Heart.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case BROCADE -> {
                Brocade p = Brocade.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case JELLYFISH -> {
                Jellyfish p = Jellyfish.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case WATERFALL -> {
                Waterfall p = Waterfall.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case CHRYSANTHEMUM -> {
                Chrysanthemum p = Chrysanthemum.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case ECHO -> {
                Echo p = Echo.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case BUTTERFLY -> {
                Butterfly p = Butterfly.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case CROWN -> {
                Crown p = Crown.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case VORTEX -> {
                Vortex p = Vortex.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case CUBE -> {
                Figures.Point p = Figures.at(Figures.CUBE, i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case SPRUCE -> {
                Figures.Point p = Figures.at(Figures.SPRUCE, i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case MOON -> {
                Figures.Point p = Figures.at(Figures.MOON, i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case LIGHTNING -> {
                Figures.Point p = Figures.at(Figures.LIGHTNING, i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case DRAGON -> {
                Figures.Point p = Figures.at(Figures.DRAGON, i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case CLUSTER -> {
                Cluster p = Cluster.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case VOLCANO -> {
                Volcano p = Volcano.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
            case BEES -> {
                Bees p = Bees.tip(i, t);
                yield new double[]{p.x(), p.y(), p.z()};
            }
        };
    }
}
