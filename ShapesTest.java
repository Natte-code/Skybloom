import dev.skybloom.LaunchEvent;
import dev.skybloom.ParticleEngine;
import dev.skybloom.Shapes;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Standalone tests for the shape table (no dependencies). Explicit checks, no {@code assert};
 * exits 1 on any failure.
 */
public final class ShapesTest {
    private interface Body { void run() throws Exception; }

    private static final List<String> FAILED = new ArrayList<>();
    private static int executed;

    /** The ids and names are part of saves, recipes and the network format: never change them. */
    private static final String[] STABLE_KEYS = {
        "willow", "ring", "palm", "peony", "spiral", "saturn", "double_ring", "helix",
        "comet", "crossette", "star", "flower", "rain", "snowflake", "dandelion", "heart",
        "brocade", "jellyfish", "waterfall", "chrysanthemum", "echo", "butterfly", "crown", "vortex",
        "cube", "spruce", "moon", "lightning", "dragon", "cluster", "volcano", "bees",
    };

    private static void test(String name, Body body) {
        executed++;
        try {
            body.run();
            System.out.println("PASS  " + name);
        } catch (Throwable t) {
            FAILED.add(name);
            System.out.println("FAIL  " + name + "\n      " + t);
            if (!(t instanceof AssertionError)) {
                t.printStackTrace(System.out);
            }
        }
    }

    private static void require(boolean ok, String message) {
        if (!ok) {
            throw new AssertionError(message);
        }
    }

    private static void rejects(String what, Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            return;
        } catch (Throwable t) {
            throw new AssertionError(what + ": expected IllegalArgumentException but got " + t);
        }
        throw new AssertionError(what + ": expected IllegalArgumentException but nothing was thrown");
    }

    public static void main(String[] args) {
        test("ids are fixed", ShapesTest::ids);
        test("keys are stable, unique and lowercase snake case", ShapesTest::keys);
        test("known ids are exactly 0..31", ShapesTest::known);
        test("drawable ids have an engine, the rest throw", ShapesTest::drawable);
        test("the four original shapes keep their engines", ShapesTest::originalEngines);

        System.out.println();
        if (FAILED.isEmpty()) {
            System.out.println("All " + executed + " tests passed.");
        } else {
            System.out.println(FAILED.size() + " of " + executed + " tests FAILED: " + FAILED);
            System.exit(1);
        }
    }

    private static void ids() {
        int[] ids = {Shapes.WILLOW, Shapes.RING, Shapes.PALM, Shapes.PEONY, Shapes.SPIRAL, Shapes.SATURN,
            Shapes.DOUBLE_RING, Shapes.HELIX, Shapes.COMET, Shapes.CROSSETTE, Shapes.STAR, Shapes.FLOWER,
            Shapes.RAIN, Shapes.SNOWFLAKE, Shapes.DANDELION, Shapes.HEART, Shapes.BROCADE, Shapes.JELLYFISH, Shapes.WATERFALL, Shapes.CHRYSANTHEMUM, Shapes.ECHO, Shapes.BUTTERFLY, Shapes.CROWN, Shapes.VORTEX,
            Shapes.CUBE, Shapes.SPRUCE, Shapes.MOON, Shapes.LIGHTNING, Shapes.DRAGON, Shapes.CLUSTER, Shapes.VOLCANO, Shapes.BEES};
        require(Shapes.COUNT == 32 && ids.length == Shapes.COUNT, "32 shapes");
        for (int i = 0; i < ids.length; i++) {
            require(ids[i] == i, "constant number " + i + " is " + ids[i]);
        }
        require(LaunchEvent.WILLOW == Shapes.WILLOW && LaunchEvent.RING == Shapes.RING
            && LaunchEvent.PALM == Shapes.PALM && LaunchEvent.PEONY == Shapes.PEONY, "LaunchEvent aliases");
    }

    private static void keys() {
        Set<String> seen = new HashSet<>();
        for (int id = 0; id < Shapes.COUNT; id++) {
            String key = Shapes.key(id);
            require(key.equals(STABLE_KEYS[id]), "key of " + id + " is " + key);
            require(key.matches("[a-z]+(_[a-z]+)*"), "snake case: " + key);
            require(seen.add(key), "duplicate key " + key);
        }
        for (int bad : new int[] {-1, Shapes.COUNT, 255, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            rejects("key " + bad, () -> Shapes.key(bad));
        }
    }

    private static void known() {
        for (int id = 0; id < Shapes.COUNT; id++) {
            require(Shapes.isKnown(id), "known " + id);
        }
        for (int bad : new int[] {-1, Shapes.COUNT, 255, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            require(!Shapes.isKnown(bad), "unknown " + bad);
            require(!Shapes.isDrawable(bad), "not drawable " + bad);
            rejects("engine " + bad, () -> Shapes.engine(bad));
        }
    }

    private static void drawable() {
        int drawable = 0;
        Set<ParticleEngine> engines = new HashSet<>();
        for (int id = 0; id < Shapes.COUNT; id++) {
            int shape = id;
            if (Shapes.isDrawable(id)) {
                drawable++;
                ParticleEngine engine = Shapes.engine(id);
                require(engine != null && engines.add(engine), "engine of " + id + " is distinct");
                require(engine.name().equalsIgnoreCase(Shapes.key(id)), "engine name matches key " + Shapes.key(id));
                new LaunchEvent(id, 0, 0, 0, 0, 0); // drawable shapes can be launched
            } else {
                rejects("engine of undrawable " + id, () -> Shapes.engine(shape));
                rejects("launch of undrawable " + id, () -> new LaunchEvent(shape, 0, 0, 0, 0, 0));
            }
        }
        // Every engine is reachable from exactly one id.
        require(engines.size() == ParticleEngine.values().length,
            drawable + " drawable ids for " + ParticleEngine.values().length + " engines");
        for (int id = 0; id <= Shapes.PEONY; id++) {
            require(Shapes.isDrawable(id), "original shape " + id + " stays drawable");
        }
    }

    private static void originalEngines() {
        require(Shapes.engine(Shapes.WILLOW) == ParticleEngine.WILLOW, "willow");
        require(Shapes.engine(Shapes.RING) == ParticleEngine.RING, "ring");
        require(Shapes.engine(Shapes.PALM) == ParticleEngine.PALM, "palm");
        require(Shapes.engine(Shapes.PEONY) == ParticleEngine.PEONY, "peony");
    }

    private ShapesTest() {
    }
}
