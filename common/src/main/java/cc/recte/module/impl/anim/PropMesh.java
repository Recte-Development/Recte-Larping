package cc.recte.module.impl.anim;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/**
 * A prop model in the reference's "LPM1" format: up to four parts of quantized triangles, copied per instance and
 * optionally mirrored across x = 0, textured by planar projection into the prop's small albedo atlas and shaded
 * per vertex from a fixed light. Coordinates are in blocks.
 */
public final class PropMesh {
    private static final int MAGIC = 0x4C504D31;
    private static final int MAX_FILE_BYTES = 262144;
    private static final int MAX_PAYLOAD_BYTES = 1048576;
    private static final int MAX_TRIANGLES = 16384;
    private static final int MAX_VERTICES = 16384;
    private static final int MAX_PARTS = 4;
    private static final int MAX_INSTANCES = 8;
    private static final int MAX_MATERIALS = 32;
    private static final float MAX_COORDINATE = 8f;
    /** Faces meeting at a sharper angle than 40 degrees keep a hard edge. */
    private static final float SMOOTHING_COS = (float) Math.cos(Math.toRadians(40.0));
    private static final float[] LIGHT = normalize(0.35f, 0.85f, -0.4f);

    private final List<Part> parts;

    private PropMesh(List<Part> parts) {
        this.parts = parts;
    }

    public List<Part> parts() {
        return parts;
    }

    public int triangles() {
        int triangles = 0;
        for (Part part : parts) {
            triangles += part.triangles();
        }
        return triangles;
    }

    /** Reads a whole file; the stream is not closed. */
    public static PropMesh read(InputStream in) throws IOException {
        byte[] file = readAtMost(in, MAX_FILE_BYTES + 1);
        if (file.length < 8 || file.length > MAX_FILE_BYTES) {
            throw new IOException("Prop mesh is " + file.length + " bytes; expected 8 to " + MAX_FILE_BYTES);
        }
        DataInputStream header = new DataInputStream(new ByteArrayInputStream(file, 0, 8));
        if (header.readInt() != MAGIC) {
            throw new IOException("Not an LPM1 prop mesh");
        }
        int size = header.readInt();
        if (size < 1 || size > MAX_PAYLOAD_BYTES) {
            throw new IOException("Prop mesh payload size " + size + " is out of range");
        }
        DataInputStream data = new DataInputStream(new ByteArrayInputStream(inflate(file, size)));
        try {
            Material[] materials = new Material[data.readUnsignedByte()];
            if (materials.length < 1 || materials.length > MAX_MATERIALS) {
                throw new IOException("Prop mesh has " + materials.length + " materials");
            }
            for (int i = 0; i < materials.length; i++) {
                int kind = data.readUnsignedByte();
                if (kind > 3 || data.readUnsignedByte() != 0) {
                    throw new IOException("Prop material " + i + " is invalid");
                }
                materials[i] = new Material(kind, finite(data.readFloat()), finite(data.readFloat()),
                        finite(data.readFloat()), finite(data.readFloat()));
            }
            int partCount = data.readUnsignedByte();
            if (partCount < 1 || partCount > MAX_PARTS) {
                throw new IOException("Prop mesh has " + partCount + " parts");
            }
            List<Part> parts = new ArrayList<Part>(partCount);
            int triangles = 0;
            for (int i = 0; i < partCount; i++) {
                Part part = readPart(data, materials);
                triangles += part.triangles();
                if (triangles > MAX_TRIANGLES) {
                    throw new IOException("Prop mesh has more than " + MAX_TRIANGLES + " triangles");
                }
                parts.add(part);
            }
            if (data.read() != -1) {
                throw new IOException("Prop mesh has data after its last part");
            }
            return new PropMesh(Collections.unmodifiableList(parts));
        } catch (EOFException e) {
            throw new IOException("Prop mesh payload ends early", e);
        }
    }

    private static byte[] readAtMost(InputStream in, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int read;
        while (out.size() < limit && (read = in.read(chunk, 0, Math.min(chunk.length, limit - out.size()))) != -1) {
            out.write(chunk, 0, read);
        }
        return out.toByteArray();
    }

    private static byte[] inflate(byte[] file, int size) throws IOException {
        byte[] payload = new byte[size];
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(file, 8, file.length - 8);
            int filled = 0;
            while (filled < size && !inflater.finished()) {
                int count = inflater.inflate(payload, filled, size - filled);
                if (count == 0 && (inflater.needsInput() || inflater.needsDictionary())) {
                    break;
                }
                filled += count;
            }
            if (filled != size || !inflater.finished() || inflater.getRemaining() != 0) {
                throw new IOException("Prop mesh payload is truncated or has trailing data");
            }
            return payload;
        } catch (DataFormatException e) {
            throw new IOException("Prop mesh payload is corrupt", e);
        } finally {
            inflater.end();
        }
    }

    private static Part readPart(DataInputStream data, Material[] materials) throws IOException {
        int flags = data.readUnsignedByte();
        if (flags > 1) {
            throw new IOException("Prop part flags " + flags + " are invalid");
        }
        boolean mirrored = flags == 1;
        float[] min = new float[3];
        float[] size = new float[3];
        for (int axis = 0; axis < 3; axis++) {
            min[axis] = coordinate(data.readFloat());
        }
        for (int axis = 0; axis < 3; axis++) {
            size[axis] = coordinate(data.readFloat()) - min[axis];
            if (size[axis] < 0) {
                throw new IOException("Prop part bounds are inverted");
            }
        }
        if (mirrored && min[0] != 0) {
            throw new IOException("A mirrored prop part must start at x = 0");
        }

        int vertexCount = data.readUnsignedShort();
        if (vertexCount < 3 || vertexCount > MAX_VERTICES) {
            throw new IOException("Prop part has " + vertexCount + " vertices");
        }
        float[] positions = new float[vertexCount * 3];
        for (int axis = 0; axis < 3; axis++) {
            int quantized = 0;
            for (int i = 0; i < vertexCount; i++) {
                quantized = (quantized + data.readShort()) & 0xFFFF;
                positions[i * 3 + axis] = min[axis] + quantized / 65535f * size[axis];
            }
        }

        int triangleCount = data.readUnsignedShort();
        if (triangleCount < 1 || triangleCount > MAX_TRIANGLES) {
            throw new IOException("Prop part has " + triangleCount + " triangles");
        }
        int[] corners = new int[triangleCount * 3];
        int previous = 0;
        for (int t = 0; t < triangleCount; t++) {
            int a = previous + data.readShort();
            int b = a + data.readShort();
            int c = a + data.readShort();
            for (int index : new int[]{a, b, c}) {
                if (index < 0 || index >= vertexCount) {
                    throw new IOException("Prop triangle " + t + " uses vertex " + index + " of " + vertexCount);
                }
            }
            corners[t * 3] = a;
            corners[t * 3 + 1] = b;
            corners[t * 3 + 2] = c;
            previous = a;
        }
        int[] triangleMaterials = new int[triangleCount];
        for (int t = 0; t < triangleCount; t++) {
            triangleMaterials[t] = data.readUnsignedByte();
            if (triangleMaterials[t] >= materials.length) {
                throw new IOException("Prop triangle " + t + " uses material " + triangleMaterials[t]);
            }
        }

        int instanceCount = data.readUnsignedByte();
        if (instanceCount < 1 || instanceCount > MAX_INSTANCES) {
            throw new IOException("Prop part has " + instanceCount + " instances");
        }
        float[][] instances = new float[instanceCount][];
        boolean[] instanceMirrored = new boolean[instanceCount];
        for (int i = 0; i < instanceCount; i++) {
            instances[i] = new float[]{coordinate(data.readFloat()), coordinate(data.readFloat()),
                    coordinate(data.readFloat())};
            int instanceFlags = data.readUnsignedByte();
            if (instanceFlags > 1) {
                throw new IOException("Prop instance flags " + instanceFlags + " are invalid");
            }
            instanceMirrored[i] = instanceFlags == 1;
        }
        return expand(positions, corners, triangleMaterials, materials, mirrored, instances, instanceMirrored);
    }

    /**
     * Emits every triangle once per instance, twice for a mirrored part (the copy negated in x with its winding
     * reversed). Vertices on the mirror plane are shared by both copies for smoothing.
     */
    private static Part expand(float[] positions, int[] corners, int[] triangleMaterials, Material[] materials,
                               boolean mirrored, float[][] instances, boolean[] instanceMirrored) throws IOException {
        int vertexCount = positions.length / 3;
        int triangleCount = triangleMaterials.length;
        int copies = mirrored ? 2 : 1;
        int emitted = instances.length * copies * triangleCount * 3;
        float[] vertices = new float[emitted * Part.STRIDE];
        int[] smoothingKeys = new int[emitted];
        int out = 0;
        for (int instance = 0; instance < instances.length; instance++) {
            for (int copy = 0; copy < copies; copy++) {
                boolean flipped = (copy == 1) != instanceMirrored[instance];
                float sign = flipped ? -1f : 1f;
                for (int t = 0; t < triangleCount; t++) {
                    Material material = materials[triangleMaterials[t]];
                    for (int corner = 0; corner < 3; corner++) {
                        int source = corners[t * 3 + (flipped ? (3 - corner) % 3 : corner)];
                        float x = positions[source * 3];
                        float y = positions[source * 3 + 1];
                        float z = positions[source * 3 + 2];
                        int at = out * Part.STRIDE;
                        vertices[at] = x * sign + instances[instance][0];
                        vertices[at + 1] = y + instances[instance][1];
                        vertices[at + 2] = z + instances[instance][2];
                        vertices[at + 3] = material.u(x, y, z);
                        vertices[at + 4] = material.v(x, y, z);
                        boolean onSeam = copy == 1 && x == 0;
                        smoothingKeys[out] = (instance * copies + (onSeam ? 0 : copy)) * vertexCount + source;
                        out++;
                    }
                }
            }
        }
        return new Part(vertices, shades(vertices, smoothingKeys));
    }

    /** Grey levels 0-255 from smoothed normals: ambient 0.5, the fixed light up to 0.38 and sky fill up to 0.12. */
    private static int[] shades(float[] vertices, int[] keys) {
        int triangleCount = keys.length / 3;
        float[] normals = new float[triangleCount * 3];
        Map<Integer, List<Integer>> sharing = new HashMap<Integer, List<Integer>>();
        for (int t = 0; t < triangleCount; t++) {
            int a = t * 3 * Part.STRIDE;
            int b = a + Part.STRIDE;
            int c = b + Part.STRIDE;
            float abX = vertices[b] - vertices[a];
            float abY = vertices[b + 1] - vertices[a + 1];
            float abZ = vertices[b + 2] - vertices[a + 2];
            float acX = vertices[c] - vertices[a];
            float acY = vertices[c + 1] - vertices[a + 1];
            float acZ = vertices[c + 2] - vertices[a + 2];
            normals[t * 3] = abY * acZ - abZ * acY;
            normals[t * 3 + 1] = abZ * acX - abX * acZ;
            normals[t * 3 + 2] = abX * acY - abY * acX;
            for (int corner = 0; corner < 3; corner++) {
                List<Integer> triangles = sharing.get(keys[t * 3 + corner]);
                if (triangles == null) {
                    triangles = new ArrayList<Integer>();
                    sharing.put(keys[t * 3 + corner], triangles);
                }
                triangles.add(t);
            }
        }
        int[] shades = new int[keys.length];
        for (int t = 0; t < triangleCount; t++) {
            float[] face = normalize(normals[t * 3], normals[t * 3 + 1], normals[t * 3 + 2]);
            for (int corner = 0; corner < 3; corner++) {
                float x = 0;
                float y = 0;
                float z = 0;
                for (int other : sharing.get(keys[t * 3 + corner])) {
                    float[] otherFace = normalize(normals[other * 3], normals[other * 3 + 1], normals[other * 3 + 2]);
                    if (otherFace[0] * face[0] + otherFace[1] * face[1] + otherFace[2] * face[2] >= SMOOTHING_COS) {
                        x += normals[other * 3];
                        y += normals[other * 3 + 1];
                        z += normals[other * 3 + 2];
                    }
                }
                float[] normal = normalize(x, y, z);
                float light = 0.5f
                        + 0.38f * Math.max(0f, normal[0] * LIGHT[0] + normal[1] * LIGHT[1] + normal[2] * LIGHT[2])
                        + 0.12f * (0.5f + 0.5f * normal[1]);
                shades[t * 3 + corner] = Math.round(255f * Math.min(1f, light));
            }
        }
        return shades;
    }

    private static float[] normalize(float x, float y, float z) {
        float length = (float) Math.sqrt(x * x + y * y + z * z);
        return length < 1.0E-12f ? new float[]{0f, 1f, 0f} : new float[]{x / length, y / length, z / length};
    }

    private static float finite(float value) throws IOException {
        if (Float.isNaN(value) || Float.isInfinite(value)) {
            throw new IOException("Prop mesh value " + value + " is not finite");
        }
        return value;
    }

    private static float coordinate(float value) throws IOException {
        if (Float.isNaN(value) || Math.abs(value) > MAX_COORDINATE) {
            throw new IOException("Prop mesh coordinate " + value + " is out of range");
        }
        return value;
    }

    /** Triangles: three vertices of {@link #STRIDE} floats (x, y, z, u, v) each, with a grey shade per vertex. */
    public static final class Part {
        public static final int STRIDE = 5;
        private final float[] vertices;
        private final int[] shades;

        Part(float[] vertices, int[] shades) {
            this.vertices = vertices;
            this.shades = shades;
        }

        public float[] vertices() {
            return vertices;
        }

        /** 0-255 per vertex. */
        public int[] shades() {
            return shades;
        }

        public int triangles() {
            return shades.length / 3;
        }
    }

    /** Planar texture projection: kind 0 is one texel, 1 projects z/y, 2 z/x and 3 x/y. */
    private static final class Material {
        private final int kind;
        private final float uScale;
        private final float uOffset;
        private final float vScale;
        private final float vOffset;

        Material(int kind, float uScale, float uOffset, float vScale, float vOffset) {
            this.kind = kind;
            this.uScale = uScale;
            this.uOffset = uOffset;
            this.vScale = vScale;
            this.vOffset = vOffset;
        }

        float u(float x, float y, float z) throws IOException {
            return inAtlas(uScale * (kind == 3 ? x : kind == 0 ? 0f : z) + uOffset);
        }

        float v(float x, float y, float z) throws IOException {
            return inAtlas(vScale * (kind == 2 ? x : kind == 0 ? 0f : y) + vOffset);
        }

        private static float inAtlas(float coordinate) throws IOException {
            if (!(coordinate >= -1.0E-4f && coordinate <= 1.0001f)) {
                throw new IOException("Prop texture coordinate " + coordinate + " is outside the atlas");
            }
            return Math.max(0f, Math.min(1f, coordinate));
        }
    }
}
