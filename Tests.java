import dev.skybloom.Willow;

class Tests {
    public static void main(String[] args) {
        for (int i = 0; i < Willow.BRANCHES; i++) {
            double previous = 0;
            for (int tick = 0; tick <= Willow.TICKS; tick++) {
                var point = Willow.tip(i, tick);
                double radius = Math.hypot(point.x(), point.z());
                assert radius >= previous && radius <= 8;
                assert Double.isFinite(point.y());
                previous = radius;
            }
            assert Willow.tip(i, 0).y() == 0;
            assert Willow.tip(i, 10).y() > 0;
            assert Willow.tip(i, Willow.TICKS).y() < 0;
        }
    }
}
