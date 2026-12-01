package cc.recte.module.impl.chams;

import java.util.Arrays;

/** Crystal View quads kept for a later draw: x, y, z, u, v, auxA, auxB per vertex, and its color. */
public final class CrystalBuffer implements CrystalQuads {
    private static final int FLOATS = 7;

    private float[] vertices = new float[FLOATS * 64];
    private int[] colors = new int[64];
    private int count;

    @Override
    public void vertex(float x, float y, float z, int argb, float u, float v, float auxA, float auxB) {
        if (count == colors.length) {
            vertices = Arrays.copyOf(vertices, vertices.length * 2);
            colors = Arrays.copyOf(colors, colors.length * 2);
        }
        int at = count * FLOATS;
        vertices[at] = x;
        vertices[at + 1] = y;
        vertices[at + 2] = z;
        vertices[at + 3] = u;
        vertices[at + 4] = v;
        vertices[at + 5] = auxA;
        vertices[at + 6] = auxB;
        colors[count++] = argb;
    }

    public int vertexCount() {
        return count;
    }

    /** Component 0 to 6 of a vertex: x, y, z, u, v, auxA, auxB. */
    public float get(int vertex, int component) {
        return vertices[vertex * FLOATS + component];
    }

    public int color(int vertex) {
        return colors[vertex];
    }

    public void clear() {
        count = 0;
    }

    /** Reorders the quads farthest from the camera first; there are few, so a simple sort does. */
    public void sortBackToFront() {
        int quads = count / 4;
        Integer[] order = new Integer[quads];
        final float[] distance = new float[quads];
        for (int quad = 0; quad < quads; quad++) {
            order[quad] = quad;
            float x = 0;
            float y = 0;
            float z = 0;
            for (int corner = 0; corner < 4; corner++) {
                int at = (quad * 4 + corner) * FLOATS;
                x += vertices[at];
                y += vertices[at + 1];
                z += vertices[at + 2];
            }
            distance[quad] = x * x + y * y + z * z;
        }
        Arrays.sort(order, (a, b) -> Float.compare(distance[b], distance[a]));
        float[] sortedVertices = new float[vertices.length];
        int[] sortedColors = new int[colors.length];
        for (int i = 0; i < quads; i++) {
            System.arraycopy(vertices, order[i] * 4 * FLOATS, sortedVertices, i * 4 * FLOATS, 4 * FLOATS);
            System.arraycopy(colors, order[i] * 4, sortedColors, i * 4, 4);
        }
        vertices = sortedVertices;
        colors = sortedColors;
    }
}
