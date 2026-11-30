package cc.recte.module.impl.effect;

/** ARGB color math for effects. */
public final class Colors {
    public static final int WHITE = 0xFFFFFFFF;
    /** The click GUI's default accent and secondary colors, which "Theme Colors" settings stand for. */
    public static final int THEME_PRIMARY = 0xFFEAEAEA;
    public static final int THEME_SECONDARY = 0xFFA0A0A0;

    private Colors() {
    }

    /** Replaces the alpha with {@code alpha} (0..1, clamped). */
    public static int withAlpha(int argb, float alpha) {
        return (int) (Easing.clamp01(alpha) * 255f) << 24 | (argb & 0x00FFFFFF);
    }

    /** Multiplies the alpha by {@code factor} (clamped to 0..1). */
    public static int scaleAlpha(int argb, float factor) {
        return (int) ((argb >>> 24) * Easing.clamp01(factor)) << 24 | (argb & 0x00FFFFFF);
    }

    /** Per-channel blend of all four channels, {@code t} clamped to 0..1. */
    public static int lerp(int from, int to, float t) {
        float k = Easing.clamp01(t);
        int a = channel(from >>> 24, to >>> 24, k);
        int r = channel(from >> 16 & 0xFF, to >> 16 & 0xFF, k);
        int g = channel(from >> 8 & 0xFF, to >> 8 & 0xFF, k);
        int b = channel(from & 0xFF, to & 0xFF, k);
        return a << 24 | r << 16 | g << 8 | b;
    }

    /** Moves the RGB toward white by {@code t}, keeping the alpha. */
    public static int whiten(int argb, float t) {
        return lerp(argb, argb | 0x00FFFFFF, t);
    }

    /** Opaque color from hue (turns, wraps), saturation and brightness in 0..1. */
    public static int hsb(float hue, float saturation, float brightness) {
        float sixths = (hue - (float) Math.floor(hue)) * 6f;
        return 0xFF000000
                | hsbChannel(5, sixths, saturation, brightness) << 16
                | hsbChannel(3, sixths, saturation, brightness) << 8
                | hsbChannel(1, sixths, saturation, brightness);
    }

    private static int channel(int from, int to, float t) {
        return (int) (from + (to - from) * t);
    }

    private static int hsbChannel(int offset, float sixths, float saturation, float brightness) {
        float k = (offset + sixths) % 6f;
        float value = brightness - brightness * saturation * Math.max(0f, Math.min(Math.min(k, 4f - k), 1f));
        return (int) (value * 255f + 0.5f);
    }
}
