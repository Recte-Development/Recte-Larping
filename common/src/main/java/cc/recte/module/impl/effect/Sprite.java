package cc.recte.module.impl.effect;

/**
 * A region of the effect atlas ({@link Mesh#ATLAS}). Its top row holds 64 px cells, white on transparency; the band
 * cells vary only down the cell, so strips map their length to u and their width to v. Below it are HitFX's Energy
 * sheet and the Cash bill, and below those the Sahur model's texture and a sheet of label glyphs.
 */
public enum Sprite {
    GLOW(0),
    DISC(1),
    /** A thin vertical spark; streaks stretch it along their motion. */
    SPARK(2),
    /** A five-pointed flower star. */
    STAR(3),
    DIAMOND(4),
    SHARD(5),
    /** A rounded drop, narrow end up. */
    PETAL(6),
    SMOKE(7),
    /** A thin horizontal streak. */
    STREAK(8),
    BLOOM(9),
    /** Flat color, for untextured strips and fills. */
    WHITE(10),
    /** Opaque on its center line, fading linearly to the edges. */
    BAND(11),
    /** Opaque over the middle 55%, then fading linearly to the edges. */
    BAND_CORE(12),
    /** Gaussian across: 1 at the center, 0.37 halfway out, nearly 0 at the edges. */
    GAUSS(13),
    /** 1 at the center, 0.22 halfway out, 0 at the edges. */
    RING(14),
    /** HitFX's Energy sheet, in the same order as the first nine cells: a starburst glow. */
    FLARE_GLOW(0, 64, 112, 112),
    FLARE_RING(112, 64, 112, 112),
    /** A horizontal flare. */
    FLARE_SPARK(224, 64, 112, 112),
    /** A four-pointed sparkle. */
    FLARE_STAR(336, 64, 112, 112),
    /** A star burst with a glow. */
    FLARE_BURST(448, 64, 112, 112),
    /** Three slash marks. */
    FLARE_SLASH(560, 64, 112, 112),
    FLARE_CRESCENT(672, 64, 112, 112),
    FLARE_SMOKE(784, 64, 112, 112),
    FLARE_STREAK(896, 64, 112, 112),
    /**
     * The $100 bill, front on the left half and back on the right, as cash.png lays it out at 1056x256; map
     * coordinates of that image through {@link #u} and {@link #v}.
     */
    CASH(0, 176, 1024, 248),
    /** The Sahur model's albedo; its mesh's texture coordinates map through {@link #u} and {@link #v}. */
    SAHUR(0, 512, 512, 512),
    /** White glyphs of Inter SemiBold at 64 px per em, laid out as Glyphs lists them. */
    GLYPHS(512, 512, 512, 256);

    private static final float ATLAS_WIDTH = 1024f;
    private static final float ATLAS_HEIGHT = 1024f;
    private static final int CELL = 64;

    /** Texture coordinates, inset half a texel so linear filtering never reads the neighbouring region. */
    public final float u0, v0, u1, v1;

    Sprite(int cell) {
        this(cell * CELL, 0, CELL, CELL);
    }

    Sprite(int x, int y, int width, int height) {
        u0 = (x + 0.5f) / ATLAS_WIDTH;
        v0 = (y + 0.5f) / ATLAS_HEIGHT;
        u1 = (x + width - 0.5f) / ATLAS_WIDTH;
        v1 = (y + height - 0.5f) / ATLAS_HEIGHT;
    }

    /** The atlas u of a fraction across this region. */
    public float u(double fraction) {
        return (float) (u0 + (u1 - u0) * fraction);
    }

    /** The atlas v of a fraction down this region. */
    public float v(double fraction) {
        return (float) (v0 + (v1 - v0) * fraction);
    }

    float centerU() {
        return (u0 + u1) * 0.5f;
    }

    float centerV() {
        return (v0 + v1) * 0.5f;
    }
}
