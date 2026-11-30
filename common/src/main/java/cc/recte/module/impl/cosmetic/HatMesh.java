package cc.recte.module.impl.cosmetic;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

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
    /** Each vertex's color in the glow pass: its glow byte, brightened toward the tips. */
    final int[] glowColors;
    final int[] triangles;
    /** Triangles with a glowing corner, which the glow pass draws again. */
    final int[] glowTriangles;
    private final float rise;
    private final float centerZ;

    private HatMesh(float[] positions, float[] uvs, int[] colors, int[] glowColors, int[] triangles,
            int[] glowTriangles, float rise, float centerZ) {
        this.positions = positions;
        this.uvs = uvs;
        this.colors = colors;
        this.glowColors = glowColors;
        this.triangles = triangles;
        this.glowTriangles = glowTriangles;
        this.rise = rise;
        this.centerZ = centerZ;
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
            return parse(bytes.toByteArray(), false);
        } catch (IOException e) {
            throw new IOException("Could not read hat mesh " + resource, e);
        } finally {
            in.close();
        }
    }

    /** Parses a mesh; with requireGlow, one without a glowing triangle is rejected, as the horns need tips. */
    public static HatMesh parse(byte[] data, boolean requireGlow) throws IOException {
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
        int[] glowColors = new int[vertices];
        boolean[] glowing = new boolean[vertices];
        float rise = 0;
        float sumZ = 0;
        for (int i = 0; i < vertices; i++) {
            for (int axis = 0; axis < 3; axis++) {
                positions[i * 3 + axis] = component(buffer, i);
            }
            uvs[i * 2] = component(buffer, i);
            uvs[i * 2 + 1] = component(buffer, i);
            float shade = (buffer.get() & 0xFF) / 255f;
            float glow = (buffer.get() & 0xFF) / 255f;
            colors[i] = grey(shade + (1 - shade) * glow);
            glowColors[i] = grey((float) Math.pow(glow, 1.2) * 0.9f);
            glowing[i] = glow > 0;
            rise = Math.max(rise, positions[i * 3 + 1]);
            sumZ += positions[i * 3 + 2];
        }
        int[] triangles = new int[(int) triangleCount * 3];
        for (int i = 0; i < triangles.length; i++) {
            int index = buffer.getShort() & 0xFFFF;
            if (index >= vertices) {
                throw new IOException("HRN1 triangle " + i / 3 + " points at vertex " + index + " of " + vertices);
            }
            triangles[i] = index;
        }
        int glowCount = 0;
        int[] glowTriangles = new int[triangles.length];
        for (int t = 0; t < triangles.length; t += 3) {
            if (glowing[triangles[t]] || glowing[triangles[t + 1]] || glowing[triangles[t + 2]]) {
                System.arraycopy(triangles, t, glowTriangles, glowCount, 3);
                glowCount += 3;
            }
        }
        if (requireGlow && glowCount == 0) {
            throw new IOException("HRN1 mesh has no glowing tips");
        }
        return new HatMesh(positions, uvs, colors, glowColors, triangles, Arrays.copyOf(glowTriangles, glowCount),
                rise, sumZ / vertices);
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

    /** The mean depth of its vertices, where the horns' fire burns. */
    public float centerZ() {
        return centerZ;
    }

    /** Emits every triangle in head-part space at the given size, each as a quad repeating its last vertex. */
    void emit(QuadSink sink, float size) {
        emit(sink, size, triangles, colors, 0xFFFFFFFF);
    }

    /** As {@link #emit(QuadSink, float)}, with the baked grey scaled channel by channel by tint, rounded. */
    void emitTinted(QuadSink sink, float size, int tint) {
        emit(sink, size, triangles, colors, tint);
    }

    /** The glowing triangles again in their glow colors, for an additive glow pass. */
    void emitGlow(QuadSink sink, float size) {
        emit(sink, size, glowTriangles, glowColors, 0xFFFFFFFF);
    }

    private void emit(QuadSink sink, float size, int[] indices, int[] palette, int tint) {
        for (int t = 0; t < indices.length; t += 3) {
            for (int corner = 0; corner < 4; corner++) {
                int i = indices[t + Math.min(corner, 2)];
                int color = tint == 0xFFFFFFFF ? palette[i] : tinted(palette[i] & 0xFF, tint);
                sink.vertex(positions[i * 3] * size, -0.5f - positions[i * 3 + 1] * size, positions[i * 3 + 2] * size,
                        uvs[i * 2], uvs[i * 2 + 1], color);
            }
        }
    }

    /** White keeps the grey exactly; another tint scales it by tint/255 per channel, rounded to nearest. */
    static int tinted(int grey, int tint) {
        return 0xFF000000 | ((tint >> 16 & 0xFF) * grey + 127) / 255 << 16
                | ((tint >> 8 & 0xFF) * grey + 127) / 255 << 8 | ((tint & 0xFF) * grey + 127) / 255;
    }
}
