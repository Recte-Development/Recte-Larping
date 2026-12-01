package cc.recte.module.impl.chams;

import cc.recte.theme.Colors;

/**
 * Builds the Crystal Chams models from boxes, spheres, bipyramids and rings around a center, turned by a rotation
 * and scaled. Faces are shaded by their direction before the rotation, toward a light from above, so a model's
 * shading turns with it; the glow copy of a model is drawn unshaded.
 */
final class Shapes {
    private static final float[] LIGHT = normalize(-0.35f, 0.8f, 0.45f);
    private static final int[][] BOX_FACES = {{0, 2, 3, 1}, {4, 5, 7, 6}, {0, 4, 6, 2}, {1, 3, 7, 5}, {0, 1, 5, 4},
            {2, 6, 7, 3}};

    private final ColorQuads out;
    private final float[] corners = new float[3 * 8];
    private final float[] quad = new float[12];
    private float originX;
    private float originY;
    private float originZ;
    private float[] rotation;
    private float scale;
    private boolean flat;

    Shapes(ColorQuads out) {
        this.out = out;
    }

    /** Places the following shapes at a point, turned by a rotation matrix (row-major 3x3) and scaled. */
    Shapes at(float x, float y, float z, float[] rotation, float scale, boolean flat) {
        originX = x;
        originY = y;
        originZ = z;
        this.rotation = rotation;
        this.scale = scale;
        this.flat = flat;
        return this;
    }

    /** A box around a center, given its half extents. */
    void box(float cx, float cy, float cz, float hx, float hy, float hz, int argb) {
        for (int i = 0; i < 8; i++) {
            corners[i * 3] = cx + ((i & 1) == 0 ? -hx : hx);
            corners[i * 3 + 1] = cy + ((i & 2) == 0 ? -hy : hy);
            corners[i * 3 + 2] = cz + ((i & 4) == 0 ? -hz : hz);
        }
        for (int[] face : BOX_FACES) {
            for (int corner = 0; corner < 4; corner++) {
                System.arraycopy(corners, face[corner] * 3, quad, corner * 3, 3);
            }
            quad(argb);
        }
    }

    /** An ellipsoid around a center, given its radii: 10 bands of 20 quads. */
    void sphere(float cx, float cy, float cz, float rx, float ry, float rz, int argb) {
        for (int band = 0; band < 10; band++) {
            double top = Math.PI * band / 10;
            double bottom = Math.PI * (band + 1) / 10;
            for (int slice = 0; slice < 20; slice++) {
                double from = Math.PI * 2 * slice / 20;
                double to = Math.PI * 2 * (slice + 1) / 20;
                spherePoint(0, cx, cy, cz, rx, ry, rz, top, from);
                spherePoint(1, cx, cy, cz, rx, ry, rz, bottom, from);
                spherePoint(2, cx, cy, cz, rx, ry, rz, bottom, to);
                spherePoint(3, cx, cy, cz, rx, ry, rz, top, to);
                quad(argb);
            }
        }
    }

    private void spherePoint(int corner, float cx, float cy, float cz, float rx, float ry, float rz, double polar,
                             double azimuth) {
        quad[corner * 3] = cx + rx * (float) (Math.sin(polar) * Math.cos(azimuth));
        quad[corner * 3 + 1] = cy + ry * (float) Math.cos(polar);
        quad[corner * 3 + 2] = cz + rz * (float) (Math.sin(polar) * Math.sin(azimuth));
    }

    /** Eight triangles up to a tip and eight down to another, around an octagon turned by {@code angle}. */
    void bipyramid(float radius, float top, float bottom, double angle, int argb) {
        for (int i = 0; i < 8; i++) {
            double from = angle + i * Math.PI / 4;
            double to = angle + (i + 1) * Math.PI / 4;
            float x0 = (float) Math.cos(from) * radius;
            float z0 = (float) Math.sin(from) * radius;
            float x1 = (float) Math.cos(to) * radius;
            float z1 = (float) Math.sin(to) * radius;
            triangle(0, top, 0, x1, 0, z1, x0, 0, z0, argb);
            triangle(0, -bottom, 0, x0, 0, z0, x1, 0, z1, argb);
        }
    }

    /** A flat band of 48 quads, {@code halfWidth} either side of the radius, in the plane the rotation turns XZ to. */
    void ring(float radius, float halfWidth, float[] ringRotation, int argb) {
        for (int i = 0; i < 48; i++) {
            double from = Math.PI * 2 * i / 48;
            double to = Math.PI * 2 * (i + 1) / 48;
            ringPoint(0, radius - halfWidth, from, ringRotation);
            ringPoint(1, radius + halfWidth, from, ringRotation);
            ringPoint(2, radius + halfWidth, to, ringRotation);
            ringPoint(3, radius - halfWidth, to, ringRotation);
            quad(argb);
        }
    }

    private void ringPoint(int corner, float radius, double angle, float[] m) {
        float x = (float) Math.cos(angle) * radius;
        float z = (float) Math.sin(angle) * radius;
        quad[corner * 3] = m[0] * x + m[2] * z;
        quad[corner * 3 + 1] = m[3] * x + m[5] * z;
        quad[corner * 3 + 2] = m[6] * x + m[8] * z;
    }

    private void triangle(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
                          int argb) {
        quad[0] = ax;
        quad[1] = ay;
        quad[2] = az;
        quad[3] = bx;
        quad[4] = by;
        quad[5] = bz;
        quad[6] = cx;
        quad[7] = cy;
        quad[8] = cz;
        quad[9] = cx;
        quad[10] = cy;
        quad[11] = cz;
        quad(argb);
    }

    /** Emits {@link #quad}'s four local corners, shaded by the face's local normal. */
    private void quad(int argb) {
        int color = argb;
        if (!flat) {
            float ux = quad[3] - quad[0];
            float uy = quad[4] - quad[1];
            float uz = quad[5] - quad[2];
            float vx = quad[6] - quad[0];
            float vy = quad[7] - quad[1];
            float vz = quad[8] - quad[2];
            float[] normal = normalize(uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx);
            float light = Math.max(0, normal[0] * LIGHT[0] + normal[1] * LIGHT[1] + normal[2] * LIGHT[2]);
            color = Colors.lerp(argb, argb & 0xFF000000, 1 - (0.68 + 0.32 * light));
        }
        float[] m = rotation;
        for (int corner = 0; corner < 4; corner++) {
            float x = quad[corner * 3] * scale;
            float y = quad[corner * 3 + 1] * scale;
            float z = quad[corner * 3 + 2] * scale;
            out.vertex(originX + m[0] * x + m[1] * y + m[2] * z, originY + m[3] * x + m[4] * y + m[5] * z,
                    originZ + m[6] * x + m[7] * y + m[8] * z, color);
        }
    }

    private static float[] normalize(float x, float y, float z) {
        float length = (float) Math.sqrt(x * x + y * y + z * z);
        return length < 1e-12f ? new float[3] : new float[] {x / length, y / length, z / length};
    }

    /** Row-major 3x3 rotations. Angles are radians, counterclockwise looking down the positive axis. */
    static final class Rotation {
        static final float[] IDENTITY = {1, 0, 0, 0, 1, 0, 0, 0, 1};

        private Rotation() {
        }

        static float[] y(double angle) {
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            return new float[] {cos, 0, sin, 0, 1, 0, -sin, 0, cos};
        }

        static float[] x(double angle) {
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            return new float[] {1, 0, 0, 0, cos, -sin, 0, sin, cos};
        }

        /** About a unit axis. */
        static float[] axis(double angle, float x, float y, float z) {
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            float t = 1 - cos;
            return new float[] {
                    t * x * x + cos, t * x * y - sin * z, t * x * z + sin * y,
                    t * x * y + sin * z, t * y * y + cos, t * y * z - sin * x,
                    t * x * z - sin * y, t * y * z + sin * x, t * z * z + cos};
        }

        /** The product {@code second * first}: turns a vector by {@code first}, then by {@code second}. */
        static float[] then(float[] second, float[] first) {
            float[] product = new float[9];
            for (int row = 0; row < 3; row++) {
                for (int column = 0; column < 3; column++) {
                    product[row * 3 + column] = second[row * 3] * first[column]
                            + second[row * 3 + 1] * first[3 + column] + second[row * 3 + 2] * first[6 + column];
                }
            }
            return product;
        }
    }
}
