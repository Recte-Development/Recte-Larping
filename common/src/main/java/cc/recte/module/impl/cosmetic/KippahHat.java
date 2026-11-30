package cc.recte.module.impl.cosmetic;

/**
 * A skullcap: a disc of fabric laid over the back of the bare head, bending over its rounded top edges and down the
 * back, domed in the middle, with darker radial seams, an embroidered Star of David and a stitched hem. Positions
 * are in head-top space (y up from the head top, +z the back of the head) and are cached for the last size.
 */
final class KippahHat {
    private static final int QUADS = 780;
    private static final int DOME = 0;
    private static final int STAR = 1;
    private static final int HEM = 2;
    private static final double TOP_HALF = 0.222;
    private static final double EDGE_RADIUS = 0.028;
    private static final double EDGE_ARC = 0.0439822971502571;
    /** Clears the skin's hat layer, which stands 0.03125 off the head. */
    private static final double CLEARANCE = 0.0315;

    private static Geometry cached;

    private KippahHat() {
    }

    /**
     * Emits the cap in head-part space. Colors carry the opacity; the hem shows only with the outline, and lit
     * (0..1) dims everything with the world light.
     */
    static void emit(QuadSink sink, float radius, float height, float offset, int fabric, int star, boolean outline,
            float lit) {
        Geometry g = geometry(radius, height, offset);
        int hem = Argb.mix(fabric, star, 0.72f);
        for (int q = 0; q < QUADS; q++) {
            int kind = g.kinds[q];
            if (kind == HEM && !outline) {
                continue;
            }
            int color = kind == STAR ? star : kind == HEM ? hem : fabric;
            for (int corner = 0; corner < 4; corner++) {
                int i = q * 4 + corner;
                float k = g.lights[i] * lit;
                int shaded = color & 0xFF000000 | channel(color >> 16, k) << 16 | channel(color >> 8, k) << 8
                        | channel(color, k);
                sink.vertex(g.positions[i * 3], -0.5f - g.positions[i * 3 + 1], g.positions[i * 3 + 2], 0, 0, shaded);
            }
        }
    }

    private static int channel(int value, float k) {
        return Math.min((int) ((value & 0xFF) * k), 255);
    }

    static synchronized Geometry geometry(float radius, float height, float offset) {
        if (cached == null || cached.radius != radius || cached.height != height || cached.offset != offset) {
            cached = new Geometry(radius, height, offset);
        }
        return cached;
    }

    static final class Geometry {
        final float radius;
        final float height;
        final float offset;
        final float[] positions = new float[QUADS * 4 * 3];
        final float[] lights = new float[QUADS * 4];
        final byte[] kinds = new byte[QUADS];
        private int vertices;
        private final double[] point = new double[6];

        Geometry(float radius, float height, float offset) {
            this.radius = radius;
            this.height = height;
            this.offset = offset;
            dome();
            skirt();
            star();
            hem();
        }

        private void dome() {
            for (int ring = 0; ring < 12; ring++) {
                for (int j = 0; j < 48; j++) {
                    double a0 = j * Math.PI * 2 / 48;
                    double a1 = (j + 1) * Math.PI * 2 / 48;
                    kinds[vertices / 4] = DOME;
                    add(a0, ring / 12.0, seam(j, ring));
                    add(a0, (ring + 1) / 12.0, seam(j, ring + 1));
                    add(a1, (ring + 1) / 12.0, seam(j + 1, ring + 1));
                    add(a1, ring / 12.0, seam(j + 1, ring));
                }
            }
        }

        /** Eight darker radial seams every 45 degrees and alternating concentric bands. */
        private static double seam(int segment, int ring) {
            return (Math.floorMod(segment, 6) == 0 && ring > 0 ? 0.78 : 1.0) * (ring % 2 == 0 ? 1.02 : 0.97);
        }

        /** Closes the gap under the rim, down to just above the head. */
        private void skirt() {
            double base = CLEARANCE + offset - 0.001;
            for (int j = 0; j < 48; j++) {
                double a0 = j * Math.PI * 2 / 48;
                double a1 = (j + 1) * Math.PI * 2 / 48;
                kinds[vertices / 4] = DOME;
                double rimLight0 = add(a0, 1, 0.7);
                place(Math.cos(a0), Math.sin(a0), -base);
                put(rimLight0 * 0.75);
                place(Math.cos(a1), Math.sin(a1), -base);
                double rimLight1 = shade() * 0.7;
                put(rimLight1 * 0.75);
                add(a1, 1, 0.7);
            }
        }

        /** Two interlaced triangles of embroidered bars, raised a little above the fabric. */
        private void star() {
            for (int k = 0; k < 2; k++) {
                for (int side = 0; side < 3; side++) {
                    double a0 = (k + 2 * side) * Math.PI / 3 + Math.PI / 2;
                    double a1 = a0 + Math.PI * 2 / 3;
                    double u0 = 0.58 * Math.cos(a0);
                    double v0 = 0.58 * Math.sin(a0);
                    double u1 = 0.58 * Math.cos(a1);
                    double v1 = 0.58 * Math.sin(a1);
                    double length = Math.hypot(u1 - u0, v1 - v0);
                    double du = (u1 - u0) / length;
                    double dv = (v1 - v0) / length;
                    double wu = 0.04 * -dv;
                    double wv = 0.04 * du;
                    u0 -= 0.024 * du;
                    v0 -= 0.024 * dv;
                    u1 += 0.024 * du;
                    v1 += 0.024 * dv;
                    double lift = 0.0045 + 0.0015 * k;
                    for (int s = 0; s < 10; s++) {
                        double qu0 = u0 + (u1 - u0) * s / 10;
                        double qv0 = v0 + (v1 - v0) * s / 10;
                        double qu1 = u0 + (u1 - u0) * (s + 1) / 10;
                        double qv1 = v0 + (v1 - v0) * (s + 1) / 10;
                        kinds[vertices / 4] = STAR;
                        stitch(qu0 + wu, qv0 + wv, lift, 1.1);
                        stitch(qu1 + wu, qv1 + wv, lift, 1.1);
                        stitch(qu1 - wu, qv1 - wv, lift, 1.1);
                        stitch(qu0 - wu, qv0 - wv, lift, 1.1);
                    }
                }
            }
        }

        /** A stitched ring just inside the rim. */
        private void hem() {
            for (int j = 0; j < 96; j++) {
                double b0 = j * Math.PI * 2 / 96;
                double b1 = (j + 1) * Math.PI * 2 / 96;
                double light = j % 2 == 0 ? 1.06 : 0.88;
                kinds[vertices / 4] = HEM;
                stitch(0.875 * Math.cos(b0), 0.875 * Math.sin(b0), 0.0035, light);
                stitch(0.965 * Math.cos(b0), 0.965 * Math.sin(b0), 0.0035, light);
                stitch(0.965 * Math.cos(b1), 0.965 * Math.sin(b1), 0.0035, light);
                stitch(0.875 * Math.cos(b1), 0.875 * Math.sin(b1), 0.0035, light);
            }
        }

        /** A fabric vertex at angle a and fraction r of the radius; returns its light. */
        private double add(double angle, double r, double factor) {
            place(r * Math.cos(angle), r * Math.sin(angle), 0);
            double light = shade() * factor;
            put(light);
            return light;
        }

        private void stitch(double u, double v, double extra, double factor) {
            place(u, v, extra);
            put(shade() * factor);
        }

        private void put(double light) {
            positions[vertices * 3] = (float) point[0];
            positions[vertices * 3 + 1] = (float) point[1];
            positions[vertices * 3 + 2] = (float) point[2];
            lights[vertices] = (float) light;
            vertices++;
        }

        /** Light from the head-surface normal only; the dome's own curvature is not shaded. */
        private double shade() {
            double nx = point[3];
            double ny = point[4];
            double nz = point[5];
            return 0.66 + 0.3 * Math.max(0, ny) + 0.14 * Math.max(0, -0.5 * nx - 0.3 * nz + 0.6 * ny);
        }

        /**
         * The cap point at unit-disc coordinates (u toward the wearer's left, v toward the back), lifted off the
         * head surface by the clearance, the offset, the dome and extra; writes position and surface normal.
         */
        private void place(double u, double v, double extra) {
            double rho = Math.min(1, Math.hypot(u, v));
            double[] across = bend(u * radius);
            double[] along = bend(0.085 + v * radius);
            double nx = across[2];
            double ny = across[3] * along[3];
            double nz = along[2];
            double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
            nx /= length;
            ny /= length;
            nz /= length;
            double dome = height * Math.max(0, 1 - rho * rho) * across[3] * along[3];
            double lift = CLEARANCE + offset + dome + extra;
            point[0] = across[0] + nx * lift;
            point[1] = across[1] + along[1] + ny * lift;
            point[2] = along[0] + nz * lift;
            point[3] = nx;
            point[4] = ny;
            point[5] = nz;
        }

        /**
         * Walks d along the head surface from the middle of the top: flat to 0.222, a quarter round of radius
         * 0.028, then straight down the side. Returns position, drop below the top, and the normal's sine and cosine.
         */
        private static double[] bend(double d) {
            double a = Math.abs(d);
            double sign = Math.signum(d);
            if (a <= TOP_HALF) {
                return new double[] {d, 0, 0, 1};
            }
            double e = a - TOP_HALF;
            if (e <= EDGE_ARC) {
                double t = e / EDGE_RADIUS;
                return new double[] {sign * (TOP_HALF + EDGE_RADIUS * Math.sin(t)),
                        EDGE_RADIUS * (Math.cos(t) - 1), sign * Math.sin(t), Math.cos(t)};
            }
            return new double[] {sign * 0.25, -EDGE_RADIUS - (e - EDGE_ARC), sign, 0};
        }
    }
}
