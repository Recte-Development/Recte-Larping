package cc.recte.theme;

/** ARGB color math. Channel results truncate toward zero, as the reference GUI's helpers do. */
public final class Colors {
    private Colors() {
    }

    public static int alpha(int argb) {
        return argb >>> 24;
    }

    /** Replaces the alpha; {@code alpha} is clamped to [0, 1]. */
    public static int withAlpha(int argb, double alpha) {
        return argb & 0xFFFFFF | (int) (clamp01(alpha) * 255.0) << 24;
    }

    public static int multiplyAlpha(int argb, double factor) {
        return withAlpha(argb, alpha(argb) / 255.0 * factor);
    }

    /** Per-channel blend including alpha; {@code t} is clamped to [0, 1]. */
    public static int lerp(int from, int to, double t) {
        t = clamp01(t);
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            result |= (int) ((from >>> shift & 0xFF) * (1.0 - t) + (to >>> shift & 0xFF) * t) << shift;
        }
        return result;
    }

    /** Opaque grey with every channel at {@code level} (0..255). */
    public static int grey(int level) {
        return 0xFF000000 | level * 0x010101;
    }

    /** Opaque color from hue (any real, wraps), saturation and brightness in [0, 1]. */
    public static int hsb(float hue, float saturation, float brightness) {
        int red;
        int green;
        int blue;
        if (saturation == 0f) {
            red = green = blue = channel(brightness);
        } else {
            float sector = (hue - (float) Math.floor(hue)) * 6f;
            float fraction = sector - (float) Math.floor(sector);
            float p = brightness * (1f - saturation);
            float q = brightness * (1f - saturation * fraction);
            float t = brightness * (1f - saturation * (1f - fraction));
            switch ((int) sector) {
                case 0:
                    red = channel(brightness);
                    green = channel(t);
                    blue = channel(p);
                    break;
                case 1:
                    red = channel(q);
                    green = channel(brightness);
                    blue = channel(p);
                    break;
                case 2:
                    red = channel(p);
                    green = channel(brightness);
                    blue = channel(t);
                    break;
                case 3:
                    red = channel(p);
                    green = channel(q);
                    blue = channel(brightness);
                    break;
                case 4:
                    red = channel(t);
                    green = channel(p);
                    blue = channel(brightness);
                    break;
                default:
                    red = channel(brightness);
                    green = channel(p);
                    blue = channel(q);
                    break;
            }
        }
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }

    /** Hue, saturation and brightness of the color's RGB, each in [0, 1]. */
    public static float[] toHsb(int argb) {
        int red = argb >> 16 & 0xFF;
        int green = argb >> 8 & 0xFF;
        int blue = argb & 0xFF;
        int max = Math.max(red, Math.max(green, blue));
        int min = Math.min(red, Math.min(green, blue));
        float brightness = max / 255f;
        float saturation = max == 0 ? 0f : (max - min) / (float) max;
        float hue = 0f;
        if (saturation != 0f) {
            float range = max - min;
            float redDistance = (max - red) / range;
            float greenDistance = (max - green) / range;
            float blueDistance = (max - blue) / range;
            if (red == max) {
                hue = blueDistance - greenDistance;
            } else if (green == max) {
                hue = 2f + redDistance - blueDistance;
            } else {
                hue = 4f + greenDistance - redDistance;
            }
            hue /= 6f;
            if (hue < 0f) {
                hue += 1f;
            }
        }
        return new float[]{hue, saturation, brightness};
    }

    private static int channel(float value) {
        return (int) (value * 255f + 0.5f);
    }

    private static double clamp01(double value) {
        return value < 0.0 ? 0.0 : value > 1.0 ? 1.0 : value;
    }

    /** WCAG relative luminance of the color's RGB, 0 for black to 1 for white. */
    public static double luminance(int argb) {
        return 0.2126 * linear((argb >> 16) & 0xFF) + 0.7152 * linear((argb >> 8) & 0xFF) + 0.0722 * linear(argb & 0xFF);
    }

    private static double linear(int channel) {
        double value = channel / 255.0;
        return value <= 0.03928 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }

    /** WCAG contrast ratio of two colors' RGB, from 1 to 21. */
    public static double contrast(int first, int second) {
        double a = luminance(first);
        double b = luminance(second);
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    /**
     * The accent made opaque and moved toward {@code text} in 5% steps until it has 3:1 contrast with the
     * background, as the reference keeps a dark accent readable on dark cards.
     */
    public static int readable(int accent, int background, int text) {
        int opaque = accent | 0xFF000000;
        for (int step = 0; step < 20; step++) {
            int candidate = lerp(opaque, text, step * 0.05);
            if (contrast(candidate, background) >= 3.0) {
                return candidate;
            }
        }
        return text;
    }
}
