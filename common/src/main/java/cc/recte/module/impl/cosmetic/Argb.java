package cc.recte.module.impl.cosmetic;

/** ARGB color math for cosmetic vertex colors. */
public final class Argb {
    private Argb() {
    }

    /** Per-channel blend from a to b, alpha included; t is clamped to [0, 1] and channels truncate. */
    public static int mix(int a, int b, float t) {
        float k = Math.max(0f, Math.min(1f, t));
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int from = a >>> shift & 0xFF;
            int to = b >>> shift & 0xFF;
            result |= (int) (from * (1f - k) + to * k) << shift;
        }
        return result;
    }

    public static int withAlpha(int argb, int alpha) {
        return alpha << 24 | argb & 0xFFFFFF;
    }

    /** Scales the color's alpha by factor, clamped to [0, 255]. */
    public static int scaleAlpha(int argb, float factor) {
        float alpha = (argb >>> 24) / 255f * factor;
        return withAlpha(argb, (int) (Math.max(0f, Math.min(1f, alpha)) * 255f));
    }

    public static int alpha(int argb) {
        return argb >>> 24;
    }
}
