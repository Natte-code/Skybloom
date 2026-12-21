import dev.skybloom.ParticleBudget;

public final class ParticleBudgetTest {
    private ParticleBudgetTest() {
    }

    public static void main(String[] args) {
        testDistanceBands();
        testRemainingBudget();
        testSimultaneousBursts();
        testInvalidInputs();
        System.out.println("ParticleBudgetTest: all tests passed");
    }

    private static void testDistanceBands() {
        equal(24, ParticleBudget.tips(24, 0.0, 100), "full detail");
        equal(24, ParticleBudget.tips(24, 64.0 * 64.0, 100), "full-detail boundary");
        equal(12, ParticleBudget.tips(24, Math.nextUp(64.0 * 64.0), 100), "half detail");
        equal(12, ParticleBudget.tips(24, 112.0 * 112.0, 100), "half-detail boundary");
        equal(6, ParticleBudget.tips(24, Math.nextUp(112.0 * 112.0), 100), "quarter detail");
        equal(6, ParticleBudget.tips(24, 160.0 * 160.0, 100), "quarter-detail boundary");
        equal(0, ParticleBudget.tips(24, Math.nextUp(160.0 * 160.0), 100), "beyond range");
        equal(5, ParticleBudget.tips(11, 112.0 * 112.0, 100), "half detail rounds down");
        equal(2, ParticleBudget.tips(11, 160.0 * 160.0, 100), "quarter detail rounds down");
    }

    private static void testRemainingBudget() {
        equal(3, ParticleBudget.tips(24, 0.0, 3), "remaining budget caps full detail");
        equal(3, ParticleBudget.tips(24, 112.0 * 112.0, 3), "remaining budget caps half detail");
        equal(0, ParticleBudget.tips(24, 0.0, 0), "zero remaining");
        equal(0, ParticleBudget.tips(0, 0.0, 10), "zero requested");
    }

    private static void testSimultaneousBursts() {
        int remaining = 20;
        int first = ParticleBudget.tips(12, 0.0, remaining);
        remaining -= first;
        int second = ParticleBudget.tips(12, 0.0, remaining);
        remaining -= second;
        int third = ParticleBudget.tips(12, 112.0 * 112.0, remaining);
        remaining -= third;

        equal(12, first, "first simultaneous burst");
        equal(8, second, "second simultaneous burst limited by shared budget");
        equal(0, third, "third simultaneous burst denied when budget is exhausted");
        equal(0, remaining, "shared budget never goes below zero");
    }

    private static void testInvalidInputs() {
        expectIllegalArgument(() -> ParticleBudget.tips(-1, 0.0, 1), "negative requested");
        expectIllegalArgument(() -> ParticleBudget.tips(1, -1.0, 1), "negative distance");
        expectIllegalArgument(() -> ParticleBudget.tips(1, Double.NaN, 1), "NaN distance");
        expectIllegalArgument(() -> ParticleBudget.tips(1, Double.POSITIVE_INFINITY, 1), "infinite distance");
        expectIllegalArgument(() -> ParticleBudget.tips(1, 0.0, -1), "negative remaining");
    }

    private static void equal(int expected, int actual, String label) {
        if (expected != actual) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }

    private static void expectIllegalArgument(Runnable action, String label) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError(label + ": expected IllegalArgumentException");
    }
}
