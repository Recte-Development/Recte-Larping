package cc.recte.module.impl.cosmetic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A sword skin model in the KNM1 format, big-endian: magic "KNM1", the length of a UTF-8 JSON header, the header,
 * then each part's vertices in header order. A vertex is x, y, z, u, v, nx, ny, nz; four make a quad. The header
 * holds the version (3 for knives, 4 for novelty models), the source scale, the root and arm motion, an optional
 * 60 fps arm clearance track, and per part its name, pivot, float count, whether the finish coats it, and its own
 * equip, inspect and attack tracks. A track frame is a translation and a unit quaternion.
 */
public final class KnifeMesh {
    private static final int MAGIC = 0x4B4E4D31;
    private static final int MAX_METADATA = 1 << 20;
    private static final int FLOATS_PER_VERTEX = 8;
    private static final int FLOATS_PER_QUAD = 4 * FLOATS_PER_VERTEX;
    private static final Set<String> KNIFE_PARTS = new HashSet<String>(
            Arrays.asList("body", "safe", "blade", "bite", "latch"));
    private static final Set<String> NOVELTY_PARTS = new HashSet<String>(Arrays.asList("body", "case", "swivel"));
    private static final List<Set<String>> KNIFE_ASSEMBLIES = Arrays.asList(parts("body", "blade"),
            parts("safe", "blade", "bite", "latch"));
    private static final List<Set<String>> NOVELTY_ASSEMBLIES = Arrays.asList(parts("body", "case"),
            parts("body", "swivel"), parts("body"));
    /** The frames of an arm clearance track only move the arm, and only this far. */
    private static final float MAX_CLEARANCE_SQUARED = 0.0484f;

    final List<Part> parts;
    final float scale;
    final Motion root;
    final Motion arm;
    /** Null when the model has none. */
    final Motion armFit;

    private KnifeMesh(List<Part> parts, float scale, Motion root, Motion arm, Motion armFit) {
        this.parts = Collections.unmodifiableList(parts);
        this.scale = scale;
        this.root = root;
        this.arm = arm;
        this.armFit = armFit;
    }

    static KnifeMesh parse(byte[] data) throws IOException {
        if (data.length < 8) {
            throw new EOFException("Truncated knife mesh header");
        }
        ByteBuffer buffer = ByteBuffer.wrap(data);
        if (buffer.getInt() != MAGIC) {
            throw new IOException("Invalid knife mesh header");
        }
        int metadataLength = buffer.getInt();
        if (metadataLength < 2 || metadataLength > MAX_METADATA) {
            throw new IOException("Invalid knife metadata length");
        }
        if (buffer.remaining() < metadataLength) {
            throw new EOFException("Truncated knife metadata");
        }
        String json = new String(data, 8, metadataLength, StandardCharsets.UTF_8);
        buffer.position(8 + metadataLength);
        try {
            return read(new JsonParser().parse(json).getAsJsonObject(), buffer);
        } catch (JsonParseException | IllegalStateException | IllegalArgumentException | ClassCastException
                 | UnsupportedOperationException e) {
            throw new IOException("Malformed knife mesh", e);
        }
    }

    private static KnifeMesh read(JsonObject header, ByteBuffer buffer) throws IOException {
        int version = member(header, "version").getAsInt();
        if (version != 3 && version != 4) {
            throw new IOException("Unsupported mesh version");
        }
        Set<String> allowed = version == 4 ? NOVELTY_PARTS : KNIFE_PARTS;
        List<Part> parts = new ArrayList<Part>();
        Set<String> names = new HashSet<String>();
        for (JsonElement element : member(header, "parts").getAsJsonArray()) {
            JsonObject part = element.getAsJsonObject();
            String name = member(part, "name").getAsString();
            if (!allowed.contains(name) || !names.add(name)) {
                throw new IOException("Invalid or duplicate knife part: " + name);
            }
            JsonArray pivot = member(part, "pivot").getAsJsonArray();
            if (pivot.size() != 3) {
                throw new IOException("Invalid pivot");
            }
            int floats = member(part, "vertices").getAsInt();
            if (floats <= 0 || floats % FLOATS_PER_QUAD != 0 || floats > 2000000) {
                throw new IOException("Invalid quad count");
            }
            if (buffer.remaining() < floats * 4) {
                throw new EOFException("Truncated knife mesh vertices");
            }
            float[] vertices = new float[floats];
            for (int i = 0; i < floats; i++) {
                vertices[i] = buffer.getFloat();
                if (!finite(vertices[i]) || Math.abs(vertices[i]) > 4) {
                    throw new IOException("Invalid vertex");
                }
            }
            float pivotX = pivot.get(0).getAsFloat();
            float pivotY = pivot.get(1).getAsFloat();
            float pivotZ = pivot.get(2).getAsFloat();
            if (!finite(pivotX + pivotY + pivotZ)
                    || Math.max(Math.abs(pivotX), Math.max(Math.abs(pivotY), Math.abs(pivotZ))) > 2) {
                throw new IOException("Invalid pivot coordinate");
            }
            int[] white = new int[floats / FLOATS_PER_VERTEX];
            Arrays.fill(white, 0xFFFFFFFF);
            parts.add(new Part(name, pivotX, pivotY, pivotZ, vertices, finishUv(vertices), white,
                    member(part, "tint").getAsBoolean(), track(part, "equip"), track(part, "inspect"),
                    track(part, "attack")));
        }
        if (buffer.hasRemaining()) {
            throw new IOException("Unexpected knife mesh trailer");
        }
        if (!(version == 4 ? NOVELTY_ASSEMBLIES : KNIFE_ASSEMBLIES).contains(names)) {
            throw new IOException("Incomplete knife assembly");
        }
        float scale = member(header, "scale").getAsFloat();
        if (!finite(scale) || scale < 0.1f || scale > 2) {
            throw new IOException("Invalid source scale");
        }
        Motion root = motion(member(header, "root").getAsJsonObject());
        Motion arm = motion(member(header, "arm").getAsJsonObject());
        Motion armFit = header.has("arm_fit") ? clearance(member(header, "arm_fit").getAsJsonObject()) : null;
        return new KnifeMesh(parts, scale, root, arm, armFit);
    }

    private static JsonElement member(JsonObject object, String key) throws IOException {
        JsonElement value = object.get(key);
        if (value == null || value.isJsonNull()) {
            throw new IOException("Malformed knife mesh: no " + key);
        }
        return value;
    }

    private static Motion motion(JsonObject motion) throws IOException {
        return new Motion(track(motion, "idle"), track(motion, "equip"), track(motion, "inspect"),
                track(motion, "attack"));
    }

    private static Motion clearance(JsonObject json) throws IOException {
        Motion motion = motion(json);
        for (float[][] track : new float[][][] {motion.idle, motion.equip, motion.inspect, motion.attack}) {
            for (float[] frame : track) {
                if (frame[0] * frame[0] + frame[1] * frame[1] + frame[2] * frame[2] > MAX_CLEARANCE_SQUARED
                        || frame[3] != 0 || frame[4] != 0 || frame[5] != 0 || frame[6] != 1) {
                    throw new IOException("Invalid native arm clearance offset");
                }
            }
        }
        return motion;
    }

    private static float[][] track(JsonObject owner, String name) throws IOException {
        JsonArray frames = member(owner, name).getAsJsonArray();
        if (frames.size() < (name.equals("idle") ? 1 : 2) || frames.size() > 600) {
            throw new IOException("Invalid track length");
        }
        float[][] track = new float[frames.size()][7];
        for (int i = 0; i < track.length; i++) {
            JsonArray values = frames.get(i).getAsJsonArray();
            if (values.size() != 7) {
                throw new IOException("Invalid transform");
            }
            for (int v = 0; v < 7; v++) {
                track[i][v] = values.get(v).getAsFloat();
                if (!finite(track[i][v]) || Math.abs(track[i][v]) > 4) {
                    throw new IOException("Invalid transform value");
                }
            }
            float[] f = track[i];
            if (Math.abs(f[3] * f[3] + f[4] * f[4] + f[5] * f[5] + f[6] * f[6] - 1) > 0.001) {
                throw new IOException("Invalid rotation");
            }
        }
        return track;
    }

    /**
     * Planar coordinates for the finish: x and y over the part's bounds, divided by the longer side so the pattern
     * keeps its aspect.
     */
    private static float[] finishUv(float[] vertices) {
        float minX = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < vertices.length; i += FLOATS_PER_VERTEX) {
            minX = Math.min(minX, vertices[i]);
            maxX = Math.max(maxX, vertices[i]);
            minY = Math.min(minY, vertices[i + 1]);
            maxY = Math.max(maxY, vertices[i + 1]);
        }
        float extent = Math.max(1e-4f, Math.max(maxX - minX, maxY - minY));
        float[] uv = new float[vertices.length / 4];
        for (int i = 0; i < vertices.length; i += FLOATS_PER_VERTEX) {
            uv[i / 4] = (vertices[i] - minX) / extent;
            uv[i / 4 + 1] = (vertices[i + 1] - minY) / extent;
        }
        return uv;
    }

    private static Set<String> parts(String... names) {
        return new HashSet<String>(Arrays.asList(names));
    }

    private static boolean finite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }

    /**
     * Bakes the finish's shading from the knife's albedo, given as row-major ARGB pixels: faces turned toward the
     * viewer and brighter texels read lighter, relative to the part's 95th-percentile brightness.
     */
    KnifeMesh shaded(int width, int height, int[] argb) {
        List<Part> shaded = new ArrayList<Part>(parts.size());
        for (Part part : parts) {
            if (!part.tint) {
                shaded.add(part);
                continue;
            }
            float[] v = part.vertices;
            float[] luminance = new float[v.length / FLOATS_PER_VERTEX];
            for (int i = 0; i < luminance.length; i++) {
                int px = Math.max(0, Math.min(width - 1, (int) (v[i * FLOATS_PER_VERTEX + 3] * width)));
                int py = Math.max(0, Math.min(height - 1, (int) (v[i * FLOATS_PER_VERTEX + 4] * height)));
                int pixel = argb[py * width + px];
                luminance[i] = 0.2126f * (pixel >>> 16 & 0xFF) + 0.7152f * (pixel >>> 8 & 0xFF)
                        + 0.0722f * (pixel & 0xFF);
            }
            float[] sorted = luminance.clone();
            Arrays.sort(sorted);
            float bright = Math.max(1, sorted[(int) ((sorted.length - 1) * 0.95)]);
            int[] colors = new int[luminance.length];
            for (int i = 0; i < colors.length; i++) {
                float facing = Math.abs(v[i * FLOATS_PER_VERTEX + 7]);
                float grey = (0.58f + 0.42f * facing * facing * facing)
                        * (0.84f + 0.16f * Math.max(0, Math.min(1, luminance[i] / bright)));
                int k = Math.max(0, Math.min(255, Math.round(255 * grey)));
                colors[i] = 0xFF000000 | k << 16 | k << 8 | k;
            }
            shaded.add(new Part(part.name, part.pivotX, part.pivotY, part.pivotZ, v, part.finishUv, colors, true,
                    part.equip, part.inspect, part.attack));
        }
        return new KnifeMesh(shaded, scale, root, arm, armFit);
    }

    /** This mesh with the owner's part of that name appended, for a variant that reuses it. */
    KnifeMesh sharing(KnifeMesh owner, String name) throws IOException {
        if (owner == null) {
            throw new IOException("Missing owner of shared knife part " + name);
        }
        Part shared = owner.part(name);
        if (shared == null) {
            throw new IOException("Missing shared knife part " + name);
        }
        if (part(name) != null) {
            throw new IOException("Duplicate shared knife part " + name);
        }
        List<Part> combined = new ArrayList<Part>(parts);
        combined.add(shared);
        return new KnifeMesh(combined, scale, root, arm, armFit);
    }

    private Part part(String name) {
        for (Part part : parts) {
            if (part.name.equals(name)) {
                return part;
            }
        }
        return null;
    }

    int vertexCount() {
        int count = 0;
        for (Part part : parts) {
            count += part.vertices.length / FLOATS_PER_VERTEX;
        }
        return count;
    }

    /** The order a quad's corners are emitted in: reversed after the first for a mirrored part, to keep its winding. */
    static int corner(int mirror, int k) {
        return mirror < 0 && k != 0 ? 4 - k : k;
    }

    /** A motion's tracks by stage: idle, equip, inspect, attack. */
    static final class Motion {
        final float[][] idle;
        final float[][] equip;
        final float[][] inspect;
        final float[][] attack;

        Motion(float[][] idle, float[][] equip, float[][] inspect, float[][] attack) {
            this.idle = idle;
            this.equip = equip;
            this.inspect = inspect;
            this.attack = attack;
        }

        float[][] track(int stage) {
            switch (stage) {
                case KnifeAnimator.EQUIP:
                    return equip;
                case KnifeAnimator.INSPECT:
                    return inspect;
                case KnifeAnimator.ATTACK:
                    return attack;
                default:
                    return idle;
            }
        }
    }

    static final class Part {
        final String name;
        final float pivotX;
        final float pivotY;
        final float pivotZ;
        final float[] vertices;
        /** Two per vertex: see {@link #finishUv}. */
        final float[] finishUv;
        /** One per vertex: the baked finish shading, white until {@link #shaded}. */
        final int[] finishColor;
        final boolean tint;
        final float[][] equip;
        final float[][] inspect;
        final float[][] attack;

        Part(String name, float pivotX, float pivotY, float pivotZ, float[] vertices, float[] finishUv,
             int[] finishColor, boolean tint, float[][] equip, float[][] inspect, float[][] attack) {
            this.name = name;
            this.pivotX = pivotX;
            this.pivotY = pivotY;
            this.pivotZ = pivotZ;
            this.vertices = vertices;
            this.finishUv = finishUv;
            this.finishColor = finishColor;
            this.tint = tint;
            this.equip = equip;
            this.inspect = inspect;
            this.attack = attack;
        }

        /** Null for the idle stage, where parts rest at their modeled position. */
        float[][] track(int stage) {
            switch (stage) {
                case KnifeAnimator.EQUIP:
                    return equip;
                case KnifeAnimator.INSPECT:
                    return inspect;
                case KnifeAnimator.ATTACK:
                    return attack;
                default:
                    return null;
            }
        }

        /** The part with its own texture, x mirrored by the factor. */
        void emit(LitQuadSink sink, int mirror) {
            for (int quad = 0; quad < vertices.length; quad += FLOATS_PER_QUAD) {
                for (int k = 0; k < 4; k++) {
                    int i = quad + corner(mirror, k) * FLOATS_PER_VERTEX;
                    sink.vertex(mirror * vertices[i], vertices[i + 1], vertices[i + 2], vertices[i + 3],
                            vertices[i + 4], 0xFFFFFFFF, mirror * vertices[i + 5], vertices[i + 6], vertices[i + 7]);
                }
            }
        }

        /** The enchantment glint pass: the glint texture is mapped by position across the part. */
        void emitGlint(LitQuadSink sink, int mirror) {
            for (int quad = 0; quad < vertices.length; quad += FLOATS_PER_QUAD) {
                for (int k = 0; k < 4; k++) {
                    int i = quad + corner(mirror, k) * FLOATS_PER_VERTEX;
                    float x = mirror * vertices[i];
                    sink.vertex(x, vertices[i + 1], vertices[i + 2], x, vertices[i + 1], 0xFFFFFFFF,
                            mirror * vertices[i + 5], vertices[i + 6], vertices[i + 7]);
                }
            }
        }
    }
}
