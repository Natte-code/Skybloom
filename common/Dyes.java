package dev.skybloom;

/**
 * The 16 vanilla dye colors, indexed by Minecraft's {@code DyeColor} id (0 white .. 15 black).
 *
 * <p>{@link #rgb(int)} is the exact vanilla firework color, used anywhere the game shows a dye as
 * an item color. {@link #glow(int)} is a brighter display color for glowing particles at night,
 * where the vanilla values look dull; the renderer uses it.
 *
 * <p>Glow formula, in HSL with hue kept unchanged:
 * <ul>
 *   <li>Chromatic dyes (HSL saturation &gt;= 0.15): {@code S' = S + (1 - S) * 0.4} and
 *       {@code L' = max(L + 0.03, 0.36 + 0.50 * L)}. The small minimum lift keeps light dyes
 *       such as pink from losing luminance when their saturation rises.</li>
 *   <li>Near-gray dyes (white, light gray, gray, black): {@code S' = S} and
 *       {@code L' = max(L, 0.20 + 0.50 * L)}, so black lifts to a visible dark gray and white
 *       stays exactly white.</li>
 * </ul>
 * Lightness never drops, so a glow color is never darker than its vanilla color.
 */
public final class Dyes {
    public static final int COUNT = 16;

    private static final int[] RGB = {
        0xF0F0F0, 0xEB8844, 0xC354CD, 0x6689D3,
        0xDECF2A, 0x41CD34, 0xD88198, 0x434343,
        0xABABAB, 0x287697, 0x7B2FBE, 0x253192,
        0x51301A, 0x3B511A, 0xB3312C, 0x1E1B1B,
    };

    private static final String[] NAMES = {
        "white", "orange", "magenta", "light_blue",
        "yellow", "lime", "pink", "gray",
        "light_gray", "cyan", "purple", "blue",
        "brown", "green", "red", "black",
    };

    private static final double CHROMATIC_SATURATION = 0.15;

    private static final int[] GLOW = new int[COUNT];

    static {
        for (int i = 0; i < COUNT; i++) {
            GLOW[i] = brighten(RGB[i]);
        }
    }

    private Dyes() {
    }

    /** Exact vanilla firework color as packed {@code 0xRRGGBB}. */
    public static int rgb(int id) {
        return RGB[check(id)];
    }

    /** Brighter display color for glowing particles; see the class comment for the formula. */
    public static int glow(int id) {
        return GLOW[check(id)];
    }

    /** Lowercase vanilla name, e.g. {@code "light_blue"}. */
    /** The average glow of these dyes, e.g. to tint a star item. */
    public static int mix(java.util.List<Integer> ids) {
        int r = 0, g = 0, b = 0;
        for (int id : ids) {
            int c = glow(id);
            r += c >> 16 & 255;
            g += c >> 8 & 255;
            b += c & 255;
        }
        int n = Math.max(1, ids.size());
        return r / n << 16 | g / n << 8 | b / n;
    }

    public static String name(int id) {
        return NAMES[check(id)];
    }

    private static int check(int id) {
        if (id < 0 || id >= COUNT) {
            throw new IllegalArgumentException("dye id must be 0..15, got " + id);
        }
        return id;
    }

    private static int brighten(int rgb) {
        double r = ((rgb >>> 16) & 0xFF) / 255.0;
        double g = ((rgb >>> 8) & 0xFF) / 255.0;
        double b = (rgb & 0xFF) / 255.0;
        double max = Math.max(r, Math.max(g, b));
        double min = Math.min(r, Math.min(g, b));
        double l = (max + min) / 2.0;
        double d = max - min;
        double s = d == 0.0 ? 0.0 : d / (1.0 - Math.abs(2.0 * l - 1.0));
        double h;
        if (d == 0.0) {
            h = 0.0;
        } else if (max == r) {
            h = ((g - b) / d) % 6.0;
        } else if (max == g) {
            h = (b - r) / d + 2.0;
        } else {
            h = (r - g) / d + 4.0;
        }
        if (h < 0.0) {
            h += 6.0;
        }

        double s2;
        double l2;
        if (s >= CHROMATIC_SATURATION) {
            s2 = s + (1.0 - s) * 0.4;
            l2 = Math.min(1.0, Math.max(l + 0.03, 0.36 + 0.50 * l));
        } else {
            s2 = s;
            l2 = Math.max(l, 0.20 + 0.50 * l);
        }
        if (l2 == l && s2 == s) {
            return rgb;
        }

        double c = (1.0 - Math.abs(2.0 * l2 - 1.0)) * s2;
        double x = c * (1.0 - Math.abs(h % 2.0 - 1.0));
        double m = l2 - c / 2.0;
        double r1;
        double g1;
        double b1;
        int sector = (int) h;
        switch (sector) {
            case 0 -> { r1 = c; g1 = x; b1 = 0; }
            case 1 -> { r1 = x; g1 = c; b1 = 0; }
            case 2 -> { r1 = 0; g1 = c; b1 = x; }
            case 3 -> { r1 = 0; g1 = x; b1 = c; }
            case 4 -> { r1 = x; g1 = 0; b1 = c; }
            default -> { r1 = c; g1 = 0; b1 = x; }
        }
        return (channel(r1 + m) << 16) | (channel(g1 + m) << 8) | channel(b1 + m);
    }

    private static int channel(double v) {
        return (int) Math.round(Math.max(0.0, Math.min(1.0, v)) * 255.0);
    }
}
