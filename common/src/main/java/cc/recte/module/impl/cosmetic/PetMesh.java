package cc.recte.module.impl.cosmetic;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

/**
 * A pet model: big-endian magic, a vertex count N (a positive multiple of 3), then N vertices of x, y, z
 * (|c| <= 0.5), u, v (0..1) and an opaque ARGB color carrying baked lighting, forming a triangle list. Nothing may
 * follow the last vertex.
 */
public final class PetMesh {
    /** "BTC1", the crypto coin. */
    static final int COIN = 0x42544331;
    static final int COIN_MAX_VERTICES = 3072;
    static final String COIN_RESOURCE = "/assets/recte/cosmetics/pets/bitcoin/mesh.bin";
    /** "SAH1", Tung Tung Tung Sahur. */
    static final int SAHUR = 0x53414831;
    static final int SAHUR_MAX_VERTICES = 9000;
    static final String SAHUR_RESOURCE = "/assets/recte/cosmetics/pets/sahur/mesh.bin";
    private static final int VERTEX_BYTES = 24;

    /** x, y, z, u, v per vertex. */
    final float[] vertices;
    final int[] colors;

    private PetMesh(float[] vertices, int[] colors) {
        this.vertices = vertices;
        this.colors = colors;
    }

    static PetMesh load(String resource, int magic, int maxVertices) throws IOException {
        InputStream in = PetMesh.class.getResourceAsStream(resource);
        if (in == null) {
            throw new IOException("Missing pet mesh " + resource);
        }
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] chunk = new byte[16384];
            for (int read; (read = in.read(chunk)) != -1; ) {
                bytes.write(chunk, 0, read);
            }
            return parse(bytes.toByteArray(), magic, maxVertices);
        } catch (IOException e) {
            throw new IOException("Could not read pet mesh " + resource, e);
        } finally {
            in.close();
        }
    }

    static PetMesh parse(byte[] data, int magic, int maxVertices) throws IOException {
        if (data.length < 8) {
            throw new IOException("Pet mesh too short: " + data.length + " bytes");
        }
        ByteBuffer buffer = ByteBuffer.wrap(data);
        int found = buffer.getInt();
        if (found != magic) {
            throw new IOException("Expected pet mesh magic " + Integer.toHexString(magic) + ", found "
                    + Integer.toHexString(found));
        }
        int count = buffer.getInt();
        if (count < 3 || count > maxVertices || count % 3 != 0) {
            throw new IOException("Pet mesh vertex count " + count + " is not a multiple of 3 in 3.." + maxVertices);
        }
        if (data.length != 8 + (long) count * VERTEX_BYTES) {
            throw new IOException("Pet mesh of " + count + " vertices has " + data.length + " bytes");
        }
        float[] vertices = new float[count * 5];
        int[] colors = new int[count];
        for (int i = 0; i < count; i++) {
            for (int axis = 0; axis < 3; axis++) {
                float c = buffer.getFloat();
                if (!(Math.abs(c) <= 0.5f)) {
                    throw new IOException("Pet mesh vertex " + i + " has coordinate " + c + " outside -0.5..0.5");
                }
                vertices[i * 5 + axis] = c;
            }
            for (int axis = 3; axis < 5; axis++) {
                float c = buffer.getFloat();
                if (!(c >= 0 && c <= 1)) {
                    throw new IOException("Pet mesh vertex " + i + " has texture coordinate " + c + " outside 0..1");
                }
                vertices[i * 5 + axis] = c;
            }
            int color = buffer.getInt();
            if (color >>> 24 != 0xFF) {
                throw new IOException("Pet mesh vertex " + i + " is not opaque: " + Integer.toHexString(color));
            }
            colors[i] = color;
        }
        return new PetMesh(vertices, colors);
    }

    /** From the lowest vertex to the highest. */
    float height() {
        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;
        for (int i = 0; i < colors.length; i++) {
            min = Math.min(min, vertices[i * 5 + 1]);
            max = Math.max(max, vertices[i * 5 + 1]);
        }
        return max - min;
    }

    /** Each triangle as a quad that repeats its last corner. */
    void emit(QuadSink sink, Affine transform) {
        float[] p = new float[3];
        for (int t = 0; t < colors.length; t += 3) {
            for (int corner = 0; corner < 4; corner++) {
                int i = t + Math.min(corner, 2);
                transform.transform(vertices[i * 5], vertices[i * 5 + 1], vertices[i * 5 + 2], p, 0);
                sink.vertex(p[0], p[1], p[2], vertices[i * 5 + 3], vertices[i * 5 + 4], colors[i]);
            }
        }
    }
}
