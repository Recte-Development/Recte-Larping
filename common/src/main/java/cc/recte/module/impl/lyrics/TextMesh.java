package cc.recte.module.impl.lyrics;

import cc.recte.font.FontAtlas;

import java.util.Arrays;

/**
 * One frame of world lyrics: quads relative to the camera, each textured from one page of {@link #atlas}. Versions
 * draw {@link Layer#TEXT} blended over the scene, then {@link Layer#GLOW} added to it, with depth writes and back-face
 * culling off and with depth testing unless {@link #throughWalls}. Texels are white with coverage in alpha, so the
 * vertex color is the glyph's color.
 */
public final class TextMesh {
    public enum Layer {
        /** Source alpha, one minus source alpha. */
        TEXT,
        /** Source alpha, one. */
        GLOW
    }

    private final FontAtlas atlas;
    private final Buffer[] buffers = {new Buffer(), new Buffer()};
    private boolean throughWalls;

    TextMesh(FontAtlas atlas) {
        this.atlas = atlas;
    }

    public FontAtlas atlas() {
        return atlas;
    }

    public boolean throughWalls() {
        return throughWalls;
    }

    public Buffer buffer(Layer layer) {
        return buffers[layer.ordinal()];
    }

    public boolean isEmpty() {
        return buffers[0].vertices == 0 && buffers[1].vertices == 0;
    }

    void begin(boolean throughWalls) {
        this.throughWalls = throughWalls;
        for (Buffer buffer : buffers) {
            buffer.vertices = 0;
        }
    }

    /** Vertices four to a quad, in drawing order; every quad samples one {@link FontAtlas#page}. */
    public static final class Buffer {
        private float[] positions = new float[3 * 256];
        private float[] uvs = new float[2 * 256];
        private int[] colors = new int[256];
        private int[] pages = new int[64];
        private int vertices;

        public int vertexCount() {
            return vertices;
        }

        public float x(int vertex) {
            return positions[3 * vertex];
        }

        public float y(int vertex) {
            return positions[3 * vertex + 1];
        }

        public float z(int vertex) {
            return positions[3 * vertex + 2];
        }

        public float u(int vertex) {
            return uvs[2 * vertex];
        }

        public float v(int vertex) {
            return uvs[2 * vertex + 1];
        }

        public int color(int vertex) {
            return colors[vertex];
        }

        /** The atlas page the quad holding this vertex samples. */
        public int page(int vertex) {
            return pages[vertex / 4];
        }

        void quad(int page, float[] corners, float u0, float v0, float u1, float v1, int argb) {
            if (vertices + 4 > colors.length) {
                int capacity = colors.length * 2;
                positions = Arrays.copyOf(positions, 3 * capacity);
                uvs = Arrays.copyOf(uvs, 2 * capacity);
                colors = Arrays.copyOf(colors, capacity);
                pages = Arrays.copyOf(pages, capacity / 4);
            }
            pages[vertices / 4] = page;
            vertex(corners, 0, u0, v0, argb);
            vertex(corners, 1, u0, v1, argb);
            vertex(corners, 2, u1, v1, argb);
            vertex(corners, 3, u1, v0, argb);
        }

        private void vertex(float[] corners, int corner, float u, float v, int argb) {
            System.arraycopy(corners, 3 * corner, positions, 3 * vertices, 3);
            uvs[2 * vertices] = u;
            uvs[2 * vertices + 1] = v;
            colors[vertices] = argb;
            vertices++;
        }
    }
}
