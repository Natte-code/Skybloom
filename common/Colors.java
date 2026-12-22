package dev.skybloom;

public final class Colors {
    private Colors() {
    }

    public static int blend(int from, int to, double t) {
        requireColor(from);
        requireColor(to);
        requireFinite(t);

        if (t <= 0.0) {
            return from;
        }
        if (t >= 1.0) {
            return to;
        }

        int red = blendChannel((from >>> 16) & 0xFF, (to >>> 16) & 0xFF, t);
        int green = blendChannel((from >>> 8) & 0xFF, (to >>> 8) & 0xFF, t);
        int blue = blendChannel(from & 0xFF, to & 0xFF, t);
        return (red << 16) | (green << 8) | blue;
    }

    public static int gradient(int[] palette, double t) {
        requirePalette(palette);
        requireFinite(t);

        if (palette.length == 1 || t <= 0.0) {
            return palette[0];
        }
        if (t >= 1.0) {
            return palette[palette.length - 1];
        }

        double position = t * (palette.length - 1);
        int lower = (int) position;
        return blend(palette[lower], palette[lower + 1], position - lower);
    }

    public static int alternating(int[] palette, int index) {
        requirePalette(palette);
        if (index < 0) {
            throw new IllegalArgumentException("index must not be negative");
        }
        return palette[index % palette.length];
    }

    private static int blendChannel(int from, int to, double t) {
        double linearFrom = LINEAR[from];
        double linearTo = LINEAR[to];
        double linear = linearFrom + (linearTo - linearFrom) * t;
        return (int) Math.round(toSrgb(linear) * 255.0);
    }

    /** {@link #toLinear} of every channel value; blending is done for each spark. */
    private static final double[] LINEAR = new double[256];
    static {
        for (int i = 0; i < LINEAR.length; i++) LINEAR[i] = toLinear(i / 255.0);
    }

    private static double toLinear(double srgb) {
        if (srgb <= 0.04045) {
            return srgb / 12.92;
        }
        return Math.pow((srgb + 0.055) / 1.055, 2.4);
    }

    private static double toSrgb(double linear) {
        if (linear <= 0.0031308) {
            return linear * 12.92;
        }
        return 1.055 * Math.pow(linear, 1.0 / 2.4) - 0.055;
    }

    private static void requireColor(int color) {
        if (color < 0 || color > 0xFFFFFF) {
            throw new IllegalArgumentException("color must be packed 0xRRGGBB");
        }
    }

    private static void requireFinite(double t) {
        if (!Double.isFinite(t)) {
            throw new IllegalArgumentException("t must be finite");
        }
    }

    private static void requirePalette(int[] palette) {
        if (palette == null || palette.length == 0) {
            throw new IllegalArgumentException("palette must not be null or empty");
        }
        for (int color : palette) {
            requireColor(color);
        }
    }
}
