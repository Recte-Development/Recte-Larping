package cc.recte.module.impl.cosmetic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Tung Tung Tung Sahur mesh cut into joints so it can walk: the body, both arms (the right one holding the bat)
 * and both legs, with the seams where a limb was cut capped so it stays closed as the limb swings. The legs and arms
 * turn at hip and shoulder, then bend at knee and elbow, from the walk values Minecraft keeps for every player.
 * Mesh units: the character stands 0.6 tall, centred on its origin, facing +Z, so its right is -X.
 */
public final class CharacterRig {
    static final int BODY = 0;
    private static final int MAX_SEAM_USES = 512;
    private static final double[][] UPPER_PIVOTS = {{-0.031, 0.08, -0.067}, {0.088, 0.08, -0.067},
            {0.001, -0.105, -0.062}, {0.055, -0.105, -0.062}};
    private static final double[][] LOWER_PIVOTS = {{-0.038, 0.002, -0.068}, {0.096, 0.002, -0.068},
            {-0.001, -0.194, -0.067}, {0.057, -0.194, -0.067}};
    private static final double[] BEND_HEIGHTS = {0.002, 0.002, -0.194, -0.194};
    private static final double[][] HANDS = {{-0.035, -0.1025, -0.03}, {0.066, -0.105, -0.053}};

    /** x, y, z, u, v per vertex of the cut mesh, three vertices per triangle. */
    final float[] vertices;
    final int[] colors;
    final byte[] joints;
    final float minY;
    final float height;
    /** The posed positions, x, y, z per vertex. */
    final float[] posed;
    private final Affine[] upper = new Affine[4];
    private final Affine[] lower = new Affine[4];
    private float groundOffset;

    private CharacterRig(float[] vertices, int[] colors, byte[] joints, float minY, float height) {
        this.vertices = vertices;
        this.colors = colors;
        this.joints = joints;
        this.minY = minY;
        this.height = height;
        posed = new float[colors.length * 3];
        animate(0, 0);
    }

    /** Cuts a mesh into joints; throws if it has more cut edges than the rig allows. */
    public static CharacterRig of(PetMesh mesh) {
        return new Splitter(mesh).split();
    }

    /** Poses the limbs for a walk position and speed (0..1), and sets the feet back on the floor. */
    public void animate(float position, float speed) {
        double a = Math.max(0, Math.min(1, speed));
        double phase = position * 0.6662;
        double swing = Math.cos(phase) * a;
        double sin = Math.sin(phase) * a;
        double[] turns = {-0.7 * swing, 0.7 * swing, 0.9 * swing, -0.9 * swing};
        double[] bends = {-0.3 * a - Math.max(0, turns[0]), -0.3 * a, 0.9 * Math.max(0, sin), 0.9 * Math.max(0, -sin)};
        for (int g = 0; g < 4; g++) {
            upper[g] = around(UPPER_PIVOTS[g], turns[g]);
            lower[g] = upper[g].copy().multiply(around(LOWER_PIVOTS[g], bends[g]));
        }
        float[] a1 = new float[3];
        float[] a2 = new float[3];
        float lowestFoot = Float.MAX_VALUE;
        for (int i = 0; i < colors.length; i++) {
            float x = vertices[i * 5];
            float y = vertices[i * 5 + 1];
            float z = vertices[i * 5 + 2];
            int joint = joints[i];
            if (joint == BODY) {
                posed[i * 3] = x;
                posed[i * 3 + 1] = y;
                posed[i * 3 + 2] = z;
                continue;
            }
            int g = (joint - 1) % 2 + (joint >= 3 ? 2 : 0);
            double t = Math.max(0, Math.min(1, (BEND_HEIGHTS[g] + 0.013 - y) / 0.026));
            float k = (float) (t * t * (3 - 2 * t));
            upper[g].transform(x, y, z, a1, 0);
            lower[g].transform(x, y, z, a2, 0);
            posed[i * 3] = a1[0] + (a2[0] - a1[0]) * k;
            posed[i * 3 + 1] = a1[1] + (a2[1] - a1[1]) * k;
            posed[i * 3 + 2] = a1[2] + (a2[2] - a1[2]) * k;
            if (joint >= 3) {
                lowestFoot = Math.min(lowestFoot, posed[i * 3 + 1]);
            }
        }
        groundOffset = lowestFoot == Float.MAX_VALUE ? 0 : lowestFoot - minY;
        for (int i = 0; i < colors.length; i++) {
            posed[i * 3 + 1] -= groundOffset;
        }
    }

    /** T(pivot) * Rx(angle) * T(-pivot): a positive angle swings what hangs below the pivot backward. */
    private static Affine around(double[] pivot, double angle) {
        return new Affine().translate((float) pivot[0], (float) pivot[1], (float) pivot[2])
                .rotateX((float) angle)
                .translate((float) -pivot[0], (float) -pivot[1], (float) -pivot[2]);
    }

    /**
     * The posed character standing at (x, y, z), camera-relative, turned to the yaw (radians, 0 facing +Z) and
     * scaled from mesh units by scale across and scaleY up; triangles repeat their last corner.
     */
    public void emit(QuadSink sink, float x, float y, float z, float yaw, float scale, float scaleY) {
        emit(sink, new Affine().translate(x, y, z).rotateY(-yaw).scale(scale, scaleY, scale).translate(0, -minY, 0));
    }

    void emit(QuadSink sink, Affine transform) {
        float[] p = new float[3];
        for (int t = 0; t < colors.length; t += 3) {
            for (int corner = 0; corner < 4; corner++) {
                int i = t + Math.min(corner, 2);
                transform.transform(posed[i * 3], posed[i * 3 + 1], posed[i * 3 + 2], p, 0);
                sink.vertex(p[0], p[1], p[2], vertices[i * 5 + 3], vertices[i * 5 + 4], colors[i]);
            }
        }
    }

    /**
     * Where a hand holds its item, in blocks from the character's feet in its own frame before the yaw, scaled as
     * {@link #emit(QuadSink, float, float, float, float, float, float)} scales it.
     */
    public float[] hand(boolean right, float scale, float scaleY) {
        double[] h = HANDS[right ? 0 : 1];
        float[] point = new float[3];
        lower[right ? 0 : 1].transform((float) h[0], (float) h[1], (float) h[2], point, 0);
        point[0] *= scale;
        point[1] = (point[1] - groundOffset - minY) * scaleY;
        point[2] *= scale;
        return point;
    }

    /** The scale from mesh units at which the character stands 1.8 blocks tall. */
    public float unitScale() {
        return 1.8f / height;
    }

    public int triangleCount() {
        return colors.length / 3;
    }

    /** Which joint each triangle of the source mesh belongs to, from where its centre lies. */
    static int classify(double cx, double cy, double cz, double span) {
        if (cx < -0.014 && cy < -0.095 && cz > -0.05 + (-cy - 0.095) * 0.42) {
            return 1;
        }
        if (cy < -0.104) {
            return cx < 0.026 ? 3 : 4;
        }
        if (cy > -0.104 && cy < 0.096 && span < 0.095) {
            double[] ys = {0.096, 0.035, -0.005, -0.045, -0.08, -0.104};
            double[] rightX = {-0.031, -0.038, -0.039, -0.036, -0.025, -0.014};
            double[] leftX = {0.09, 0.095, 0.095, 0.088, 0.074, 0.062};
            double[] zs = {-0.067, -0.063, -0.052, -0.039, -0.035, -0.05};
            int k = 0;
            while (k < 4 && cy < ys[k + 1]) {
                k++;
            }
            double t = Math.max(0, Math.min(1, (ys[k] - cy) / (ys[k] - ys[k + 1])));
            double x1 = rightX[k] + (rightX[k + 1] - rightX[k]) * t;
            double x2 = leftX[k] + (leftX[k + 1] - leftX[k]) * t;
            double z = zs[k] + (zs[k + 1] - zs[k]) * t;
            double radius = cy < -0.06 ? 0.016 : 0.01;
            if (Math.hypot(cx - x1, cz - z) < radius) {
                return 1;
            }
            if (Math.hypot(cx - x2, cz - z) < radius) {
                return 2;
            }
        }
        return BODY;
    }

    /** Cuts the mesh along the joints' borders and closes every cut with a fan to the centre of its loop. */
    private static final class Splitter {
        private final PetMesh mesh;
        private final int faces;
        private final String[] keys;
        private final Map<String, Integer> firstCorner = new HashMap<String, Integer>();
        private final Map<String, List<int[]>> edges = new HashMap<String, List<int[]>>();
        private final Map<String, String> parent = new HashMap<String, String>();

        Splitter(PetMesh mesh) {
            this.mesh = mesh;
            this.faces = mesh.colors.length / 3;
            this.keys = new String[mesh.colors.length];
        }

        CharacterRig split() {
            float[] v = mesh.vertices;
            int[] labels = new int[faces];
            float minY = Float.MAX_VALUE;
            float maxY = -Float.MAX_VALUE;
            for (int f = 0; f < faces; f++) {
                double cx = 0;
                double cy = 0;
                double cz = 0;
                double low = Double.MAX_VALUE;
                double high = -Double.MAX_VALUE;
                for (int corner = 0; corner < 3; corner++) {
                    int i = f * 3 + corner;
                    cx += v[i * 5];
                    cy += v[i * 5 + 1];
                    cz += v[i * 5 + 2];
                    low = Math.min(low, v[i * 5 + 1]);
                    high = Math.max(high, v[i * 5 + 1]);
                    minY = Math.min(minY, v[i * 5 + 1]);
                    maxY = Math.max(maxY, v[i * 5 + 1]);
                    String key = Math.round(v[i * 5] * 1e6f) + "," + Math.round(v[i * 5 + 1] * 1e6f) + ","
                            + Math.round(v[i * 5 + 2] * 1e6f);
                    keys[i] = key;
                    if (!firstCorner.containsKey(key)) {
                        firstCorner.put(key, i);
                    }
                }
                labels[f] = classify(cx / 3.0, cy / 3.0, cz / 3.0, high - low);
            }
            for (int f = 0; f < faces; f++) {
                for (int corner = 0; corner < 3; corner++) {
                    String from = keys[f * 3 + corner];
                    String to = keys[f * 3 + (corner + 1) % 3];
                    if (from.equals(to)) {
                        continue;
                    }
                    String edge = from.compareTo(to) < 0 ? from + "|" + to : to + "|" + from;
                    List<int[]> uses = edges.get(edge);
                    if (uses == null) {
                        uses = new ArrayList<int[]>(2);
                        edges.put(edge, uses);
                    }
                    uses.add(new int[] {f, corner, (corner + 1) % 3});
                }
            }
            int[] cleaned = clean(labels);
            List<int[]> seamUses = new ArrayList<int[]>();
            for (List<int[]> uses : edges.values()) {
                if (uses.size() == 2 && cleaned[uses.get(0)[0]] != cleaned[uses.get(1)[0]]) {
                    seamUses.add(uses.get(0));
                    seamUses.add(uses.get(1));
                    int[] use = uses.get(0);
                    union(keys[use[0] * 3 + use[1]], keys[use[0] * 3 + use[2]]);
                }
            }
            if (seamUses.size() > MAX_SEAM_USES) {
                throw new IllegalStateException("Sahur articulation exceeds seam budget: " + seamUses.size());
            }
            Map<String, float[]> centres = loopCentres();
            int triangles = faces + seamUses.size();
            float[] vertices = new float[triangles * 15];
            int[] colors = new int[triangles * 3];
            byte[] joints = new byte[triangles * 3];
            System.arraycopy(v, 0, vertices, 0, faces * 15);
            System.arraycopy(mesh.colors, 0, colors, 0, faces * 3);
            for (int f = 0; f < faces; f++) {
                for (int corner = 0; corner < 3; corner++) {
                    joints[f * 3 + corner] = (byte) cleaned[f];
                }
            }
            int out = faces * 3;
            for (int[] use : seamUses) {
                int from = use[0] * 3 + use[1];
                int to = use[0] * 3 + use[2];
                float[] centre = centres.get(root(keys[from]));
                int color = mesh.colors[from];
                int dark = 0xFF000000 | (int) ((color >> 16 & 0xFF) * 0.72) << 16
                        | (int) ((color >> 8 & 0xFF) * 0.72) << 8 | (int) ((color & 0xFF) * 0.72);
                float[][] corners = {{v[to * 5], v[to * 5 + 1], v[to * 5 + 2]},
                        {v[from * 5], v[from * 5 + 1], v[from * 5 + 2]}, {centre[0], centre[1], centre[2]}};
                for (float[] corner : corners) {
                    vertices[out * 5] = corner[0];
                    vertices[out * 5 + 1] = corner[1];
                    vertices[out * 5 + 2] = corner[2];
                    vertices[out * 5 + 3] = 0.58f;
                    vertices[out * 5 + 4] = 0.52f;
                    colors[out] = dark;
                    joints[out] = (byte) cleaned[use[0]];
                    out++;
                }
            }
            return new CharacterRig(vertices, colors, joints, minY, maxY - minY);
        }

        /** A face whose three neighbours all carry one other label takes that label. */
        private int[] clean(int[] labels) {
            List<List<Integer>> neighbours = new ArrayList<List<Integer>>(faces);
            for (int f = 0; f < faces; f++) {
                neighbours.add(new ArrayList<Integer>(3));
            }
            for (List<int[]> uses : edges.values()) {
                if (uses.size() == 2) {
                    int a = uses.get(0)[0];
                    int b = uses.get(1)[0];
                    if (!neighbours.get(a).contains(b)) {
                        neighbours.get(a).add(b);
                    }
                    if (!neighbours.get(b).contains(a)) {
                        neighbours.get(b).add(a);
                    }
                }
            }
            int[] cleaned = labels.clone();
            for (int f = 0; f < faces; f++) {
                List<Integer> around = neighbours.get(f);
                if (around.size() != 3) {
                    continue;
                }
                int other = labels[around.get(0)];
                boolean surrounded = other != labels[f];
                for (int n : around) {
                    surrounded &= labels[n] == other;
                }
                if (surrounded) {
                    cleaned[f] = other;
                }
            }
            return cleaned;
        }

        /** The mean position and uv over each seam loop's distinct points, keyed by the loop's root point. */
        private Map<String, float[]> loopCentres() {
            Map<String, float[]> sums = new HashMap<String, float[]>();
            for (String key : parent.keySet()) {
                float[] sum = sums.get(root(key));
                if (sum == null) {
                    sum = new float[6];
                    sums.put(root(key), sum);
                }
                int i = firstCorner.get(key);
                for (int a = 0; a < 5; a++) {
                    sum[a] += mesh.vertices[i * 5 + a];
                }
                sum[5]++;
            }
            for (float[] sum : sums.values()) {
                for (int a = 0; a < 5; a++) {
                    sum[a] /= sum[5];
                }
            }
            return sums;
        }

        private void union(String a, String b) {
            String ra = root(a);
            String rb = root(b);
            if (!ra.equals(rb)) {
                parent.put(ra, rb);
            }
        }

        private String root(String key) {
            String p = parent.get(key);
            if (p == null) {
                parent.put(key, key);
                return key;
            }
            while (!p.equals(parent.get(p))) {
                p = parent.get(p);
            }
            return p;
        }
    }
}
