package cc.recte.module.impl.cosmetic;

/**
 * Receives cosmetic geometry in the frame of the model part it is attached to, as after the part's vanilla
 * transform: origin at the part's pivot, y down, one unit is 16 model pixels (a block at the model's scale). Every
 * four calls make one quad; a triangle repeats its last vertex. Untextured geometry passes 0 for u and v.
 */
public interface QuadSink {
    void vertex(float x, float y, float z, float u, float v, int argb);
}
