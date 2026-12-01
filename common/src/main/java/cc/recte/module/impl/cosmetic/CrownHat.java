package cc.recte.module.impl.cosmetic;

import java.util.Arrays;

/**
 * A jeweled crown, generated once: a profiled gold band that follows the square head, a velvet cap with a gold
 * finial, twelve points topped with pearls, and eight bezel-set gems. Shading is computed per frame from the view,
 * like polished metal. The crown and halo shapes follow those of the Lyrics Cord mod by polishtraps85 (MIT); see
 * assets/recte/cosmetics/hats/NOTICE.txt.
 */
final class CrownHat {
    private static final int GOLD = 0;
    private static final int PEARL = 1;
    private static final int VELVET = 2;
    private static final int RUBY = 3;
    private static final int SAPPHIRE = 4;
    private static final int EMERALD = 5;
    private static final int[] GEM_COLORS = {0, 0, 0, 0xE0183C, 0x1F56FF, 0x10C070};
    /** The band's radius at the head's edge, a float in the original. */
    private static final double BAND_RADIUS = 0.303f;
    private static final double GEM_RADIUS = 0.311f;

    private static final Geometry GEOMETRY = new Geometry();
    private static final float[] GOLD_RED = new float[128];
    private static final float[] GOLD_GREEN = new float[128];
    private static final float[] GOLD_BLUE = new float[128];
    private static final float[] SPECULAR = new float[256];

    static {
        float[][] stops = {{-1.0f, 124, 78, 20}, {-0.4f, 198, 142, 44}, {-0.08f, 152, 100, 28}, {0.1f, 244, 198, 96},
                {0.42f, 255, 234, 164}, {0.75f, 236, 184, 78}, {1.0f, 255, 230, 152}};
        for (int k = 0; k < 128; k++) {
            float t = k / 127f * 2 - 1;
            int j = 0;
            while (j < 5 && t > stops[j + 1][0]) {
                j++;
            }
            float u = Math.max(0f, Math.min(1f, (t - stops[j][0]) / (stops[j + 1][0] - stops[j][0])));
            u = u * u * (3 - 2 * u);
            GOLD_RED[k] = stops[j][1] + (stops[j + 1][1] - stops[j][1]) * u;
            GOLD_GREEN[k] = stops[j][2] + (stops[j + 1][2] - stops[j][2]) * u;
            GOLD_BLUE[k] = stops[j][3] + (stops[j + 1][3] - stops[j][3]) * u;
        }
        for (int k = 0; k < 256; k++) {
            SPECULAR[k] = (float) Math.pow(k / 255.0, 26);
        }
    }

    private CrownHat() {
    }

    static int quadCount() {
        return GEOMETRY.count / 4;
    }

    /** Blocks above the head top that the crown reaches at size 1. */
    static float rise() {
        return GEOMETRY.rise;
    }

    /**
     * Emits the crown in head-part space. The viewer is in that space too; light (0..1) dims it with the world
     * light at the wearer's eyes. Without its four cardinal gems, coins sit in their bezels instead.
     */
    static void emit(QuadSink sink, float size, float opacity, float light, float[] viewer, boolean cardinalGems) {
        float ex = viewer[0];
        float ey = -viewer[1] - 0.5f - 0.08f * size;
        float ez = viewer[2];
        float length = (float) Math.sqrt(ex * ex + ey * ey + ez * ez);
        if (length < 1e-5f) {
            ex = 0;
            ey = 0;
            ez = -1;
        } else {
            ex /= length;
            ey /= length;
            ez /= length;
        }
        int alpha = (int) (Math.max(0f, Math.min(1f, opacity)) * 255) << 24;
        float lit = Math.max(0f, Math.min(1f, light));
        Geometry g = GEOMETRY;
        for (int i = 0; i < g.count; i++) {
            if (!cardinalGems && g.cardinal[i]) {
                continue;
            }
            float nx = g.normals[i * 3];
            float ny = g.normals[i * 3 + 1];
            float nz = g.normals[i * 3 + 2];
            float shade = g.shades[i];
            float d = nx * ex + ny * ey + nz * ez;
            float rx = 2 * d * nx - ex;
            float ry = 2 * d * ny - ey;
            float rz = 2 * d * nz - ez;
            float specular = SPECULAR[clamp((int) ((rx * 0.42f + ry * 0.78f - rz * 0.46f) * 255), 0, 255)];
            float red;
            float green;
            float blue;
            int material = g.materials[i];
            if (material == GOLD) {
                int k = clamp((int) ((ry * 0.7f + ny * 0.3f + 1) * 0.5f * 127), 0, 127);
                red = GOLD_RED[k] * shade + specular * 255;
                green = GOLD_GREEN[k] * shade + specular * 238;
                blue = GOLD_BLUE[k] * shade + specular * 190;
            } else if (material == PEARL) {
                float body = 0.84f + 0.16f * Math.max(0, ny);
                float rim = 1 - Math.abs(d);
                red = (255 * body + 8 * rim) * shade + specular * 255;
                green = (247 * body - 10 * rim) * shade + specular * 255;
                blue = (232 * body + 6 * rim) * shade + specular * 255;
            } else if (material == VELVET) {
                float body = 0.5f + 0.5f * Math.max(0, ny);
                float sheen = (1 - Math.abs(d)) * (1 - Math.abs(d));
                red = (58 * body + 54 * sheen) * shade;
                green = (10 * body + 18 * sheen) * shade;
                blue = (84 * body + 70 * sheen) * shade;
            } else {
                int base = GEM_COLORS[material];
                float k = 0.55f + 0.75f * Math.max(0, d);
                red = (base >> 16 & 0xFF) * k * shade + specular * 255;
                green = (base >> 8 & 0xFF) * k * shade + specular * 255;
                blue = (base & 0xFF) * k * shade + specular * 255;
            }
            int color = alpha | Math.min((int) (red * lit), 255) << 16 | Math.min((int) (green * lit), 255) << 8
                    | Math.min((int) (blue * lit), 255);
            sink.vertex(g.positions[i * 3] * size, -0.5f - g.positions[i * 3 + 1] * size, g.positions[i * 3 + 2] * size,
                    0, 0, color);
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    /** The crown's vertices, four per quad, in hat-local blocks (y up) at size 1. */
    static final class Geometry {
        final float[] positions = new float[3088 * 4 * 3];
        final float[] normals = new float[3088 * 4 * 3];
        final float[] shades = new float[3088 * 4];
        final byte[] materials = new byte[3088 * 4];
        final boolean[] cardinal = new boolean[3088 * 4];
        int count;
        float rise;

        private Geometry() {
            band();
            cap();
            points();
            gems();
        }

        private void band() {
            double[][] profile = {{-0.012, -0.086, 0.55}, {0.004, -0.092, 0.75}, {0.016, -0.086, 1.0},
                    {0.019, -0.074, 1.0}, {0.012, -0.066, 0.7}, {0.008f, -0.062f, 0.68}, {0.008f, 0.06f, 0.72},
                    {0.013, 0.066, 0.78}, {0.019, 0.074, 1.0}, {0.016, 0.08, 1.0}, {0.004, 0.082f, 0.85},
                    {-0.012, 0.078, 0.6}};
            double[][] profileNormals = new double[12][2];
            for (int j = 0; j < 12; j++) {
                double da = profile[(j + 1) % 12][0] - profile[(j + 11) % 12][0];
                double dy = profile[(j + 1) % 12][1] - profile[(j + 11) % 12][1];
                double length = Math.sqrt(da * da + dy * dy);
                profileNormals[j][0] = dy / length;
                profileNormals[j][1] = -da / length;
            }
            for (int i = 0; i < 72; i++) {
                double[] a = superellipse(i * 2 * Math.PI / 72);
                double[] b = superellipse((i + 1) * 2 * Math.PI / 72);
                for (int j = 0; j < 12; j++) {
                    int k = (j + 1) % 12;
                    bandVertex(a, profile[j], profileNormals[j]);
                    bandVertex(b, profile[j], profileNormals[j]);
                    bandVertex(b, profile[k], profileNormals[k]);
                    bandVertex(a, profile[k], profileNormals[k]);
                }
            }
        }

        private void bandVertex(double[] edge, double[] point, double[] normal) {
            add(edge[0] * BAND_RADIUS + edge[2] * point[0], point[1], edge[1] * BAND_RADIUS + edge[3] * point[0],
                    edge[2] * normal[0], normal[1], edge[3] * normal[0], point[2], GOLD);
        }

        private void cap() {
            double[][][] grid = new double[6][33][];
            for (int i = 0; i <= 5; i++) {
                double t = i / 5.0;
                double radius = 0.295f * Math.sin(t * Math.PI / 2);
                for (int j = 0; j <= 32; j++) {
                    double[] edge = superellipse(j * 2 * Math.PI / 32);
                    grid[i][j] = new double[] {edge[0] * radius, 0.05 + 0.12 * Math.cos(t * Math.PI / 2),
                            edge[1] * radius};
                }
            }
            for (int i = 0; i < 5; i++) {
                for (int j = 0; j < 32; j++) {
                    capVertex(grid, i, j);
                    capVertex(grid, i + 1, j);
                    capVertex(grid, i + 1, j + 1);
                    capVertex(grid, i, j + 1);
                }
            }
            sphere(0, 0.19, 0, 0.027, 8, 5, GOLD);
        }

        private void capVertex(double[][][] grid, int ci, int cj) {
            double[] p = grid[ci][cj];
            if (ci == 0) {
                add(p[0], p[1], p[2], 0, 1, 0, 1, VELVET);
                return;
            }
            double[] u = minus(grid[Math.min(ci + 1, 5)][cj], grid[Math.max(ci - 1, 0)][cj]);
            double[] v = minus(grid[ci][(cj + 1) % 32], grid[ci][(cj + 31) % 32]);
            double[] n = cross(u, v);
            if (n[1] < 0) {
                n = new double[] {-n[0], -n[1], -n[2]};
            }
            add(p[0], p[1], p[2], n[0], n[1], n[2], 1, VELVET);
        }

        private void points() {
            for (int i = 0; i < 144; i++) {
                double a0 = i * 2 * Math.PI / 144;
                double a1 = (i + 1) * 2 * Math.PI / 144;
                for (int j = 0; j < 4; j++) {
                    wallVertex(a0, j / 4.0, 0, 1);
                    wallVertex(a1, j / 4.0, 0, 1);
                    wallVertex(a1, (j + 1) / 4.0, 0, 1);
                    wallVertex(a0, (j + 1) / 4.0, 0, 1);
                }
                wallVertex(a0, 0, -0.016, -1);
                wallVertex(a1, 0, -0.016, -1);
                wallVertex(a1, 1, -0.016, -1);
                wallVertex(a0, 1, -0.016, -1);
                topVertex(a0, 0);
                topVertex(a1, 0);
                topVertex(a1, -0.016);
                topVertex(a0, -0.016);
            }
            for (int k = 0; k < 12; k++) {
                double[] p = wall(k * 2 * Math.PI / 12, 1, -0.005);
                boolean tall = k % 3 == 0;
                double radius = tall ? 0.025 : 0.019;
                sphere(p[0], p[1] + 0.7 * radius, p[2], radius, tall ? 8 : 6, tall ? 5 : 4, PEARL);
            }
        }

        private void wallVertex(double angle, double t, double inset, int sign) {
            double[] p = wall(angle, t, inset);
            double e = 0.001;
            double[] n = cross(minus(wall(angle + e, t, inset), wall(angle - e, t, inset)),
                    minus(wall(angle, Math.min(1, t + e), inset), wall(angle, Math.max(0, t - e), inset)));
            double[] edge = superellipse(angle);
            if (n[0] * edge[2] + n[2] * edge[3] < 0) {
                n = new double[] {-n[0], -n[1], -n[2]};
            }
            add(p[0], p[1], p[2], n[0] * sign, n[1] * sign, n[2] * sign, 0.8 + 0.2 * Math.min(1, 2.2 * t), GOLD);
        }

        private void topVertex(double angle, double inset) {
            double[] p = wall(angle, 1, inset);
            double[] edge = superellipse(angle);
            add(p[0], p[1], p[2], edge[2] * 0.3, 1, edge[3] * 0.3, 1, GOLD);
        }

        /**
         * The band's upper edge rising into twelve points (every third one tall) at height fraction t; inset moves
         * the surface inward for the inner wall.
         */
        private static double[] wall(double angle, double t, double inset) {
            int k = Math.floorMod(Math.round((float) (angle / (2 * Math.PI) * 12)), 12);
            double d = Math.min(Math.abs(Math.IEEEremainder(angle - k * 2 * Math.PI / 12, 2 * Math.PI)) / (Math.PI / 12), 1);
            double height = 0.014 + (k % 3 == 0 ? 0.2f : 0.125) * Math.pow(1 - d, 1.3);
            double rise = height * t;
            double normalizedRise = rise / 0.2f;
            double bulge = 0.0055 * Math.pow(Math.max(0, 1 - 2.4 * d), 2) * Math.min(1, 4 * t);
            double[] edge = superellipse(angle);
            double offset = 0.002 + 0.034 * normalizedRise * normalizedRise + bulge + inset;
            return new double[] {edge[0] * BAND_RADIUS + edge[2] * offset, 0.07f + rise,
                    edge[1] * BAND_RADIUS + edge[3] * offset};
        }

        private void gems() {
            for (int k = 0; k < 4; k++) {
                double angle = k * Math.PI / 2;
                double[] edge = superellipse(angle);
                double cx = edge[0] * GEM_RADIUS;
                double cz = edge[1] * GEM_RADIUS;
                bezel(cx, cz, edge[2], edge[3], 0.0705, 0.0085, 22, 4);
                int first = count;
                gem(cx + edge[2] * 0.002, cz + edge[3] * 0.002, edge[2], edge[3], 0.05, k % 2 == 0 ? RUBY : SAPPHIRE);
                Arrays.fill(cardinal, first, count, true);
                double[] between = superellipse(angle + Math.PI / 4);
                double bx = between[0] * GEM_RADIUS;
                double bz = between[1] * GEM_RADIUS;
                bezel(bx, bz, between[2], between[3], 0.036, 0.0065, 14, 3);
                gem(bx + between[2] * 0.001, bz + between[3] * 0.001, between[2], between[3], 0.032,
                        k % 2 == 0 ? EMERALD : RUBY);
            }
        }

        /** A gold torus around a gem, facing outward along (nx, 0, nz). */
        private void bezel(double cx, double cz, double nx, double nz, double major, double minor, int slices, int stacks) {
            for (int a = 0; a < slices; a++) {
                for (int b = 0; b < stacks; b++) {
                    bezelVertex(cx, cz, nx, nz, major, minor, slices, stacks, a, b);
                    bezelVertex(cx, cz, nx, nz, major, minor, slices, stacks, a + 1, b);
                    bezelVertex(cx, cz, nx, nz, major, minor, slices, stacks, a + 1, b + 1);
                    bezelVertex(cx, cz, nx, nz, major, minor, slices, stacks, a, b + 1);
                }
            }
        }

        private void bezelVertex(double cx, double cz, double nx, double nz, double major, double minor, int slices,
                                 int stacks, int a, int b) {
            double theta = a * 2 * Math.PI / slices;
            double phi = b * 2 * Math.PI / stacks + Math.PI / 4;
            double dx = -nz * Math.cos(theta);
            double dy = Math.sin(theta);
            double dz = nx * Math.cos(theta);
            double rho = major + Math.cos(phi) * minor;
            double out = Math.sin(phi) * minor + 0.004;
            add(cx + dx * rho + nx * out, dy * rho, cz + dz * rho + nz * out,
                    dx * Math.cos(phi) + nx * Math.sin(phi), dy * Math.cos(phi), dz * Math.cos(phi) + nz * Math.sin(phi),
                    1, GOLD);
        }

        /** A domed gem facing outward along (nx, 0, nz). */
        private void gem(double cx, double cz, double nx, double nz, double radius, int material) {
            for (int a = 0; a < 3; a++) {
                for (int b = 0; b < 12; b++) {
                    gemVertex(cx, cz, nx, nz, radius, material, a, b);
                    gemVertex(cx, cz, nx, nz, radius, material, a + 1, b);
                    gemVertex(cx, cz, nx, nz, radius, material, a + 1, b + 1);
                    gemVertex(cx, cz, nx, nz, radius, material, a, b + 1);
                }
            }
        }

        private void gemVertex(double cx, double cz, double nx, double nz, double radius, int material, int a, int b) {
            double phi = a * (Math.PI / 2) / 3;
            double theta = b * 2 * Math.PI / 12;
            double u = Math.cos(theta) * Math.sin(phi);
            double w = Math.sin(theta) * Math.sin(phi);
            double dx = -nz * u + nx * Math.cos(phi);
            double dz = nx * u + nz * Math.cos(phi);
            add(cx + dx * radius, w * radius, cz + dz * radius, dx, w, dz, 1, material);
        }

        private void sphere(double cx, double cy, double cz, double radius, int slices, int stacks, int material) {
            for (int a = 0; a < stacks; a++) {
                for (int b = 0; b < slices; b++) {
                    sphereVertex(cx, cy, cz, radius, slices, stacks, a, b, material);
                    sphereVertex(cx, cy, cz, radius, slices, stacks, a + 1, b, material);
                    sphereVertex(cx, cy, cz, radius, slices, stacks, a + 1, b + 1, material);
                    sphereVertex(cx, cy, cz, radius, slices, stacks, a, b + 1, material);
                }
            }
        }

        private void sphereVertex(double cx, double cy, double cz, double radius, int slices, int stacks, int a, int b,
                                  int material) {
            double phi = a * Math.PI / stacks;
            double theta = b * 2 * Math.PI / slices;
            double nx = Math.sin(phi) * Math.cos(theta);
            double ny = Math.cos(phi);
            double nz = Math.sin(phi) * Math.sin(theta);
            add(cx + nx * radius, cy + ny * radius, cz + nz * radius, nx, ny, nz, 1, material);
        }

        private void add(double x, double y, double z, double nx, double ny, double nz, double shade, int material) {
            positions[count * 3] = (float) x;
            positions[count * 3 + 1] = (float) y;
            positions[count * 3 + 2] = (float) z;
            double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (length < 1e-9) {
                nx = 0;
                ny = 1;
                nz = 0;
                length = 1;
            }
            normals[count * 3] = (float) (nx / length);
            normals[count * 3 + 1] = (float) (ny / length);
            normals[count * 3 + 2] = (float) (nz / length);
            shades[count] = (float) shade;
            materials[count] = (byte) material;
            rise = Math.max(rise, (float) y);
            count++;
        }

        /**
         * A point on the rounded square the crown follows: (x, z) on the curve, then its outward normal (nx, nz).
         * Angle 0 faces forward (-z), a quarter turn the wearer's left (+x).
         */
        private static double[] superellipse(double angle) {
            double c = Math.abs(Math.cos(angle));
            double s = Math.abs(Math.sin(angle));
            double r = 1 / Math.pow(Math.pow(c, 8) + Math.pow(s, 8), 1.0 / 8);
            double x = r * Math.sin(angle);
            double z = -r * Math.cos(angle);
            double nx = Math.signum(x) * Math.pow(Math.abs(x), 7);
            double nz = Math.signum(z) * Math.pow(Math.abs(z), 7);
            double length = Math.sqrt(nx * nx + nz * nz);
            return new double[] {x, z, nx / length, nz / length};
        }

        private static double[] minus(double[] a, double[] b) {
            return new double[] {a[0] - b[0], a[1] - b[1], a[2] - b[2]};
        }

        private static double[] cross(double[] a, double[] b) {
            return new double[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
        }
    }
}
