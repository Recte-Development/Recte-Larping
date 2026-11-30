package cc.recte.module.impl.cosmetic;

/**
 * Builds the procedural pets out of flat-shaded quads: ellipsoids, boxes, eight-sided tubes, double pyramids and
 * rings, in the pet's own frame (+Y up, +Z the face, blocks before scaling). Each quad takes one color, darkened by a
 * light that turns with the pet and then changed by the pet's surface finish as seen from the camera. The vertex
 * orders are the reference's, and so are its normals: they point inward on ellipsoids and tubes, which makes round
 * parts look lit from below.
 */
final class PetShapes {
    private static final double LIGHT_X;
    private static final double LIGHT_Y;
    private static final double LIGHT_Z;
    private static final int[][] BOX_FACES = {{0, 2, 3, 1}, {4, 5, 7, 6}, {0, 4, 6, 2}, {1, 3, 7, 5}, {0, 1, 5, 4},
            {2, 6, 7, 3}};

    static {
        double length = Math.sqrt(0.35 * 0.35 + 0.8 * 0.8 + 0.45 * 0.45);
        LIGHT_X = -0.35 / length;
        LIGHT_Y = 0.8 / length;
        LIGHT_Z = 0.45 / length;
    }

    private final QuadSink sink;
    /** Pet frame to camera-relative world, scale included. */
    private final Affine place;
    /** The pet's rotation alone, for normals. */
    private final Affine turn;
    private final float scale;
    private final boolean flat;
    private final PetFinish finish;
    private final double viewX;
    private final double viewY;
    private final double viewZ;
    private final double[] corners = new double[12];
    private final float[] out = new float[3];

    /**
     * @param flat colors exactly as given, for the glow pass
     * @param viewX the direction from the pet to the camera, normalized
     */
    PetShapes(QuadSink sink, float centerX, float centerY, float centerZ, Affine rotation, float scale, boolean flat,
            PetFinish finish, double viewX, double viewY, double viewZ) {
        this.sink = sink;
        this.turn = rotation;
        this.place = new Affine().translate(centerX, centerY, centerZ);
        place.multiply(rotation);
        place.scale(scale);
        this.flat = flat;
        this.finish = finish;
        this.viewX = viewX;
        this.viewY = viewY;
        this.viewZ = viewZ;
        this.scale = scale;
    }

    /** A frame at a point of this one, turned further by the given rotation (applied after this frame's). */
    PetShapes child(double x, double y, double z, Affine rotation) {
        place.transform((float) x, (float) y, (float) z, out, 0);
        Affine combined = turn.copy();
        combined.multiply(rotation);
        return new PetShapes(sink, out[0], out[1], out[2], combined, scale, flat, finish, viewX, viewY, viewZ);
    }

    boolean isGlowPass() {
        return flat;
    }

    void quad(double[] p, int color) {
        double ux = p[3] - p[0];
        double uy = p[4] - p[1];
        double uz = p[5] - p[2];
        double vx = p[6] - p[0];
        double vy = p[7] - p[1];
        double vz = p[8] - p[2];
        double nx = uy * vz - uz * vy;
        double ny = uz * vx - ux * vz;
        double nz = ux * vy - uy * vx;
        double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
        // The 1.21 Vec3.normalize rule: tiny parts get no normal, so they take the flat 0.68 and face the camera.
        if (length < 1.0E-5F) {
            nx = ny = nz = 0;
        } else {
            nx /= length;
            ny /= length;
            nz /= length;
        }
        int c = color;
        if (!flat) {
            double k = 0.68 + 0.32 * Math.max(0, nx * LIGHT_X + ny * LIGHT_Y + nz * LIGHT_Z);
            c = Argb.mix(color, color & 0xFF000000, (float) (1 - k));
            turn.transform((float) nx, (float) ny, (float) nz, out, 0);
            double worldX = out[0];
            double worldY = out[1];
            double worldZ = out[2];
            double ndv = Math.abs(worldX * viewX + worldY * viewY + worldZ * viewZ);
            c = finish.color(c, color, worldX, worldY, worldZ, ndv, LIGHT_X, LIGHT_Y, LIGHT_Z);
        }
        for (int corner = 0; corner < 4; corner++) {
            place.transform((float) p[corner * 3], (float) p[corner * 3 + 1], (float) p[corner * 3 + 2], out, 0);
            sink.vertex(out[0], out[1], out[2], 0, 0, c);
        }
    }

    void quad(double ax, double ay, double az, double bx, double by, double bz, double cx, double cy, double cz,
            double dx, double dy, double dz, int color) {
        double[] p = corners;
        p[0] = ax;
        p[1] = ay;
        p[2] = az;
        p[3] = bx;
        p[4] = by;
        p[5] = bz;
        p[6] = cx;
        p[7] = cy;
        p[8] = cz;
        p[9] = dx;
        p[10] = dy;
        p[11] = dz;
        quad(p, color);
    }

    void tri(double ax, double ay, double az, double bx, double by, double bz, double cx, double cy, double cz,
            int color) {
        quad(ax, ay, az, bx, by, bz, cx, cy, cz, cx, cy, cz, color);
    }

    /** 200 quads: 10 rings from the top pole down, 20 segments around. */
    void ellipsoid(double cx, double cy, double cz, double rx, double ry, double rz, int color) {
        for (int i = 0; i < 10; i++) {
            double t0 = Math.PI * i / 10;
            double t1 = Math.PI * (i + 1) / 10;
            double sin0 = Math.sin(t0);
            double cos0 = Math.cos(t0);
            double sin1 = Math.sin(t1);
            double cos1 = Math.cos(t1);
            for (int j = 0; j < 20; j++) {
                double p0 = Math.PI * 2 * j / 20;
                double p1 = Math.PI * 2 * (j + 1) / 20;
                double cosP0 = Math.cos(p0);
                double sinP0 = Math.sin(p0);
                double cosP1 = Math.cos(p1);
                double sinP1 = Math.sin(p1);
                quad(cx + rx * sin0 * cosP0, cy + ry * cos0, cz + rz * sin0 * sinP0,
                        cx + rx * sin1 * cosP0, cy + ry * cos1, cz + rz * sin1 * sinP0,
                        cx + rx * sin1 * cosP1, cy + ry * cos1, cz + rz * sin1 * sinP1,
                        cx + rx * sin0 * cosP1, cy + ry * cos0, cz + rz * sin0 * sinP1, color);
            }
        }
    }

    void box(double cx, double cy, double cz, double hx, double hy, double hz, int color) {
        double[] p = corners;
        for (int[] face : BOX_FACES) {
            for (int corner = 0; corner < 4; corner++) {
                int k = face[corner];
                p[corner * 3] = cx + ((k & 1) != 0 ? hx : -hx);
                p[corner * 3 + 1] = cy + ((k & 2) != 0 ? hy : -hy);
                p[corner * 3 + 2] = cz + ((k & 4) != 0 ? hz : -hz);
            }
            quad(p, color);
        }
    }

    /** 16 triangles around the origin: eight edges at radius r, apexes at +top and -bottom. */
    void bipyramid(double r, double top, double bottom, double phase, int color) {
        for (int k = 0; k < 8; k++) {
            double a0 = phase + k * Math.PI / 4;
            double a1 = phase + (k + 1) * Math.PI / 4;
            double x0 = Math.cos(a0) * r;
            double z0 = Math.sin(a0) * r;
            double x1 = Math.cos(a1) * r;
            double z1 = Math.sin(a1) * r;
            tri(0, top, 0, x1, 0, z1, x0, 0, z0, color);
            tri(0, -bottom, 0, x0, 0, z0, x1, 0, z1, color);
        }
    }

    /** A flat annulus of 48 quads in the XZ plane of the given rotation, from radius - width to radius + width. */
    void ring(double radius, double width, Affine rotation, int color) {
        double[] p = corners;
        for (int k = 0; k < 48; k++) {
            double a0 = Math.PI * 2 * k / 48;
            double a1 = Math.PI * 2 * (k + 1) / 48;
            ringPoint(rotation, radius - width, a0, p, 0);
            ringPoint(rotation, radius + width, a0, p, 1);
            ringPoint(rotation, radius + width, a1, p, 2);
            ringPoint(rotation, radius - width, a1, p, 3);
            quad(p, color);
        }
    }

    private void ringPoint(Affine rotation, double radius, double angle, double[] p, int corner) {
        rotation.transform((float) (Math.cos(angle) * radius), 0, (float) (Math.sin(angle) * radius), out, 0);
        p[corner * 3] = out[0];
        p[corner * 3 + 1] = out[1];
        p[corner * 3 + 2] = out[2];
    }

    /** An open eight-sided tube from a (radius ra) to b (radius rb). */
    void tube(double ax, double ay, double az, double bx, double by, double bz, double ra, double rb, int color) {
        double[] d = normalized(bx - ax, by - ay, bz - az);
        double[] u = Math.abs(d[1]) > 0.9 ? normalized(0, d[2], -d[1]) : normalized(-d[2], 0, d[0]);
        double[] v = normalized(d[1] * u[2] - d[2] * u[1], d[2] * u[0] - d[0] * u[2], d[0] * u[1] - d[1] * u[0]);
        for (int k = 0; k < 8; k++) {
            double c0 = Math.cos(k * Math.PI / 4);
            double s0 = Math.sin(k * Math.PI / 4);
            double c1 = Math.cos((k + 1) * Math.PI / 4);
            double s1 = Math.sin((k + 1) * Math.PI / 4);
            double o0x = u[0] * c0 + v[0] * s0;
            double o0y = u[1] * c0 + v[1] * s0;
            double o0z = u[2] * c0 + v[2] * s0;
            double o1x = u[0] * c1 + v[0] * s1;
            double o1y = u[1] * c1 + v[1] * s1;
            double o1z = u[2] * c1 + v[2] * s1;
            quad(ax + o0x * ra, ay + o0y * ra, az + o0z * ra, bx + o0x * rb, by + o0y * rb, bz + o0z * rb,
                    bx + o1x * rb, by + o1y * rb, bz + o1z * rb, ax + o1x * ra, ay + o1y * ra, az + o1z * ra, color);
        }
    }

    /** Two eyes at x = +-sep: white, pupil and, unless blinking, a glint. */
    void eyes(double sep, double y, double z, double size, int glint, boolean blink) {
        for (int s = -1; s <= 1; s += 2) {
            ellipsoid(s * sep, y, z, size, blink ? 0.003 : size * 0.8, size * 0.5, 0xFFF5F3E8);
            ellipsoid(s * sep, y - 0.001, z + size * 0.43, size * 0.42, blink ? 0.002 : size * 0.55, size * 0.18,
                    0xFF171721);
            if (!blink) {
                ellipsoid(s * sep - size * 0.12, y + size * 0.2, z + size * 0.62, size * 0.12, size * 0.12,
                        size * 0.08, glint);
            }
        }
    }

    /** The 1.21 Vec3.normalize rule: a vector shorter than 1e-5 becomes zero. */
    static double[] normalized(double x, double y, double z) {
        double length = Math.sqrt(x * x + y * y + z * z);
        if (length < 1.0E-5F) {
            return new double[] {0, 0, 0};
        }
        return new double[] {x / length, y / length, z / length};
    }
}
