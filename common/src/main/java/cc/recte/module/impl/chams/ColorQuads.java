package cc.recte.module.impl.chams;

/** Receives flat-colored quads, four vertices each; a triangle repeats its last vertex. */
public interface ColorQuads {
    void vertex(float x, float y, float z, int argb);
}
