package cc.recte.gui.menu;

/**
 * One frame of a label's goo for a {@link GooDrawer}: the quad to cover, in GUI pixels before the renderer's
 * transform, with the field texel at each of its edges, and what the shader needs to shape and light it.
 */
public final class Goo {
    public final GooField field;
    public final float left;
    public final float top;
    public final float right;
    public final float bottom;
    public final float texelLeft;
    public final float texelTop;
    public final float texelRight;
    public final float texelBottom;
    /** The droplet's center in field texels. */
    public final float dropX;
    public final float dropY;
    /** Each 0 to 1: the pointer's nearness, the droplet's strength and keyboard focus. */
    public final float near;
    public final float strength;
    public final float focus;
    /** Seconds the wobble and the marbling have run; constant while motion is off. */
    public final float clock;
    /** The goo's color; its alpha fades the whole goo. */
    public final int argb;

    Goo(GooField field, float left, float top, float right, float bottom, float texelLeft, float texelTop,
        float texelRight, float texelBottom, float dropX, float dropY, float near, float strength, float focus,
        float clock, int argb) {
        this.field = field;
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
        this.texelLeft = texelLeft;
        this.texelTop = texelTop;
        this.texelRight = texelRight;
        this.texelBottom = texelBottom;
        this.dropX = dropX;
        this.dropY = dropY;
        this.near = near;
        this.strength = strength;
        this.focus = focus;
        this.clock = clock;
        this.argb = argb;
    }
}
