package cc.recte.module.impl.cosmetic;

/**
 * Articulated membrane wings: 16 outline points (bones and a scalloped trailing edge), 13 billowing membrane points,
 * 26 panels, 10 bones and 2 joints per wing. Built per wearer per frame in the body part's frame.
 */
public final class LuminousWings {
    /** Draw passes in order. Halo, detail and glow add light; the surface blends over what is behind it. */
    public enum Pass {
        HALO(CosmeticBlend.ADDITIVE), SURFACE(CosmeticBlend.TRANSLUCENT), DETAIL(CosmeticBlend.ADDITIVE),
        GLOW(CosmeticBlend.ADDITIVE);

        private final CosmeticBlend blend;

        Pass(CosmeticBlend blend) {
            this.blend = blend;
        }

        public CosmeticBlend blend() {
            return blend;
        }
    }

    private static final int OUTLINE = 16;
    private static final int POINTS = 29;
    private static final float SPAN = 1.52f;
    private static final int[] RING = {4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 0};
    /** Bones as (from, to, width in blocks, has a ridge). */
    private static final int[][] BONE_POINTS = {
            {0, 1}, {1, 2}, {2, 3}, {3, 4}, {2, 19}, {19, 7}, {2, 22}, {22, 10}, {2, 25}, {25, 13}};
    private static final float[] BONE_WIDTHS = {0.028f, 0.024f, 0.019f, 0.012f, 0.013f, 0.008f, 0.012f, 0.007f, 0.010f, 0.005f};
    private static final int RIDGED_BONES = 3;
    private static final int MEMBRANE_SHADE = 0xFF131524;
    /** The body frame's unit is 0.9375 blocks (the player model's scale); widths are given in blocks. */
    private static final float UNITS_PER_BLOCK = 1 / 0.9375f;
    /** The 16 outline points at rest, wing-local blocks: +x outward, +y up, +z out of the membrane. */
    static final float[] REST = restPoints();

    private LuminousWings() {
    }

    /** The wings for one frame. Colors cycle with seconds; crouching is this frame's pose, not the smoothed one. */
    public static Frame pose(WingMotion motion, float size, int color1, int color2, float seconds, boolean crouching) {
        float flight = motion.rampedFlight();
        float f = WingMotion.clamp01(flight);
        float c = WingMotion.clamp01(motion.crouch);
        float dive = WingMotion.clamp01(motion.dive) * f;
        float boost = WingMotion.clamp01(motion.boost) * f;

        // One flap cycle every 2.6 seconds of the wearer's age.
        float phase = motion.age * 0.12f;
        float[] local = animatedPoints(motion, phase, f, dive, boost);

        float openScale = 1 - 0.24f * f;
        float wingScale = 1 - 0.08f * f;
        float walkSpread = 7 * (1 - f) + 2 * f;
        float amplitude = (11 * (1 - f) + 1.5f * f) * (1 - 0.8f * dive);
        float splay = -6 - 3 * c;
        float sweep = 40 * dive + boost * (8 + 16 * sin(motion.boostPhase));
        float flap = (sin(phase) + 0.16f * sin(2 * phase)) * amplitude;
        float yaw = (18 + flap + WingMotion.clamp01(motion.walk) * walkSpread) * openScale + sweep;
        float roll = splay + 3.5f * cos(phase);

        Frame frame = new Frame(
                Argb.mix(color1, color2, (sin(2 * seconds) + 1) / 2),
                Argb.mix(color1, color2, (sin(2 * seconds + 2.1f) + 1) / 2),
                size, 0.88f + 0.12f * sin(phase - 0.25f));
        for (int side = 0; side < 2; side++) {
            float sign = side == 0 ? -1 : 1;
            // Wing root: just under the neck pivot and 0.17 behind the torso, in a frame that is upright, block-sized
            // and right-handed toward the player's right.
            Affine wing = new Affine()
                    .translate(0, 1.501f + (crouching ? 0.125f : 0), 0)
                    .scale(-UNITS_PER_BLOCK, -UNITS_PER_BLOCK, UNITS_PER_BLOCK)
                    .translate(0, 1.38f, 0.16f)
                    .scale(size * wingScale)
                    .translate(sign * 0.09f, 0, 0.025f)
                    .rotateY(radians(-sign * yaw))
                    .rotateZ(radians(sign * roll))
                    .rotateX(radians(-3));
            wing.unitZ(frame.normals[side]);
            for (int i = 0; i < POINTS; i++) {
                wing.transform(sign * local[i * 3], local[i * 3 + 1], local[i * 3 + 2], frame.points[side], i * 3);
            }
        }
        return frame;
    }

    /** The rest outline with the wrist's membrane points, then the hand folded, drooped and pushed by flight. */
    private static float[] animatedPoints(WingMotion motion, float phase, float f, float dive, float boost) {
        float[] p = new float[POINTS * 3];
        System.arraycopy(REST, 0, p, 0, OUTLINE * 3);
        float billow = 0.075f + 0.018f * sin(phase - 0.7f);
        for (int i = 0; i < 13; i++) {
            int outer = RING[i] * 3;
            int mid = (OUTLINE + i) * 3;
            p[mid] = (p[6] + p[outer]) / 2;
            p[mid + 1] = (p[7] + p[outer + 1]) / 2;
            p[mid + 2] = (p[8] + p[outer + 2]) / 2 + (i % 3 != 0 ? billow : 0.008f);
        }

        float extra = radians(-14 * dive + 10 * boost * cos(motion.boostPhase - 0.55f));
        float fold = radians(8 + 7 * sin(phase - 0.65f) + 5 * WingMotion.clamp01(motion.walk) + 7 * motion.crouch);
        float droop = radians(-4 * motion.crouch + 2 * sin(phase - 0.95f));
        float damp = 1 - 0.7f * f;
        float wristX = p[6];
        float wristY = p[7];
        float wristZ = p[8];
        for (int j = 3; j < POINTS; j++) {
            int k = j * 3;
            float weight = WingMotion.clamp01(p[k] / 0.48f);
            float a = fold * weight * damp + extra * weight;
            float b = droop * weight * damp;
            float dx = p[k] - wristX;
            float dy = p[k + 1] - wristY;
            float dz = p[k + 2] - wristZ;
            float x1 = dx * cos(a) + dz * sin(a);
            float z1 = -dx * sin(a) + dz * cos(a);
            p[k] = wristX + x1 * cos(b) - dy * sin(b);
            p[k + 1] = wristY + x1 * sin(b) + dy * cos(b);
            p[k + 2] = wristZ + z1;
        }
        return p;
    }

    private static float[] restPoints() {
        float[] p = new float[OUTLINE * 3];
        set(p, 0, 0, 0, 0);
        set(p, 1, 0.21f, 0.29f, -0.015f);
        set(p, 2, 0.48f, 0.47f, 0.045f);
        set(p, 3, 1.14f, 0.49f, 0.05f);
        set(p, 4, 1.52f, 0.12f, 0.08f);
        set(p, 7, 1.18f, -0.45f, 0.06f);
        set(p, 10, 0.68f, -0.55f, 0.03f);
        set(p, 13, 0.1f, -0.7f, 0.005f);
        // Scalloped trailing edge: a quadratic curve between finger tips, its control point pulled toward the wrist.
        float[] depth = {0.27f, 0.2f, 0.2f, 0.1f};
        for (int k = 0; k < 4; k++) {
            int a = RING[3 * k] * 3;
            int b = RING[3 * k + 3] * 3;
            for (int s = 1; s <= 2; s++) {
                float u = s / 3f;
                int target = RING[3 * k + s] * 3;
                for (int axis = 0; axis < 3; axis++) {
                    float control = lerp((p[a + axis] + p[b + axis]) / 2, p[6 + axis], depth[k] * 2);
                    p[target + axis] = lerp(lerp(p[a + axis], control, u), lerp(control, p[b + axis], u), u);
                }
            }
        }
        return p;
    }

    private static void set(float[] points, int index, float x, float y, float z) {
        points[index * 3] = x;
        points[index * 3 + 1] = y;
        points[index * 3 + 2] = z;
    }

    /** Both wings of one wearer for one frame. Immutable once built, so it can be drawn later in the frame. */
    public static final class Frame {
        private final float[][] points = new float[2][POINTS * 3];
        private final float[][] normals = new float[2][3];
        private final int primary;
        private final int secondary;
        private final float size;
        private final float pulse;

        private Frame(int primary, int secondary, float size, float pulse) {
            this.primary = primary;
            this.secondary = secondary;
            this.size = size;
            this.pulse = pulse;
        }

        /** True when the colors leave anything to see in an additive pass. */
        public boolean glows() {
            return Argb.alpha(primary) > 0 || Argb.alpha(secondary) > 0;
        }

        /** Emits one pass for both wings. The camera position is in the same frame as the geometry. */
        public void emit(Pass pass, QuadSink sink, float cameraX, float cameraY, float cameraZ) {
            Ribbons ribbons = new Ribbons(sink, cameraX, cameraY, cameraZ);
            for (int side = 0; side < 2; side++) {
                float[] p = points[side];
                switch (pass) {
                    case HALO:
                        outline(ribbons, p, 0.047f, true);
                        break;
                    case SURFACE:
                        surface(sink, ribbons, p, normals[side]);
                        break;
                    case DETAIL:
                        outline(ribbons, p, 0.008f, false);
                        break;
                    case GLOW:
                        glow(ribbons, p);
                        break;
                    default:
                        throw new IllegalArgumentException(pass.name());
                }
            }
        }

        private void outline(Ribbons ribbons, float[] p, float width, boolean halo) {
            for (int i = 0; i < OUTLINE; i++) {
                int j = (i + 1) % OUTLINE;
                ribbons.ribbon(p, i, j, width * size * UNITS_PER_BLOCK, lineColor(i, halo), lineColor(j, halo));
            }
        }

        private void surface(QuadSink sink, Ribbons ribbons, float[] p, float[] normal) {
            for (int i = 0; i < 12; i++) {
                quad(sink, p, 2, OUTLINE + i, OUTLINE + i + 1, 2);
                quad(sink, p, OUTLINE + i, RING[i], RING[i + 1], OUTLINE + i + 1);
            }
            quad(sink, p, 0, 1, 2, 28);
            quad(sink, p, 2, 3, 4, OUTLINE);
            for (int i = 0; i < BONE_POINTS.length; i++) {
                int a = BONE_POINTS[i][0];
                int b = BONE_POINTS[i][1];
                float width = BONE_WIDTHS[i] * size * UNITS_PER_BLOCK;
                ribbons.ribbon(p, a, b, width, lineColor(a, false), lineColor(b, false));
                if (i < RIDGED_BONES) {
                    ridge(sink, p, a, b, normal, width);
                }
            }
            joint(sink, p, 1, 0, 2, normal, 0.045f * size * UNITS_PER_BLOCK);
            joint(sink, p, 2, 1, 3, normal, 0.036f * size * UNITS_PER_BLOCK);
        }

        /**
         * Without a bloom pass, the glowing silhouette and the wrist's four bones are drawn as soft lines: a wide
         * faint ribbon, a narrower brighter one and a thin whitened core.
         */
        private void glow(Ribbons ribbons, float[] p) {
            for (int i = 0; i < OUTLINE; i++) {
                softLine(ribbons, p, i, (i + 1) % OUTLINE, 0.016f);
            }
            for (int[] bone : BONE_POINTS) {
                if (bone[0] == 2) {
                    softLine(ribbons, p, 2, bone[1], 0.010f);
                }
            }
        }

        private void softLine(Ribbons ribbons, float[] p, int a, int b, float width) {
            float w = width * size * UNITS_PER_BLOCK;
            int colorA = lineColor(a, false);
            int colorB = lineColor(b, false);
            ribbons.ribbon(p, a, b, w * 2.5f, Argb.scaleAlpha(colorA, 0.07f), Argb.scaleAlpha(colorB, 0.07f));
            ribbons.ribbon(p, a, b, w * 1.25f, Argb.scaleAlpha(colorA, 0.3f), Argb.scaleAlpha(colorB, 0.3f));
            ribbons.ribbon(p, a, b, w * 0.23f, Argb.withAlpha(Argb.mix(colorA, 0xFFFFFFFF, 0.48f), Argb.alpha(colorA)),
                    Argb.withAlpha(Argb.mix(colorB, 0xFFFFFFFF, 0.48f), Argb.alpha(colorB)));
        }

        private void quad(QuadSink sink, float[] p, int a, int b, int c, int d) {
            vertex(sink, p, a, surfaceColor(a));
            vertex(sink, p, b, surfaceColor(b));
            vertex(sink, p, c, surfaceColor(c));
            vertex(sink, p, d, surfaceColor(d));
        }

        /** A strip along the membrane normal, so the arm bones keep their thickness when seen edge-on. */
        private void ridge(QuadSink sink, float[] p, int a, int b, float[] n, float width) {
            float k = width * 0.4f;
            int colorA = lineColor(a, false);
            int colorB = lineColor(b, false);
            offsetVertex(sink, p, a, n, k, Argb.scaleAlpha(colorA, 0.72f));
            offsetVertex(sink, p, b, n, k, Argb.scaleAlpha(colorB, 0.72f));
            offsetVertex(sink, p, b, n, -k, Argb.scaleAlpha(colorB, 0.45f));
            offsetVertex(sink, p, a, n, -k, Argb.scaleAlpha(colorA, 0.45f));
        }

        /** A diamond in the membrane plane over a joint. */
        private void joint(QuadSink sink, float[] p, int center, int from, int to, float[] n, float radius) {
            float ux = p[to * 3] - p[from * 3];
            float uy = p[to * 3 + 1] - p[from * 3 + 1];
            float uz = p[to * 3 + 2] - p[from * 3 + 2];
            float ul = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
            ux = ux / ul * radius;
            uy = uy / ul * radius;
            uz = uz / ul * radius;
            float vx = uy * n[2] - uz * n[1];
            float vy = uz * n[0] - ux * n[2];
            float vz = ux * n[1] - uy * n[0];
            float vl = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
            vx = vx / vl * radius;
            vy = vy / vl * radius;
            vz = vz / vl * radius;
            float cx = p[center * 3];
            float cy = p[center * 3 + 1];
            float cz = p[center * 3 + 2];
            int color = lineColor(center, false);
            sink.vertex(cx + ux, cy + uy, cz + uz, 0, 0, color);
            sink.vertex(cx + vx, cy + vy, cz + vz, 0, 0, Argb.scaleAlpha(color, 0.75f));
            sink.vertex(cx - ux, cy - uy, cz - uz, 0, 0, Argb.scaleAlpha(color, 0.55f));
            sink.vertex(cx - vx, cy - vy, cz - vz, 0, 0, color);
        }

        /** The span gradient: inner points take the first color, the tip the second. */
        private int base(int index) {
            float span = index < OUTLINE ? WingMotion.clamp01(REST[index * 3] / SPAN) : 0.4f;
            return Argb.mix(primary, secondary, span);
        }

        /** Dark, opaque toward the root and the membrane's middle; bright and thin at the edge. */
        private int surfaceColor(int index) {
            int base = base(index);
            float toBase;
            int alpha;
            if (index >= OUTLINE) {
                toBase = (index - OUTLINE) % 3 != 0 ? 0.90f : 0.56f;
                alpha = 212;
            } else if (index < 3) {
                toBase = 0.30f;
                alpha = 225;
            } else {
                toBase = 0.62f;
                alpha = 145;
            }
            return Argb.withAlpha(Argb.mix(MEMBRANE_SHADE, base, toBase), Math.round(alpha * Argb.alpha(base) / 255f));
        }

        private int lineColor(int index, boolean halo) {
            int base = base(index);
            int color = Argb.mix(base, 0xFFFFFFFF, halo ? 0.22f : 0.38f);
            return Argb.withAlpha(color, Math.round((halo ? 88 : 215) * pulse * Argb.alpha(base) / 255f));
        }
    }

    /** Camera-facing ribbons along segments between frame points. */
    private static final class Ribbons {
        private final QuadSink sink;
        private final float cameraX;
        private final float cameraY;
        private final float cameraZ;

        Ribbons(QuadSink sink, float cameraX, float cameraY, float cameraZ) {
            this.sink = sink;
            this.cameraX = cameraX;
            this.cameraY = cameraY;
            this.cameraZ = cameraZ;
        }

        void ribbon(float[] p, int a, int b, float width, int colorA, int colorB) {
            float ax = p[a * 3];
            float ay = p[a * 3 + 1];
            float az = p[a * 3 + 2];
            float dx = p[b * 3] - ax;
            float dy = p[b * 3 + 1] - ay;
            float dz = p[b * 3 + 2] - az;
            if (dx * dx + dy * dy + dz * dz < 1e-10f) {
                return;
            }
            float vx = cameraX - ax;
            float vy = cameraY - ay;
            float vz = cameraZ - az;
            float sx = dy * vz - dz * vy;
            float sy = dz * vx - dx * vz;
            float sz = dx * vy - dy * vx;
            float length = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
            if (length < 1e-8f) {
                // Looking straight down the segment: any side vector will do.
                sx = dz;
                sy = 0;
                sz = -dx;
                length = (float) Math.sqrt(sx * sx + sz * sz);
                if (length < 1e-8f) {
                    sx = 1;
                    length = 1;
                }
            }
            float k = width / (2 * length);
            sx *= k;
            sy *= k;
            sz *= k;
            float bx = ax + dx;
            float by = ay + dy;
            float bz = az + dz;
            sink.vertex(ax + sx, ay + sy, az + sz, 0, 0, colorA);
            sink.vertex(bx + sx, by + sy, bz + sz, 0, 0, colorB);
            sink.vertex(bx - sx, by - sy, bz - sz, 0, 0, colorB);
            sink.vertex(ax - sx, ay - sy, az - sz, 0, 0, colorA);
        }
    }

    private static void vertex(QuadSink sink, float[] p, int index, int color) {
        sink.vertex(p[index * 3], p[index * 3 + 1], p[index * 3 + 2], 0, 0, color);
    }

    private static void offsetVertex(QuadSink sink, float[] p, int index, float[] n, float k, int color) {
        sink.vertex(p[index * 3] + n[0] * k, p[index * 3 + 1] + n[1] * k, p[index * 3 + 2] + n[2] * k, 0, 0, color);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    static float radians(float degrees) {
        return degrees * (float) (Math.PI / 180);
    }

    static float sin(float radians) {
        return (float) Math.sin(radians);
    }

    static float cos(float radians) {
        return (float) Math.cos(radians);
    }
}
