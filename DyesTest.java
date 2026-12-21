import dev.skybloom.Dyes;

class DyesTest {
    public static void main(String[] args) {
        testVanillaValues();
        testNames();
        testInvalidIds();
        testGlow();
        System.out.println("DyesTest: all tests passed");
    }

    private static void testVanillaValues() {
        int[] expected = {
            0xF0F0F0, 0xEB8844, 0xC354CD, 0x6689D3, 0xDECF2A, 0x41CD34, 0xD88198, 0x434343,
            0xABABAB, 0x287697, 0x7B2FBE, 0x253192, 0x51301A, 0x3B511A, 0xB3312C, 0x1E1B1B,
        };
        assert Dyes.COUNT == 16;
        for (int i = 0; i < 16; i++) {
            assert Dyes.rgb(i) == expected[i] : "rgb " + i;
        }
    }

    private static void testNames() {
        assert Dyes.name(0).equals("white");
        assert Dyes.name(3).equals("light_blue");
        assert Dyes.name(8).equals("light_gray");
        assert Dyes.name(15).equals("black");
        for (int i = 0; i < 16; i++) {
            String n = Dyes.name(i);
            assert n.equals(n.toLowerCase()) && !n.isEmpty();
        }
    }

    private static void testInvalidIds() {
        for (int bad : new int[]{-1, 16, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            expectIae(() -> Dyes.rgb(bad));
            expectIae(() -> Dyes.glow(bad));
            expectIae(() -> Dyes.name(bad));
        }
    }

    private static void testGlow() {
        assert Dyes.glow(0) == 0xF0F0F0 : "white stays white";
        int black = Dyes.glow(15);
        assert black != 0x000000;
        assert luminance(black) > luminance(Dyes.rgb(15)) : "black glow is lifted";
        assert luminance(black) < 0.1 : "black glow stays dark: " + Integer.toHexString(black);
        for (int i = 0; i < 16; i++) {
            int rgb = Dyes.rgb(i);
            int glow = Dyes.glow(i);
            assert glow >= 0 && glow <= 0xFFFFFF;
            assert luminance(glow) >= luminance(rgb) - 1e-9 : "never darker " + Dyes.name(i);
            if (lightness(rgb) < 0.6) {
                assert luminance(glow) > luminance(rgb) : "dark dye brighter " + Dyes.name(i);
            }
            if (saturation(rgb) >= 0.15) {
                double dh = Math.abs(hue(glow) - hue(rgb));
                dh = Math.min(dh, 360 - dh);
                assert dh < 6 : "hue kept " + Dyes.name(i) + " " + dh;
                assert saturation(glow) >= saturation(rgb) : "saturation kept " + Dyes.name(i);
            }
        }
    }

    private static double lin(int c) {
        double s = c / 255.0;
        return s <= 0.04045 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }

    private static double luminance(int rgb) {
        return 0.2126 * lin((rgb >> 16) & 255) + 0.7152 * lin((rgb >> 8) & 255) + 0.0722 * lin(rgb & 255);
    }

    private static double[] rgbf(int rgb) {
        return new double[]{((rgb >> 16) & 255) / 255.0, ((rgb >> 8) & 255) / 255.0, (rgb & 255) / 255.0};
    }

    private static double lightness(int rgb) {
        double[] c = rgbf(rgb);
        return (Math.max(c[0], Math.max(c[1], c[2])) + Math.min(c[0], Math.min(c[1], c[2]))) / 2;
    }

    private static double saturation(int rgb) {
        double[] c = rgbf(rgb);
        double max = Math.max(c[0], Math.max(c[1], c[2]));
        double min = Math.min(c[0], Math.min(c[1], c[2]));
        double l = (max + min) / 2;
        return max == min ? 0 : (max - min) / (1 - Math.abs(2 * l - 1));
    }

    private static double hue(int rgb) {
        double[] c = rgbf(rgb);
        double max = Math.max(c[0], Math.max(c[1], c[2]));
        double min = Math.min(c[0], Math.min(c[1], c[2]));
        double d = max - min;
        double h;
        if (max == c[0]) h = ((c[1] - c[2]) / d) % 6;
        else if (max == c[1]) h = (c[2] - c[0]) / d + 2;
        else h = (c[0] - c[1]) / d + 4;
        h *= 60;
        return h < 0 ? h + 360 : h;
    }

    private static void expectIae(Runnable r) {
        try {
            r.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("expected IllegalArgumentException");
    }
}
