package cc.recte.gui.menu;

import cc.recte.font.FontAtlas;
import cc.recte.font.Glyph;
import cc.recte.font.Page;

/**
 * A menu label's signed distance to its letters, which the goo shader swells into liquid. Distances are kept at 5
 * texels per unit, a unit being one pixel of the reference's 8-pixel face (an eighth of the font size), with 10
 * units of padding round the text. The field is built from the coverage the font atlas draws the label with, so
 * the goo lines up with the text drawn over it.
 */
public final class GooField {
    public static final int TEXELS_PER_UNIT = 5;
    private static final float PADDING_UNITS = 10f;
    /** Where texel (0, 0) is, in units from the label's top left, across and down alike. */
    static final float ORIGIN_UNITS = -PADDING_UNITS;
    /** The range the encoding covers, in units, as the shaders decode it. */
    private static final float LOW_UNITS = -2f;
    private static final float RANGE_UNITS = 16f;
    /** The fallback glow's reach in units, as the reference draws it round each letter. */
    private static final float GLOW_UNITS = 2.6f;
    private static final double FAR = 1e20;

    private final int width;
    private final int height;
    private final float[] distances;

    GooField(int width, int height, float[] distances) {
        this.width = width;
        this.height = height;
        this.distances = distances;
    }

    /**
     * The field of {@code text} as {@code atlas} lays it out, at {@code unit} GUI pixels to the unit. Texel (0, 0)
     * sits at {@link #ORIGIN_UNITS} from the line's top left.
     */
    static GooField of(FontAtlas atlas, String text, float unit) {
        float texelsPerPixel = TEXELS_PER_UNIT / unit;
        float padding = PADDING_UNITS * unit;
        int width = (int) Math.ceil((atlas.width(text) + 2f * padding) * texelsPerPixel);
        int height = (int) Math.ceil((atlas.lineHeight() + 2f * padding) * texelsPerPixel);
        float[] coverage = new float[width * height];
        float pen = padding;
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            Glyph glyph = atlas.glyph(codePoint);
            if (glyph.width() > 0f) {
                Page page = atlas.page(glyph.page());
                // Reading the version after the lookup is what makes the glyph's texels visible here.
                page.version();
                stamp(coverage, width, height, page, glyph, pen + glyph.xOffset(), padding + glyph.yOffset(),
                        texelsPerPixel);
            }
            pen += glyph.advance();
            i += Character.charCount(codePoint);
        }
        return new GooField(width, height, signedDistances(coverage, width, height));
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    /** Signed distance at a texel, in texels: positive outside the letters, negative inside. */
    float distance(int x, int y) {
        return distances[y * width + x];
    }

    /** The distances for the shaders, 16 bits over red (high byte) and green (low byte), row-major ARGB. */
    public int[] encoded() {
        int[] argb = new int[distances.length];
        for (int i = 0; i < argb.length; i++) {
            argb[i] = encode(distances[i] / TEXELS_PER_UNIT);
        }
        return argb;
    }

    /** The soft glow round the letters for the fallback: white, its alpha falling off over 2.6 units. */
    int[] glow() {
        float reach = GLOW_UNITS * TEXELS_PER_UNIT + 0.5f;
        int[] argb = new int[distances.length];
        for (int i = 0; i < argb.length; i++) {
            double strength = Math.pow(Math.max(0.0, 1.0 - Math.max(distances[i], 0f) / reach), 1.1);
            argb[i] = (int) Math.round(strength * 255.0) << 24 | 0xFFFFFF;
        }
        return argb;
    }

    /** A distance in units as the shaders read it: its place in [-2, 14] as a 16-bit fraction over red and green. */
    static int encode(float units) {
        float fraction = Math.max(0f, Math.min(1f, (units - LOW_UNITS) / RANGE_UNITS));
        int value = Math.round(fraction * 65535f);
        return 0xFF000000 | (value >>> 8) << 16 | (value & 0xFF) << 8;
    }

    /** Adds a glyph's atlas coverage, sampled bilinearly at each field texel's center, taking the larger value. */
    private static void stamp(float[] coverage, int width, int height, Page page, Glyph glyph, float left, float top,
                              float texelsPerPixel) {
        int[] atlas = page.argb();
        float atlasLeft = glyph.u0() * page.width();
        float atlasTop = glyph.v0() * page.height();
        float atlasRight = glyph.u1() * page.width();
        float atlasBottom = glyph.v1() * page.height();
        float atlasPerPixel = (atlasRight - atlasLeft) / glyph.width();
        int fromX = Math.max(0, (int) Math.floor(left * texelsPerPixel));
        int toX = Math.min(width, (int) Math.ceil((left + glyph.width()) * texelsPerPixel));
        int fromY = Math.max(0, (int) Math.floor(top * texelsPerPixel));
        int toY = Math.min(height, (int) Math.ceil((top + glyph.height()) * texelsPerPixel));
        for (int y = fromY; y < toY; y++) {
            float atlasY = atlasTop + ((y + 0.5f) / texelsPerPixel - top) * atlasPerPixel - 0.5f;
            for (int x = fromX; x < toX; x++) {
                float atlasX = atlasLeft + ((x + 0.5f) / texelsPerPixel - left) * atlasPerPixel - 0.5f;
                float sampled = bilinear(atlas, page.width(), atlasX, atlasY, atlasLeft, atlasTop, atlasRight,
                        atlasBottom);
                int index = y * width + x;
                coverage[index] = Math.max(coverage[index], sampled);
            }
        }
    }

    /** Coverage between texel centers, reading only inside the glyph's rectangle of the page. */
    private static float bilinear(int[] atlas, int stride, float x, float y, float left, float top, float right,
                                  float bottom) {
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        float fx = x - x0;
        float fy = y - y0;
        float upper = lerp(alpha(atlas, stride, x0, y0, left, top, right, bottom),
                alpha(atlas, stride, x0 + 1, y0, left, top, right, bottom), fx);
        float lower = lerp(alpha(atlas, stride, x0, y0 + 1, left, top, right, bottom),
                alpha(atlas, stride, x0 + 1, y0 + 1, left, top, right, bottom), fx);
        return lerp(upper, lower, fy);
    }

    private static float alpha(int[] atlas, int stride, int x, int y, float left, float top, float right,
                               float bottom) {
        if (x < left || y < top || x >= right || y >= bottom) {
            return 0f;
        }
        return (atlas[y * stride + x] >>> 24) / 255f;
    }

    private static float lerp(float from, float to, float amount) {
        return from + (to - from) * amount;
    }

    /**
     * Signed distance in texels from each texel to the edge of the coverage: positive outside, negative inside.
     * Partly covered texels sit {@code 0.5 - coverage} from the edge, so anti-aliased edges keep their sub-texel
     * place.
     */
    static float[] signedDistances(float[] coverage, int width, int height) {
        double[] toInk = new double[coverage.length];
        double[] toSpace = new double[coverage.length];
        for (int i = 0; i < coverage.length; i++) {
            double edge = 0.5 - coverage[i];
            if (coverage[i] >= 1f) {
                toInk[i] = 0.0;
                toSpace[i] = FAR;
            } else if (coverage[i] <= 0f) {
                toInk[i] = FAR;
                toSpace[i] = 0.0;
            } else {
                toInk[i] = edge > 0.0 ? edge * edge : 0.0;
                toSpace[i] = edge < 0.0 ? edge * edge : 0.0;
            }
        }
        squaredDistances(toInk, width, height);
        squaredDistances(toSpace, width, height);
        float[] signed = new float[coverage.length];
        for (int i = 0; i < signed.length; i++) {
            signed[i] = (float) (Math.sqrt(toInk[i]) - Math.sqrt(toSpace[i]));
        }
        return signed;
    }

    /**
     * Felzenszwalb and Huttenlocher's exact squared distance transform, in place: down every column, then along
     * every row. Each value starts as the squared distance already known at that texel.
     */
    private static void squaredDistances(double[] grid, int width, int height) {
        int longest = Math.max(width, height);
        double[] line = new double[longest];
        double[] result = new double[longest];
        int[] parabolas = new int[longest];
        double[] bounds = new double[longest + 1];
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                line[y] = grid[y * width + x];
            }
            lowerEnvelope(line, height, result, parabolas, bounds);
            for (int y = 0; y < height; y++) {
                grid[y * width + x] = result[y];
            }
        }
        for (int y = 0; y < height; y++) {
            System.arraycopy(grid, y * width, line, 0, width);
            lowerEnvelope(line, width, result, parabolas, bounds);
            System.arraycopy(result, 0, grid, y * width, width);
        }
    }

    /** One dimension: the lower envelope of the parabolas {@code (q - p)^2 + f(p)}, sampled at every q. */
    private static void lowerEnvelope(double[] f, int count, double[] out, int[] parabolas, double[] bounds) {
        int last = 0;
        parabolas[0] = 0;
        bounds[0] = Double.NEGATIVE_INFINITY;
        bounds[1] = Double.POSITIVE_INFINITY;
        for (int q = 1; q < count; q++) {
            double crossing = crossing(f, q, parabolas[last]);
            while (crossing <= bounds[last]) {
                last--;
                crossing = crossing(f, q, parabolas[last]);
            }
            last++;
            parabolas[last] = q;
            bounds[last] = crossing;
            bounds[last + 1] = Double.POSITIVE_INFINITY;
        }
        int segment = 0;
        for (int q = 0; q < count; q++) {
            while (bounds[segment + 1] < q) {
                segment++;
            }
            int p = parabolas[segment];
            out[q] = (double) (q - p) * (q - p) + f[p];
        }
    }

    /** Where the parabola rooted at {@code q} overtakes the one rooted at {@code p}. */
    private static double crossing(double[] f, int q, int p) {
        return ((f[q] + (double) q * q) - (f[p] + (double) p * p)) / (2.0 * q - 2.0 * p);
    }
}
