import dev.skybloom.Colors;

public final class ColorsTest {
    private ColorsTest() {
    }

    public static void main(String[] args) {
        testBlend();
        testGradient();
        testAlternating();
        testInvalidInputs();
        System.out.println("ColorsTest: all tests passed");
    }

    private static void testBlend() {
        equal(0x123456, Colors.blend(0x123456, 0xABCDEF, 0.0), "blend start endpoint");
        equal(0xABCDEF, Colors.blend(0x123456, 0xABCDEF, 1.0), "blend end endpoint");
        equal(0x123456, Colors.blend(0x123456, 0xABCDEF, -2.0), "blend lower clamp");
        equal(0xABCDEF, Colors.blend(0x123456, 0xABCDEF, 2.0), "blend upper clamp");
        equal(0xBCBCBC, Colors.blend(0x000000, 0xFFFFFF, 0.5), "gamma-correct midpoint");
        equal(0x808080, Colors.blend(0x808080, 0x808080, 0.5), "identical colors");
    }

    private static void testGradient() {
        int[] palette = {0x000000, 0xFFFFFF, 0xFF0000};
        equal(0x000000, Colors.gradient(palette, 0.0), "gradient start endpoint");
        equal(0xFF0000, Colors.gradient(palette, 1.0), "gradient end endpoint");
        equal(0xBCBCBC, Colors.gradient(palette, 0.25), "gradient first interval midpoint");
        equal(0xFFFFFF, Colors.gradient(palette, 0.5), "gradient middle stop");
        equal(0xFFFFFF, Colors.gradient(palette, 0.5 - 1.0e-12), "gradient near middle stop");
        equal(0xFF0000, Colors.gradient(palette, 2.0), "gradient upper clamp");
        equal(0x123456, Colors.gradient(new int[]{0x123456}, 0.7), "single-stop gradient");
    }

    private static void testAlternating() {
        int[] palette = {0x112233, 0x445566, 0x778899};
        equal(0x112233, Colors.alternating(palette, 0), "alternating first");
        equal(0x445566, Colors.alternating(palette, 1), "alternating second");
        equal(0x778899, Colors.alternating(palette, 2), "alternating third");
        equal(0x112233, Colors.alternating(palette, 3), "alternating wraps");
        equal(0x778899, Colors.alternating(palette, 5), "alternating wraps multiple times");
    }

    private static void testInvalidInputs() {
        expectIllegalArgument(() -> Colors.blend(-1, 0, 0.5), "negative from color");
        expectIllegalArgument(() -> Colors.blend(0, 0x1000000, 0.5), "oversized to color");
        expectIllegalArgument(() -> Colors.blend(0, 0, Double.NaN), "NaN blend t");
        expectIllegalArgument(() -> Colors.blend(0, 0, Double.POSITIVE_INFINITY), "infinite blend t");
        expectIllegalArgument(() -> Colors.gradient(null, 0.5), "null gradient palette");
        expectIllegalArgument(() -> Colors.gradient(new int[0], 0.5), "empty gradient palette");
        expectIllegalArgument(() -> Colors.gradient(new int[]{0, -1}, 0.0), "invalid unused gradient stop");
        expectIllegalArgument(() -> Colors.gradient(new int[]{0}, Double.NEGATIVE_INFINITY), "infinite gradient t");
        expectIllegalArgument(() -> Colors.alternating(null, 0), "null alternating palette");
        expectIllegalArgument(() -> Colors.alternating(new int[0], 0), "empty alternating palette");
        expectIllegalArgument(() -> Colors.alternating(new int[]{0, 0x1000000}, 0), "invalid unused alternating color");
        expectIllegalArgument(() -> Colors.alternating(new int[]{0}, -1), "negative alternating index");
    }

    private static void equal(int expected, int actual, String label) {
        if (expected != actual) {
            throw new AssertionError(label + ": expected 0x" + Integer.toHexString(expected)
                    + ", got 0x" + Integer.toHexString(actual));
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
