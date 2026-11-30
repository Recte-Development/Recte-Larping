package cc.recte.module.impl.cosmetic;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * A textured hat mesh in the HRN1 format: little-endian magic "HRN1", vertex count V (1..65535) and triangle count
 * T (1..8192), then V vertices of x, y, z, u, v (finite, |f| <= 2) with a shade and a glow byte, then T triangles of
 * three unsigned short indices. Positions are hat-local blocks, y up from the centre of the head top. Lighting is
 * baked into a grey vertex color.
 */
public final class HatMesh {
    private static final int MAGIC = 0x314E5248;
    private static final int VERTEX_BYTES = 22;

    final float[] positions;
    final float[] uvs;
    final int[] colors;
    final int[] triangles;
    private final float rise;

    private HatMesh(float[] positions, float[] uvs, int[] colors, int[] triangles, float rise) {
        this.positions = positions;
        this.uvs = uvs;
        this.colors = colors;
        this.triangles = triangles;
        this.rise = rise;
    }

    /** Reads a mesh from the jar, for example "/assets/recte/cosmetics/hats/shakespeare.bin". */
    public static HatMesh load(String resource) throws IOException {
        InputStream in = HatMesh.class.getResourceAsStream(resource);
        if (in == null) {
            throw new IOException("Missing hat mesh " + resource);
        }
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] chunk = new byte[16384];
            for (int read; (read = in.read(chunk)) != -1; ) {
                bytes.write(chunk, 0, read);
            }
            return parse(bytes.toByteArray());
        } catch (IOException e) {
            throw new IOException("Could not read hat mesh " + resource, e);
        } finally {
            in.close();
        }
    }

    static HatMesh parse(byte[] data) throws IOException {
        if (data.length < 12) {
            throw new IOException("HRN1 mesh too short: " + data.length + " bytes");
        }
        ByteBuffer buffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        int magic = buffer.getInt();
        if (magic != MAGIC) {
            throw new IOException("Not an HRN1 mesh: magic " + Integer.toHexString(magic));
        }
        long vertexCount = buffer.getInt() & 0xFFFFFFFFL;
        long triangleCount = buffer.getInt() & 0xFFFFFFFFL;
        if (vertexCount < 1 || vertexCount > 65535 || triangleCount < 1 || triangleCount > 8192
                || data.length != 12 + VERTEX_BYTES * vertexCount + 6 * triangleCount) {
            throw new IOException("Invalid HRN1 counts " + vertexCount + "/" + triangleCount + " for "
                    + data.length + " bytes");
        }
        int vertices = (int) vertexCount;
        float[] positions = new float[vertices * 3];
        float[] uvs = new float[vertices * 2];
        int[] colors = new int[vertices];
        float rise = 0;
        for (int i = 0; i < vertices; i++) {
            for (int axis = 0; axis < 3; axis++) {
                positions[i * 3 + axis] = component(buffer, i);
            }
            uvs[i * 2] = component(buffer, i);
            uvs[i * 2 + 1] = component(buffer, i);
            float shade = (buffer.get() & 0xFF) / 255f;
            float glow = (buffer.get() & 0xFF) / 255f;
            colors[i] = grey(shade + (1 - shade) * glow);
            rise = Math.max(rise, positions[i * 3 + 1]);
        }
        int[] triangles = new int[(int) triangleCount * 3];
        for (int i = 0; i < triangles.length; i++) {
            int index = buffer.getShort() & 0xFFFF;
            if (index >= vertices) {
                throw new IOException("HRN1 triangle " + i / 3 + " points at vertex " + index + " of " + vertices);
            }
            triangles[i] = index;
        }
        return new HatMesh(positions, uvs, colors, triangles, rise);
    }

    private static float component(ByteBuffer buffer, int vertex) throws IOException {
        float value = buffer.getFloat();
        if (Float.isNaN(value) || Float.isInfinite(value) || Math.abs(value) > 2) {
            throw new IOException("HRN1 vertex " + vertex + " has an out-of-range value " + value);
        }
        return value;
    }

    private static int grey(float value) {
        int k = Math.round(Math.max(0f, Math.min(1f, value)) * 255f);
        return 0xFF000000 | k << 16 | k << 8 | k;
    }

    public int vertexCount() {
        return colors.length;
    }

    public int triangleCount() {
        return triangles.length / 3;
    }

    /** Blocks above the head top that the mesh reaches. */
    public float rise() {
        return rise;
    }

    /** Emits every triangle in head-part space at the given size, each as a quad repeating its last vertex. */
    void emit(QuadSink sink, float size) {
        for (int t = 0; t < triangles.length; t += 3) {
            for (int corner = 0; corner < 4; corner++) {
                int i = triangles[t + Math.min(corner, 2)];
                sink.vertex(positions[i * 3] * size, -0.5f - positions[i * 3 + 1] * size, positions[i * 3 + 2] * size,
                        uvs[i * 2], uvs[i * 2 + 1], colors[i]);
            }
        }
    }
}
