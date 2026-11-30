package cc.recte.module.impl.cosmetic;

/**
 * The Korblox bone leg: two jittered hip knobs over a twisted, bowed hexagonal spike, built once in leg-part pixels
 * (origin at the hip pivot, y down the leg, -z the front, +x toward the body for the right leg). Length stretches
 * the spike about its top; thickness scales its width and the knobs. The left leg is a mirror. Its 64x64 texture is
 * generated: bone albedo on the left half, a glow mask on the right.
 */
public final class KorbloxLeg {
    /** The Length at which the point reaches the foot, 12 pixels down. */
    public static final float FOOT_LENGTH = 2.846154f;
    public static final int TEXTURE_SIZE = 64;

    private static final float SPIKE_TOP_Y = 0.9f;
    private static final float SPIKE_TIP_Y = 4.8f;
    private static final float[][] RINGS = {{0.9f, 0.64f}, {1.4f, 0.57f}, {2.06f, 0.51f}, {2.73f, 0.46f},
            {3.39f, 0.39f}, {3.97f, 0.30f}, {4.39f, 0.18f}};
    private static final float[] LOBES = {1.0f, 0.86f, 0.95f, 1.08f, 0.90f, 0.97f};
    private static final float FLATTEN_Z = 0.88f;
    private static final Mesh MESH = new Mesh();

    private KorbloxLeg() {
    }

    /**
     * Emits the spike's quads in leg-part space (blocks). The glow pass uses the texture's right half and the glow
     * color; it adds light, so draw it after the base pass.
     */
    public static void emit(LitQuadSink sink, float length, float thickness, boolean mirror, boolean glow, int hip,
                            int tip, float glowAmount) {
        Mesh m = MESH;
        float du = glow ? 0.5f : 0f;
        float[] p = new float[6];
        for (int face = 0; face < m.quads.length / 4; face++) {
            for (int k = 0; k < 4; k++) {
                int i = m.quads[face * 4 + (mirror ? (4 - k) % 4 : k)];
                transform(i, length, thickness, mirror, p);
                int color = glow ? glowColor(tip, glowAmount, m.gradient[i]) : baseColor(hip, tip, m.gradient[i]);
                sink.vertex(p[0] / 16f, p[1] / 16f, p[2] / 16f, m.uvs[i * 2] + du, m.uvs[i * 2 + 1], color,
                        p[3], p[4], p[5]);
            }
        }
    }

    /** Position and normal of vertex i for the settings, into out as {x, y, z, nx, ny, nz} in pixels. */
    static void transform(int i, float length, float thickness, boolean mirror, float[] out) {
        Mesh m = MESH;
        float sign = mirror ? -1f : 1f;
        float dl = (float) ((double) length - 1.0);
        float x = m.positions[i * 3];
        float y = m.positions[i * 3 + 1];
        float z = m.positions[i * 3 + 2];
        float stretch = m.stretch[i];
        float scaleY;
        if (stretch > 0) {
            out[1] = y + (y - SPIKE_TOP_Y) * dl * stretch;
            scaleY = 1f + dl * stretch;
        } else {
            out[1] = y * thickness;
            scaleY = thickness;
        }
        out[0] = x * thickness * sign;
        out[2] = z * thickness;
        // The inverse transpose of the diagonal scale.
        float nx = m.normals[i * 3] / thickness * sign;
        float ny = m.normals[i * 3 + 1] / scaleY;
        float nz = m.normals[i * 3 + 2] / thickness;
        float n = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        out[3] = nx / n;
        out[4] = ny / n;
        out[5] = nz / n;
    }

    /** Hip color at the knobs fading to the tip color at the point. */
    static int baseColor(int hip, int tip, float gradient) {
        float f = clamp01((gradient - 0.1f) / 0.9f);
        int out = 0xFF000000;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int a = hip >> shift & 0xFF;
            int b = tip >> shift & 0xFF;
            out |= Math.round(a + (b - a) * f) << shift;
        }
        return out;
    }

    /** Black down to 45% of the way to the point, then the tip color rising to 2.2 times the glow amount. */
    static int glowColor(int tip, float glow, float gradient) {
        float t = clamp01((gradient - 0.45f) / 0.55f);
        float ramp = t * t * (3f - 2f * t);
        float k = (float) (Math.max(0.0, Math.min(1.0, (double) glow)) * ramp * 2.2);
        int out = 0xFF000000;
        for (int shift = 16; shift >= 0; shift -= 8) {
            out |= Math.min(255, Math.round((tip >> shift & 0xFF) * k)) << shift;
        }
        return out;
    }

    /** ARGB pixels, row by row: bone albedo in columns 0-31, the glow mask in columns 32-63. */
    public static int[] texture() {
        int[] pixels = new int[TEXTURE_SIZE * TEXTURE_SIZE];
        for (int row = 0; row < 64; row++) {
            for (int col = 0; col < 32; col++) {
                float base;
                float glow;
                if (row < 16) {
                    base = 0.8f + 0.07f * hash(col, row, 5);
                    glow = 0f;
                } else {
                    // Three wavy bright streaks run down the spike.
                    float v = (row - 16 + 0.5f) / 48f;
                    float u = (col + 0.5f) / 32f;
                    float streak = 0f;
                    for (int k = 0; k < 3; k++) {
                        float c = (float) (k * 0.33 + 0.12 + 0.05 * Math.sin(v * 9f + k * 2.1));
                        float d = Math.abs(u - (c - (float) Math.floor(c)));
                        d = Math.min(d, 1f - d) * 32f;
                        float w = (float) (0.55 + 0.45 * Math.sin(v * 13f + k * 1.7));
                        streak += (float) Math.exp(-d * d / 1.2) * w;
                    }
                    streak = Math.min(1f, streak);
                    base = Math.min(1f, 0.86f + 0.05f * hash(col, row, 9) + 0.2f * streak);
                    glow = (float) Math.pow(clamp01((v - 0.45f) / 0.55f), 1.5) * (0.35f + 0.65f * streak);
                }
                pixels[row * 64 + col] = gray(base);
                pixels[row * 64 + col + 32] = gray(glow);
            }
        }
        return pixels;
    }

    private static int gray(float value) {
        int q = Math.round(clamp01(value) * 255f);
        return 0xFF000000 | q << 16 | q << 8 | q;
    }

    /** A fixed pseudo-random value in [-1, 1]. */
    private static float hash(int a, int b, int seed) {
        int h = a * 374761393 + b * 668265263 + seed * 2147483647;
        h = (h ^ h >>> 13) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFF) / 32767.5f - 1f;
    }

    private static float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private static float progress(float y) {
        return clamp01((y - SPIKE_TOP_Y) / (SPIKE_TIP_Y - SPIKE_TOP_Y));
    }

    private static float centerX(float t) {
        return 0.08f * t;
    }

    /** The spike bows forward. */
    private static float centerZ(float t) {
        return -0.24f * (float) Math.sin(Math.PI * t);
    }

    private static float texU(float f) {
        return (0.5f + 31f * f) / 64f;
    }

    private static float texV(float f) {
        return (0.5f + 63f * f) / 64f;
    }

    /** Vertices with a unit normal, uv, color gradient (0 hip .. 1 point) and stretch (0 knob, 1 spike). */
    static final class Mesh {
        final float[] positions = new float[169 * 3];
        final float[] normals = new float[169 * 3];
        final float[] uvs = new float[169 * 2];
        final float[] gradient = new float[169];
        final float[] stretch = new float[169];
        final int[] quads = new int[116 * 4];
        private int vertices;
        private int quadIndex;

        private Mesh() {
            knob(0.3f, -0.05f, 0.05f, 1.0f, 0.9f, 0.95f, 8, 5, 11);
            knob(-0.45f, 0.4f, -0.1f, 0.6f, 0.55f, 0.58f, 7, 4, 23);
            int[] previous = spike();
            tip(previous);
        }

        private void knob(float cx, float cy, float cz, float rx, float ry, float rz, int segments, int rings,
                          int seed) {
            int[][] grid = new int[rings + 1][segments + 1];
            for (int i = 0; i <= rings; i++) {
                double theta = Math.PI * i / rings;
                for (int j = 0; j <= segments; j++) {
                    double phi = Math.PI * 2 * j / segments;
                    float jitter = i == 0 || i == rings ? 1f : 1f + 0.07f * hash(i, j % segments, seed);
                    float sx = (float) (Math.sin(theta) * Math.cos(phi));
                    float sy = (float) -Math.cos(theta);
                    float sz = (float) (Math.sin(theta) * Math.sin(phi));
                    grid[i][j] = add(cx + sx * rx * jitter, cy + sy * ry * jitter, cz + sz * rz * jitter,
                            sx / rx, sy / ry, sz / rz, texU((float) j / segments), texV(0.25f * i / rings),
                            0.1f * i / rings, 0);
                }
            }
            for (int i = 0; i < rings; i++) {
                for (int j = 0; j < segments; j++) {
                    quad(grid[i][j], grid[i + 1][j], grid[i + 1][j + 1], grid[i][j + 1]);
                }
            }
        }

        /** Seven hexagonal rings, the first capped flat; returns the last ring's vertices. */
        private int[] spike() {
            int[] previous = null;
            for (int k = 0; k < RINGS.length; k++) {
                float y = RINGS[k][0];
                float radius = RINGS[k][1];
                float t = progress(y);
                float cx = centerX(t);
                float cz = centerZ(t);
                int below = Math.max(0, k - 1);
                float nextRadius = k < 6 ? RINGS[k + 1][1] : 0f;
                float nextY = k < 6 ? RINGS[k + 1][0] : SPIKE_TIP_Y;
                float slope = (RINGS[below][1] - nextRadius) / (nextY - RINGS[below][0]);
                int[] ring = new int[7];
                for (int j = 0; j <= 6; j++) {
                    double a = Math.PI * 2 * j / 6 + 0.4f * t;
                    float lobe = radius * LOBES[j % 6];
                    ring[j] = add(cx + (float) Math.cos(a) * lobe, y, cz + (float) Math.sin(a) * lobe * FLATTEN_Z,
                            (float) Math.cos(a), slope, (float) Math.sin(a) / FLATTEN_Z, texU((float) j / 6),
                            texV(0.25f + 0.75f * t), 0.1f + 0.9f * t, 1);
                }
                if (k == 0) {
                    int centre = add(cx, y, cz, 0, -1, 0, texU(0.5f), texV(0.25f), 0.1f, 1);
                    int[] cap = new int[7];
                    for (int j = 0; j <= 6; j++) {
                        cap[j] = copy(ring[j], 0, -1, 0);
                    }
                    for (int j = 0; j < 6; j++) {
                        quad(centre, cap[j], cap[j + 1], cap[j + 1]);
                    }
                } else {
                    for (int j = 0; j < 6; j++) {
                        quad(previous[j], ring[j], ring[j + 1], previous[j + 1]);
                    }
                }
                previous = ring;
            }
            return previous;
        }

        /** Six flat facets from the last ring to the point. */
        private void tip(int[] ring) {
            float px = centerX(1f);
            float py = SPIKE_TIP_Y;
            float pz = centerZ(1f);
            for (int j = 0; j < 6; j++) {
                int a = ring[j];
                int b = ring[j + 1];
                float ax = px - positions[a * 3];
                float ay = py - positions[a * 3 + 1];
                float az = pz - positions[a * 3 + 2];
                float bx = positions[b * 3] - positions[a * 3];
                float by = positions[b * 3 + 1] - positions[a * 3 + 1];
                float bz = positions[b * 3 + 2] - positions[a * 3 + 2];
                float nx = ay * bz - az * by;
                float ny = az * bx - ax * bz;
                float nz = ax * by - ay * bx;
                int a2 = copy(a, nx, ny, nz);
                int b2 = copy(b, nx, ny, nz);
                int point = add(px, py, pz, nx, ny, nz, texU((j + 0.5f) / 6), texV(1f), 1f, 1);
                quad(a2, point, point, b2);
            }
        }

        private int add(float x, float y, float z, float nx, float ny, float nz, float u, float v, float g, float s) {
            int i = vertices++;
            positions[i * 3] = x;
            positions[i * 3 + 1] = y;
            positions[i * 3 + 2] = z;
            setNormal(i, nx, ny, nz);
            uvs[i * 2] = u;
            uvs[i * 2 + 1] = v;
            gradient[i] = g;
            stretch[i] = s;
            return i;
        }

        private int copy(int source, float nx, float ny, float nz) {
            return add(positions[source * 3], positions[source * 3 + 1], positions[source * 3 + 2], nx, ny, nz,
                    uvs[source * 2], uvs[source * 2 + 1], gradient[source], stretch[source]);
        }

        private void setNormal(int i, float nx, float ny, float nz) {
            float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (length < 1e-6f) {
                nx = 0;
                ny = 1;
                nz = 0;
                length = 1;
            }
            normals[i * 3] = nx / length;
            normals[i * 3 + 1] = ny / length;
            normals[i * 3 + 2] = nz / length;
        }

        private void quad(int a, int b, int c, int d) {
            quads[quadIndex++] = a;
            quads[quadIndex++] = b;
            quads[quadIndex++] = c;
            quads[quadIndex++] = d;
        }
    }

    static Mesh mesh() {
        return MESH;
    }
}
