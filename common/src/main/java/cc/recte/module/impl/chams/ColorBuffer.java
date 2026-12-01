package cc.recte.module.impl.chams;

import java.util.Arrays;

/** Flat-colored quads kept for a later draw, positioned relative to the camera: x, y, z per vertex, and its color. */
public final class ColorBuffer implements ColorQuads {
    private float[] positions = new float[3 * 1024];
    private int[] colors = new int[1024];
    private int count;
    private long[] order = new long[256];
    private float[] sortedPositions = new float[0];
    private int[] sortedColors = new int[0];

    @Override
    public void vertex(float x, float y, float z, int argb) {
        if (count == colors.length) {
            positions = Arrays.copyOf(positions, positions.length * 2);
            colors = Arrays.copyOf(colors, colors.length * 2);
        }
        positions[count * 3] = x;
        positions[count * 3 + 1] = y;
        positions[count * 3 + 2] = z;
        colors[count++] = argb;
    }

    public int vertexCount() {
        return count;
    }

    public float x(int vertex) {
        return positions[vertex * 3];
    }

    public float y(int vertex) {
        return positions[vertex * 3 + 1];
    }

    public float z(int vertex) {
        return positions[vertex * 3 + 2];
    }

    public int color(int vertex) {
        return colors[vertex];
    }

    public void clear() {
        count = 0;
    }

    /** Reorders the quads farthest first, so blended faces cover the ones behind them. */
    public void sortBackToFront() {
        int quads = count / 4;
        if (order.length < quads) {
            order = new long[Math.max(quads, order.length * 2)];
        }
        for (int quad = 0; quad < quads; quad++) {
            float x = 0;
            float y = 0;
            float z = 0;
            for (int corner = 0; corner < 4; corner++) {
                int at = (quad * 4 + corner) * 3;
                x += positions[at];
                y += positions[at + 1];
                z += positions[at + 2];
            }
            // Distances are positive, so their float bits sort as the floats do; the quad index rides below.
            long distance = Float.floatToIntBits(x * x + y * y + z * z);
            order[quad] = distance << 32 | quad;
        }
        Arrays.sort(order, 0, quads);
        if (sortedColors.length != colors.length) {
            sortedPositions = new float[positions.length];
            sortedColors = new int[colors.length];
        }
        for (int i = 0; i < quads; i++) {
            int quad = (int) order[quads - 1 - i];
            System.arraycopy(positions, quad * 12, sortedPositions, i * 12, 12);
            System.arraycopy(colors, quad * 4, sortedColors, i * 4, 4);
        }
        float[] positionsBefore = positions;
        int[] colorsBefore = colors;
        positions = sortedPositions;
        colors = sortedColors;
        sortedPositions = positionsBefore;
        sortedColors = colorsBefore;
    }
}
