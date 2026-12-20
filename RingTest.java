import dev.skybloom.Ring;

class RingTest {
    static void reject(int i, int t) {
        try {
            Ring.tip(i, t);
            throw new AssertionError("Expected invalid input");
        } catch (IllegalArgumentException expected) {}
    }

    public static void main(String[] args) {
        reject(-1, 0);
        reject(32, 0);
        reject(0, -1);
        reject(0, 33);
        for (int t = 0; t <= 32; t++) {
            double radius = Ring.tip(0, t).x();
            assert t == 0 ? radius == 0 : radius > Ring.tip(0, t - 1).x();
            assert radius <= 7;
            for (int i = 0; i < 32; i++) {
                Ring a = Ring.tip(i, t);
                Ring b = Ring.tip((i + 16) % 32, t);
                Ring next = Ring.tip((i + 1) % 32, t);
                assert Math.abs(Math.hypot(a.x(), a.z()) - radius) < 1e-10;
                assert Math.hypot(a.x() + b.x(), a.z() + b.z()) < 1e-10;
                double chord = Math.hypot(next.x() - a.x(), next.z() - a.z());
                assert Math.abs(chord - 2 * radius * Math.sin(Math.PI / 32)) < 1e-10;
                assert a.y() == b.y();
                assert t <= 16 ? a.y() == 0 : a.y() < Ring.tip(i, t - 1).y();
            }
        }
        assert Ring.tip(0, 32).x() == 7;
    }
}
