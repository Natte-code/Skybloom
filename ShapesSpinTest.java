import dev.skybloom.*;

public class ShapesSpinTest {
    record P(double x, double y, double z) {
        double radius() { return StrictMath.sqrt(x*x + y*y + z*z); }
        double forward() { return .8*x + .6*y; }
        P minus(P p) { return new P(x-p.x, y-p.y, z-p.z); }
        double dot(P p) { return x*p.x + y*p.y + z*p.z; }
    }

    interface Shape { P at(int i, int t); }

    static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    static boolean near(double a, double b) {
        return StrictMath.abs(a-b) < 1e-10;
    }

    static void invalid(Shape shape, int i, int t, int bad) {
        try {
            shape.at(i, t);
            throw new AssertionError("Accepted " + i + ", " + t);
        } catch (IllegalArgumentException e) {
            check(e.getMessage().contains(Integer.toString(bad)), "Missing invalid value " + bad);
        }
    }

    static void contract(String name, int n, int ticks, Shape shape) {
        check(n >= 8 && n <= 64 && ticks >= 20 && ticks <= 60, name + " limits");
        invalid(shape, -1, 0, -1);
        invalid(shape, n, 0, n);
        invalid(shape, 0, -1, -1);
        invalid(shape, 0, ticks+1, ticks+1);
        for (int i = 0; i < n; i++) {
            for (int t = 0; t <= ticks; t++) {
                P p = shape.at(i,t);
                String where = name + " index " + i + " tick " + t;
                check(p.radius() <= (t == 0 ? .5 : 12), where + " bounds or nonfinite");
                for (double v : new double[]{p.x, p.y, p.z}) {
                    check(Double.doubleToRawLongBits(v) != Long.MIN_VALUE, where + " negative zero");
                }
                check(p.equals(shape.at(i,t)), where + " repeatability");
            }
        }
        System.out.println(name + " contract OK (" + n*(ticks+1) + " positions)");
    }

    static P spiral(int i, int t) {
        var p = Spiral.tip(i,t);
        return new P(p.x(), p.y(), p.z());
    }

    static P saturn(int i, int t) {
        var p = Saturn.tip(i,t);
        return new P(p.x(), p.y(), p.z());
    }

    static P doublering(int i, int t) {
        var p = DoubleRing.tip(i,t);
        return new P(p.x(), p.y(), p.z());
    }

    static P helix(int i, int t) {
        var p = Helix.tip(i,t);
        return new P(p.x(), p.y(), p.z());
    }

    static P comet(int i, int t) {
        var p = Comet.tip(i,t);
        return new P(p.x(), p.y(), p.z());
    }

    static P crossette(int i, int t) {
        var p = Crossette.tip(i,t);
        return new P(p.x(), p.y(), p.z());
    }

    public static void main(String[] args) {
        contract("Spiral", Spiral.TIPS, Spiral.TICKS, ShapesSpinTest::spiral);
        contract("Saturn", Saturn.TIPS, Saturn.TICKS, ShapesSpinTest::saturn);
        contract("DoubleRing", DoubleRing.TIPS, DoubleRing.TICKS, ShapesSpinTest::doublering);
        contract("Helix", Helix.TIPS, Helix.TICKS, ShapesSpinTest::helix);
        contract("Comet", Comet.TIPS, Comet.TICKS, ShapesSpinTest::comet);
        contract("Crossette", Crossette.TIPS, Crossette.TICKS, ShapesSpinTest::crossette);

        for (int i = 0; i < Spiral.TIPS; i++) {
            P p = spiral(i,36);
            if (i >= 3) {
                P q = spiral(i-3,36);
                check(p.radius() > q.radius() && q.x*p.y > q.y*p.x, "outward curl");
            }
            if (i % 3 == 0) {
                P q = spiral(i+1,36), r = spiral(i+2,36);
                check(near(p.radius(), q.radius()) && near(p.radius(), r.radius())
                    && near(p.x+q.x+r.x,0) && near(p.y+q.y+r.y,0), "three arms");
            }
        }
        System.out.println("Spiral OK: three balanced arms curl outward");

        for (int i = 0; i < Saturn.TIPS; i++) {
            P p = saturn(i,40);
            if (i < 24) {
                check(near(p.radius(), saturn(0,40).radius()) && p.radius() < 4, "core");
            } else {
                check(near(.8*p.y,.6*p.z) && near(p.radius(), saturn(24,40).radius())
                    && p.radius() > 8, "tilted ring");
            }
        }
        check(saturn(0,40).y > 3 && saturn(23,40).y < -3, "core poles");
        System.out.println("Saturn OK: spherical core and separate tilted ring");

        for (int i = 0; i < 28; i++) {
            P a = doublering(i,38), b = doublering(i+28,38);
            check(near(a.y,a.z) && near(b.y,-b.z) && a.radius() > b.radius()+2
                && near(a.radius(),doublering(0,38).radius())
                && near(b.radius(),doublering(28,38).radius()), "ring planes and sizes");
        }
        System.out.println("Double Ring OK: unequal radii and opposite tilts");

        for (int i = 0; i < 24; i++) {
            P a = helix(i,36), b = helix(i+24,36), c = helix(i,37);
            check(near(a.x,-b.x) && near(a.z,-b.z) && near(a.y,b.y), "paired strands");
            check(a.x*c.z > a.z*c.x && c.y > a.y, "rising rotation");
            if (i > 0) {
                P prev = helix(i-1,36);
                check(prev.y < a.y && prev.x*a.z > prev.z*a.x, "twist with height");
            }
        }
        System.out.println("Helix OK: two opposing strands twist and rise");

        // Tip zero tracks the centre of the moving head.
        for (int t = (2 * Comet.TICKS + 2) / 3; t <= Comet.TICKS; t++) {
            P head = comet(0,t);
            int clustered = 0;
            double longest = 0;
            for (int i = 0; i < Comet.TIPS; i++) {
                P offset = comet(i,t).minus(head);
                if (offset.radius() <= 1.5) clustered++;
                longest = StrictMath.max(longest, -offset.forward());
            }
            check(2 * clustered >= Comet.TIPS, "sparse Comet head at tick " + t);
            check(longest >= 8, "short Comet tail at tick " + t);
            double speed = head.forward() - comet(0,t-1).forward();
            check(speed > 0 && speed < comet(0,t-1).forward() - comet(0,t-2).forward(),
                "Comet must move forward and slow at tick " + t);
        }
        System.out.println("Comet OK: at least half within 1.5 blocks, tail >= 8 blocks, slowing head");

        for (int i = 0; i < 8; i++) {
            for (int arm = 1; arm < 4; arm++) {
                check(crossette(i,16).equals(crossette(i+8*arm,16)), "early split");
            }
            P a = crossette(i,40), b = crossette(i+8,40);
            P c = crossette(i+16,40), d = crossette(i+24,40);
            P u = a.minus(c), v = b.minus(d);
            check(near(u.dot(v),0) && near(u.radius(),v.radius()) && u.radius() > 5
                && a.minus(b).minus(d.minus(c)).radius() < 1e-10, "cross axes and centre");
        }
        System.out.println("Crossette OK: eight stars split into perpendicular crosses");
    }
}
