package cc.recte.font;

/**
 * A rasterized glyph. To draw it, fill the quad at (pen x + {@link #xOffset}, line top + {@link #yOffset}) of
 * {@link #width} by {@link #height} with the region (u0, v0)-(u1, v1) of its {@link #page}, then move the pen by
 * {@link #advance}. Sizes are GUI pixels; UVs are normalized. Glyphs without pixels, such as space, have zero
 * width and height.
 */
public final class Glyph {
    private final int page;
    private final float u0;
    private final float v0;
    private final float u1;
    private final float v1;
    private final float xOffset;
    private final float yOffset;
    private final float width;
    private final float height;
    private final float advance;

    Glyph(int page, float u0, float v0, float u1, float v1, float xOffset, float yOffset, float width, float height,
          float advance) {
        this.page = page;
        this.u0 = u0;
        this.v0 = v0;
        this.u1 = u1;
        this.v1 = v1;
        this.xOffset = xOffset;
        this.yOffset = yOffset;
        this.width = width;
        this.height = height;
        this.advance = advance;
    }

    /** Index for {@link FontAtlas#page}. */
    public int page() {
        return page;
    }

    public float u0() {
        return u0;
    }

    public float v0() {
        return v0;
    }

    public float u1() {
        return u1;
    }

    public float v1() {
        return v1;
    }

    public float xOffset() {
        return xOffset;
    }

    public float yOffset() {
        return yOffset;
    }

    public float width() {
        return width;
    }

    public float height() {
        return height;
    }

    public float advance() {
        return advance;
    }
}
