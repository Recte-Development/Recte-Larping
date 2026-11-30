package cc.recte.font;

import java.util.Arrays;

/**
 * One texture of a {@link FontAtlas}. Every texel is white and its alpha is glyph coverage, so linear filtering
 * never darkens glyph edges. Texels only change while a glyph is added, inside a rectangle no earlier glyph uses.
 */
public final class Page {
    static final int SIZE = 1024;

    private final int[] argb = new int[SIZE * SIZE];
    // Written only under the owning atlas's lock, after the texels it announces.
    private volatile int version;

    Page() {
        Arrays.fill(argb, 0x00FFFFFF);
    }

    public int width() {
        return SIZE;
    }

    public int height() {
        return SIZE;
    }

    /**
     * The page's own row-major ARGB array (4 MB), not a copy: read it, never write it. Look up the glyphs you are
     * about to draw, then read {@link #version}: those glyphs are in the array from that point on.
     */
    public int[] argb() {
        return argb;
    }

    /** Increases whenever glyphs are drawn into the page; upload {@link #argb} again when it changes. */
    public int version() {
        return version;
    }

    /** Copies one glyph's 8-bit coverage into the rectangle at (x, y). */
    void put(int x, int y, int width, int height, byte[] coverage) {
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                argb[(y + row) * SIZE + x + column] = (coverage[row * width + column] & 0xFF) << 24 | 0xFFFFFF;
            }
        }
        version++;
    }
}
