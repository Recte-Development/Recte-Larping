package cc.recte.module.impl.chams;

import java.util.Arrays;

/** Quads kept for a later draw: x, y, z, u, v per vertex in {@link #vertices}, and its color. */
public final class SpriteBuffer implements SpriteQuads {
    private float[] vertices = new float[5 * 256];
    private int[] colors = new int[256];
    private int count;

    @Override
    public void vertex(float x, float y, float z, float u, float v, int argb) {
        if (count == colors.length) {
            vertices = Arrays.copyOf(vertices, vertices.length * 2);
            colors = Arrays.copyOf(colors, colors.length * 2);
        }
        int at = count * 5;
        vertices[at] = x;
        vertices[at + 1] = y;
        vertices[at + 2] = z;
        vertices[at + 3] = u;
        vertices[at + 4] = v;
        colors[count++] = argb;
    }

    public int vertexCount() {
        return count;
    }

    /** Five floats per vertex; only the first {@link #vertexCount} vertices are current. */
    public float[] vertices() {
        return vertices;
    }

    public int color(int vertex) {
        return colors[vertex];
    }

    public void clear() {
        count = 0;
    }
}
