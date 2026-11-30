package cc.recte.forge.platform;

/**
 * One side of a normalized Gaussian for a separable blur pass. Neighboring texels are merged in pairs, each pair
 * read with one linearly filtered sample between them, so a tap covers two texels: tap 0 is the center, and tap t
 * stands for the texels 2t - 1 and 2t on both sides.
 */
final class BlurKernel {
    /** Taps a pass reads per side, the center included; also the size of the shader's uniform arrays. */
    static final int MAX_TAPS = 16;

    /** Texel offsets from the center, in increasing order. */
    final float[] offsets = new float[MAX_TAPS];
    /** Weights of the samples at {@code +offset} and {@code -offset} each; the center's counts once. */
    final float[] weights = new float[MAX_TAPS];
    int taps;

    /** Fills the kernel for the standard deviation, in texels, reaching three deviations out. */
    void set(float sigma) {
        int reach = Math.min((int) Math.ceil(3 * sigma), 2 * (MAX_TAPS - 1));
        double[] texel = new double[reach + 1];
        double total = 0;
        for (int i = 0; i <= reach; i++) {
            texel[i] = sigma > 0 ? Math.exp(-i * i / (2.0 * sigma * sigma)) : i == 0 ? 1 : 0;
            total += i == 0 ? texel[i] : 2 * texel[i];
        }
        offsets[0] = 0;
        weights[0] = (float) (texel[0] / total);
        taps = 1;
        for (int i = 1; i <= reach; i += 2) {
            double near = texel[i];
            double far = i + 1 <= reach ? texel[i + 1] : 0;
            offsets[taps] = (float) ((i * near + (i + 1) * far) / (near + far));
            weights[taps] = (float) ((near + far) / total);
            taps++;
        }
    }
}
