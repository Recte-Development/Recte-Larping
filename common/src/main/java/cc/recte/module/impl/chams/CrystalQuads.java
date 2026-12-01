package cc.recte.module.impl.chams;

/**
 * Receives Crystal View quads, four vertices each: a camera-relative position, the color bytes the shaders decode,
 * a corner coordinate and two extra floats.
 */
public interface CrystalQuads {
    void vertex(float x, float y, float z, int argb, float u, float v, float auxA, float auxB);
}
