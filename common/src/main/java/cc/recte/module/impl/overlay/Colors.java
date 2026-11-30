package cc.recte.module.impl.overlay;

/** ARGB arithmetic for the HUD. Alpha factors run from 0 to 1. */
final class Colors {
    private Colors() {
    }

    static int withAlpha(int argb, double alpha) {
        return channel(alpha * 255) << 24 | (argb & 0xFFFFFF);
    }

    static int scaleAlpha(int argb, double factor) {
        return channel((argb >>> 24) * factor) << 24 | (argb & 0xFFFFFF);
    }

    /** Per channel, alpha included. */
    static int lerp(int from, int to, double t) {
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int a = from >>> shift & 0xFF;
            int b = to >>> shift & 0xFF;
            result |= channel(a + (b - a) * t) << shift;
        }
        return result;
    }

    private static int channel(double value) {
        return (int) Math.round(Math.max(0, Math.min(255, value)));
    }
}
