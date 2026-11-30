package cc.recte.fabric.platform;

/**
 * Sizes the passes of vanilla's box blur shader, which {@link RegionBlur} runs. A box of radius r has a variance of
 * r(r + 1) / 3, so three passes spread like a Gaussian with sigma squared r(r + 1), and reach 3r.
 */
final class BoxBlur {
    static final int PASSES = 3;

    private BoxBlur() {
    }

    /** The radius in texels whose passes come closest to a Gaussian of this standard deviation; at least 1. */
    static int radius(float sigma) {
        return Math.max(1, Math.round((float) (Math.sqrt(1 + 4.0 * sigma * sigma) - 1) / 2));
    }
}
