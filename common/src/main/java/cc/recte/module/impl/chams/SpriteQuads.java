package cc.recte.module.impl.chams;

/** Receives textured, vertex-colored quads, four vertices each, in the space the caller asked for. */
public interface SpriteQuads {
    void vertex(float x, float y, float z, float u, float v, int argb);
}
