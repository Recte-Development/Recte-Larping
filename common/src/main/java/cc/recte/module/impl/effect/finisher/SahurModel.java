package cc.recte.module.impl.effect.finisher;

import cc.recte.Recte;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The Tung Tung Tung Sahur model, read on first use from the SAH1 mesh in {@code assets/recte/effects/sahur} (see
 * the NOTICE there). SAH1 is big-endian: the magic "SAH1", a vertex count (a multiple of 3, at most 9000), then per
 * vertex x, y, z within half a block of the origin, u and v in 0..1 and an opaque ARGB color with the lighting
 * baked in. Each three vertices make a triangle, wound counter-clockwise seen from outside. The model stands 0.6
 * blocks tall, facing +Z, its right hand holding a bat at -X.
 */
final class SahurModel {
    private static final Logger LOGGER = LogManager.getLogger(Recte.NAME);
    private static final String RESOURCE = "/assets/recte/effects/sahur/mesh.bin";
    private static final int MAGIC = 0x53414831;
    /** Where the caps closing a seam sample the texture: a plain stretch of skin. */
    private static final float CAP_U = 0.58f;
    private static final float CAP_V = 0.52f;
    /** The caps' shading against the color of the surface they close. */
    private static final float CAP_SHADE = 0.72f;
    /** The arms as tubes from the shoulders down to the wrists: heights, then each arm's x, and their shared z. */
    private static final double[] ARM_Y = {0.096, 0.035, -0.005, -0.045, -0.08, -0.104};
    private static final double[] RIGHT_ARM_X = {-0.031, -0.038, -0.039, -0.036, -0.025, -0.014};
    private static final double[] LEFT_ARM_X = {0.09, 0.095, 0.095, 0.088, 0.074, 0.062};
    private static final double[] ARM_Z = {-0.067, -0.063, -0.052, -0.039, -0.035, -0.05};

    private static SahurModel model;
    private static boolean broken;
    private static Split batArm;
    private static Split limbs;

    /** Five floats per vertex: x, y, z, u, v. */
    final float[] vertices;
    final int[] colors;
    final float minY;
    final float height;

    private SahurModel(float[] vertices, int[] colors, float minY, float height) {
        this.vertices = vertices;
        this.colors = colors;
        this.minY = minY;
        this.height = height;
    }

    /** The bundled model, or null if it does not load, which is logged once. */
    static SahurModel get() {
        if (model == null && !broken) {
            try (InputStream in = SahurModel.class.getResourceAsStream(RESOURCE)) {
                if (in == null) {
                    throw new IOException("Missing " + RESOURCE);
                }
                model = read(in);
            } catch (IOException e) {
                broken = true;
                LOGGER.warn("Could not load the Sahur model; KillFX's Tung Tung styles play without him", e);
            }
        }
        return model;
    }

    /** The model in two parts: 1 is the right arm and its bat, 0 the rest. Null if the model does not load. */
    static Split batArm() {
        if (batArm == null && get() != null) {
            batArm = split(model, false);
        }
        return batArm;
    }

    /**
     * The model in five parts for dancing: 1 and 2 the right and left arms, 3 and 4 the right and left legs, 0 the
     * body and head. The bat below the right hand is left out. Null if the model does not load.
     */
    static Split limbs() {
        if (limbs == null && get() != null) {
            limbs = split(model, true);
        }
        return limbs;
    }

    static SahurModel read(InputStream stream) throws IOException {
        DataInputStream in = new DataInputStream(stream);
        try {
            if (in.readInt() != MAGIC) {
                throw new IOException("Not a SAH1 mesh");
            }
            int count = in.readInt();
            if (count < 3 || count > 9000 || count % 3 != 0) {
                throw new IOException("Invalid SAH1 vertex count " + count);
            }
            float[] vertices = new float[count * 5];
            int[] colors = new int[count];
            float minY = Float.POSITIVE_INFINITY;
            float maxY = Float.NEGATIVE_INFINITY;
            for (int v = 0; v < count; v++) {
                for (int axis = 0; axis < 5; axis++) {
                    float value = in.readFloat();
                    boolean valid = axis < 3 ? Math.abs(value) <= 0.5f : value >= 0f && value <= 1f;
                    if (!valid) {
                        throw new IOException("Invalid SAH1 " + (axis < 3 ? "position " : "texture coordinate ")
                                + value + " at vertex " + v);
                    }
                    vertices[v * 5 + axis] = value;
                }
                minY = Math.min(minY, vertices[v * 5 + 1]);
                maxY = Math.max(maxY, vertices[v * 5 + 1]);
                colors[v] = in.readInt();
                if (colors[v] >>> 24 != 0xFF) {
                    throw new IOException("SAH1 color at vertex " + v + " is not opaque");
                }
            }
            if (in.read() != -1) {
                throw new IOException("SAH1 mesh has data after its " + count + " vertices");
            }
            if (maxY - minY < 0.001f) {
                throw new IOException("SAH1 mesh is flat");
            }
            return new SahurModel(vertices, colors, minY, maxY - minY);
        } catch (EOFException e) {
            throw new IOException("SAH1 mesh is cut short", e);
        }
    }

    /**
     * Sorts the triangles into parts by their centroid and height span, dropping those of a negative part, and
     * moves a triangle whose three neighbours all agree on another part over to theirs. Every edge between two
     * parts gets a cap on each side, a triangle to the middle of its seam loop in a shaded skin tone, so a part can
     * turn away from its neighbour without opening a hole.
     */
    private static Split split(SahurModel model, boolean limbs) {
        float[] vertices = model.vertices;
        int faces = model.colors.length / 3;
        int[] part = new int[faces];
        Map<Edge, List<int[]>> edges = new HashMap<Edge, List<int[]>>();
        Map<Long, Integer> firstAt = new HashMap<Long, Integer>();
        for (int face = 0; face < faces; face++) {
            double x = 0;
            double y = 0;
            double z = 0;
            double low = 1;
            double high = -1;
            for (int corner = 0; corner < 3; corner++) {
                int at = (face * 3 + corner) * 5;
                x += vertices[at] / 3.0;
                y += vertices[at + 1] / 3.0;
                z += vertices[at + 2] / 3.0;
                low = Math.min(low, vertices[at + 1]);
                high = Math.max(high, vertices[at + 1]);
            }
            part[face] = limbs ? limb(x, y, z, high - low) : batArm(x, y, z);
            for (int corner = 0; corner < 3; corner++) {
                int from = face * 3 + corner;
                int to = face * 3 + (corner + 1) % 3;
                long a = key(vertices, from);
                long b = key(vertices, to);
                if (!firstAt.containsKey(a)) {
                    firstAt.put(a, from);
                }
                if (!firstAt.containsKey(b)) {
                    firstAt.put(b, to);
                }
                if (a != b) {
                    Edge edge = new Edge(a, b);
                    List<int[]> uses = edges.get(edge);
                    if (uses == null) {
                        uses = new ArrayList<int[]>(2);
                        edges.put(edge, uses);
                    }
                    uses.add(new int[] {face, from, to});
                }
            }
        }

        List<Set<Integer>> neighbours = new ArrayList<Set<Integer>>(faces);
        for (int face = 0; face < faces; face++) {
            neighbours.add(new HashSet<Integer>());
        }
        for (List<int[]> uses : edges.values()) {
            if (uses.size() == 2) {
                neighbours.get(uses.get(0)[0]).add(uses.get(1)[0]);
                neighbours.get(uses.get(1)[0]).add(uses.get(0)[0]);
            }
        }
        int[] smoothed = part.clone();
        for (int face = 0; face < faces; face++) {
            Set<Integer> around = neighbours.get(face);
            if (part[face] < 0 || around.size() != 3) {
                continue;
            }
            int other = part[around.iterator().next()];
            boolean alone = true;
            for (int neighbour : around) {
                alone &= part[neighbour] == other && other != part[face];
            }
            if (alone) {
                smoothed[face] = other;
            }
        }
        part = smoothed;

        List<int[]> seamSides = new ArrayList<int[]>();
        Map<Long, Set<Long>> seamLinks = new HashMap<Long, Set<Long>>();
        for (Map.Entry<Edge, List<int[]>> entry : edges.entrySet()) {
            List<int[]> uses = entry.getValue();
            if (uses.size() != 2 || part[uses.get(0)[0]] == part[uses.get(1)[0]]) {
                continue;
            }
            for (int[] use : uses) {
                if (part[use[0]] >= 0) {
                    seamSides.add(use);
                }
            }
            link(seamLinks, entry.getKey().low, entry.getKey().high);
            link(seamLinks, entry.getKey().high, entry.getKey().low);
        }
        Map<Long, float[]> loopMiddle = new HashMap<Long, float[]>();
        for (Long start : seamLinks.keySet()) {
            if (loopMiddle.containsKey(start)) {
                continue;
            }
            List<Long> loop = new ArrayList<Long>();
            ArrayDeque<Long> queue = new ArrayDeque<Long>();
            Set<Long> seen = new HashSet<Long>();
            queue.add(start);
            seen.add(start);
            while (!queue.isEmpty()) {
                Long at = queue.removeFirst();
                loop.add(at);
                for (Long next : seamLinks.get(at)) {
                    if (seen.add(next)) {
                        queue.addLast(next);
                    }
                }
            }
            float[] middle = new float[3];
            for (Long at : loop) {
                int vertex = firstAt.get(at);
                for (int axis = 0; axis < 3; axis++) {
                    middle[axis] += vertices[vertex * 5 + axis] / loop.size();
                }
            }
            for (Long at : loop) {
                loopMiddle.put(at, middle);
            }
        }

        int kept = 0;
        for (int face = 0; face < faces; face++) {
            if (part[face] >= 0) {
                kept += 3;
            }
        }
        int total = kept + seamSides.size() * 3;
        float[] outVertices = new float[total * 5];
        int[] outColors = new int[total];
        int[] outParts = new int[total];
        int next = 0;
        for (int vertex = 0; vertex < model.colors.length; vertex++) {
            if (part[vertex / 3] >= 0) {
                System.arraycopy(vertices, vertex * 5, outVertices, next * 5, 5);
                outColors[next] = model.colors[vertex];
                outParts[next++] = part[vertex / 3];
            }
        }
        for (int[] side : seamSides) {
            int from = side[1];
            int to = side[2];
            float[] middle = loopMiddle.get(key(vertices, from));
            int shade = shade(model.colors[from]);
            // Wound against the face's own edge, so the cap faces out of the hole the part leaves.
            System.arraycopy(vertices, to * 5, outVertices, next * 5, 3);
            System.arraycopy(vertices, from * 5, outVertices, (next + 1) * 5, 3);
            System.arraycopy(middle, 0, outVertices, (next + 2) * 5, 3);
            for (int corner = 0; corner < 3; corner++) {
                outVertices[(next + corner) * 5 + 3] = CAP_U;
                outVertices[(next + corner) * 5 + 4] = CAP_V;
                outColors[next + corner] = shade;
                outParts[next + corner] = part[side[0]];
            }
            next += 3;
        }
        return new Split(outVertices, outColors, outParts);
    }

    /** 1 for the bat and the right arm that holds it, 0 for the rest. */
    private static int batArm(double x, double y, double z) {
        boolean bat = x < -0.014 && y < -0.035 && z > -0.113 - 0.65 * y;
        boolean arm = x < -0.024 && y > -0.092 && y < 0.095 && z > -0.094 && z < -0.027;
        return bat || arm ? 1 : 0;
    }

    /** The dancing part of a triangle by its centroid and height span; -1 for the bat below the right hand. */
    private static int limb(double x, double y, double z, double span) {
        if (x < -0.014 && y < -0.095 && z > -0.05 + (-y - 0.095) * 0.42) {
            return -1;
        }
        if (y < -0.104) {
            return x < 0.026 ? 3 : 4;
        }
        if (y > -0.104 && y < 0.096 && span < 0.095) {
            int segment = 0;
            while (segment < ARM_Y.length - 2 && y < ARM_Y[segment + 1]) {
                segment++;
            }
            double f = Math.max(0, Math.min(1, (ARM_Y[segment] - y) / (ARM_Y[segment] - ARM_Y[segment + 1])));
            double rightX = RIGHT_ARM_X[segment] + (RIGHT_ARM_X[segment + 1] - RIGHT_ARM_X[segment]) * f;
            double leftX = LEFT_ARM_X[segment] + (LEFT_ARM_X[segment + 1] - LEFT_ARM_X[segment]) * f;
            double armZ = ARM_Z[segment] + (ARM_Z[segment + 1] - ARM_Z[segment]) * f;
            double radius = y < -0.06 ? 0.016 : 0.01;
            if (Math.hypot(x - rightX, z - armZ) < radius) {
                return 1;
            }
            if (Math.hypot(x - leftX, z - armZ) < radius) {
                return 2;
            }
        }
        return 0;
    }

    /** A vertex position to a micro-block grid, packed as three 21-bit fields. */
    private static long key(float[] vertices, int vertex) {
        long x = Math.round(vertices[vertex * 5] * 1e6) + (1 << 20);
        long y = Math.round(vertices[vertex * 5 + 1] * 1e6) + (1 << 20);
        long z = Math.round(vertices[vertex * 5 + 2] * 1e6) + (1 << 20);
        return x << 42 | y << 21 | z;
    }

    private static void link(Map<Long, Set<Long>> links, long from, long to) {
        Set<Long> linked = links.get(from);
        if (linked == null) {
            linked = new HashSet<Long>();
            links.put(from, linked);
        }
        linked.add(to);
    }

    private static int shade(int argb) {
        int r = (int) ((argb >> 16 & 0xFF) * CAP_SHADE);
        int g = (int) ((argb >> 8 & 0xFF) * CAP_SHADE);
        int b = (int) ((argb & 0xFF) * CAP_SHADE);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** An edge between two vertex positions, the same either way round. */
    private static final class Edge {
        final long low;
        final long high;

        Edge(long a, long b) {
            low = Math.min(a, b);
            high = Math.max(a, b);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Edge && ((Edge) other).low == low && ((Edge) other).high == high;
        }

        @Override
        public int hashCode() {
            return Long.hashCode(low) * 31 + Long.hashCode(high);
        }
    }

    /** A model split into parts: vertices as x, y, z, u, v, their colors, and the part each vertex moves with. */
    static final class Split {
        final float[] vertices;
        final int[] colors;
        final int[] parts;

        Split(float[] vertices, int[] colors, int[] parts) {
            this.vertices = vertices;
            this.colors = colors;
            this.parts = parts;
        }
    }
}
