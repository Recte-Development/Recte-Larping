package cc.recte.module.impl.cosmetic;

/**
 * Like {@link QuadSink}, for textured geometry lit as part of the entity: each vertex carries a unit normal in the
 * same frame as its position.
 */
public interface LitQuadSink {
    void vertex(float x, float y, float z, float u, float v, int argb, float nx, float ny, float nz);
}
