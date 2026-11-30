package cc.recte.module.impl.misc;

/** How a version draws Custom Chat's backgrounds, in the chat's own units, under the chat's transform. */
@FunctionalInterface
public interface ChatCanvas {
    /**
     * Fills (x0, y0)-(x1, y1) with the region (u0, v0)-(u1, v1) of the mask, in normalized texture coordinates,
     * tinted with argb; a null mask fills the rectangle with argb.
     */
    void quad(CornerMask mask, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int argb);
}
