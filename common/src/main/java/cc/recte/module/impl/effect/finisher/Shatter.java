package cc.recte.module.impl.effect.finisher;

import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.BodyPart;
import cc.recte.module.impl.effect.Colors;
import cc.recte.module.impl.effect.EffectSound;
import cc.recte.module.impl.effect.EffectWorld;
import cc.recte.module.impl.effect.Mesh;

/**
 * Frost climbs the body and the ground, the body shivers and cracks, then shatters: the parts and a hundred ice
 * shards fly apart, bounce once, glint on the ground and melt away.
 */
public final class Shatter extends Finisher {
    public static final int PRIMARY = 0xFF86DCFF;
    public static final int SECONDARY = 0xFFEEFCFF;
    private static final float BREAK = 1.32f;
    private static final float GRAVITY = 9.8f;
    private static final int FROST_SHARDS = 48;
    private static final int GROUND_SPIKES = 14;
    private static final int INNER_SHARDS = 40;
    private static final int SHARDS = FROST_SHARDS + GROUND_SPIKES + INNER_SHARDS;
    /** The ice shard: a lopsided double pyramid, tip up, as six corners and eight faces. */
    private static final float[] CORNERS = {0f, 1.15f, 0f, 0f, -0.8f, 0f, -0.5f, 0f, 0f, 0f, 0f, -0.32f,
            0.6f, 0.1f, 0f, 0f, 0f, 0.4f};
    private static final int[] FACES = {0, 2, 3, 0, 3, 4, 0, 4, 5, 0, 5, 2, 1, 3, 2, 1, 4, 3, 1, 5, 4, 1, 2, 5};
    /** How heavily each part is frosted: head, body, then each limb. */
    private static final int[] FROST_WEIGHTS = {6, 9, 5, 5, 5, 5};
    /** Model-pixel box sizes of the parts (width across, height, depth), for placing frost on their faces. */
    private static final float[][] BOX = {{8, 8, 8}, {8, 12, 4}, {4, 12, 4}, {4, 12, 4}, {4, 12, 4}, {4, 12, 4}};
    /** Parts and faces the cracks run across: +1 the front, -1 the back. */
    private static final int[][] CRACKS = {{1, 1}, {1, -1}, {4, 1}, {5, 1}, {2, 1}, {3, 1}, {0, 1}, {5, -1}};

    private final Pieces pieces = new Pieces();
    private final GroundMap ground;
    private final Shard[] shards = new Shard[SHARDS];
    private final float[] corner = new float[18];

    public Shatter(int victimId, Avatar avatar, long seed, int primary, int secondary) {
        super(victimId, avatar, seed, primary, secondary);
        cue(0.95f, EffectSound.AMETHYST_CHIME, 1.6f);
        cue(BREAK, EffectSound.GLASS_BREAK, 0.75f);
        cue(1.87f, EffectSound.AMETHYST_CLUSTER_FALL, 1.3f);
        ground = new GroundMap(originX, originY, originZ);
        ground.request(originX, originZ);
        ground.requestDisc(4f);
        for (int i = 0; i < SHARDS; i++) {
            shards[i] = new Shard();
        }
        layoutShards();
    }

    @Override
    public float duration() {
        return 4.6f;
    }

    @Override
    public EffectSound openingSound() {
        return EffectSound.FREEZE_HURT;
    }

    @Override
    public void tick(EffectWorld world, float age, boolean sound, float volume) {
        super.tick(world, age, sound, volume);
        ground.tick(world);
        if (pieces.released) {
            pieces.tick(world);
        } else if (age >= BREAK) {
            for (int i = 0; i < 6; i++) {
                float angle = i * (float) Math.PI / 3f + 0.8f * random(i + 14000);
                float speed = 0.9f + 0.7f * random(i + 14200);
                pieces.release(i, frozenX(i, BREAK), frozenY(i, BREAK), frozenZ(i, BREAK),
                        (float) Math.cos(angle) * speed, 0.5f + 0.8f * random(i + 14400),
                        (float) Math.sin(angle) * speed, 2.8f + 2f * random(i + 22));
            }
            float groundY = ground.center();
            for (int j = 0; j < SHARDS; j++) {
                if (shards[j].spike) {
                    shards[j].y = groundY + 0.02;
                }
                aim(shards[j], 17000 + j * 16L, groundY);
            }
        }
    }

    private float lean(float t) {
        return 0.12f * smooth(t / 0.16f);
    }

    /** Where a part stands while frozen: the body leans back stiffly about its feet. */
    private double frozenX(int i, float t) {
        return originX + restX[i] + restY[i] * Math.sin(lean(t)) * Math.sin(yaw);
    }

    private double frozenY(int i, float t) {
        return originY + restY[i] * Math.cos(lean(t));
    }

    private double frozenZ(int i, float t) {
        return originZ + restZ[i] - restY[i] * Math.sin(lean(t)) * Math.cos(yaw);
    }

    @Override
    void paint(Paint p, float t) {
        int ice = Colors.lerp(secondary, Colors.WHITE, 0.5f);
        float groundY = ground.center();
        drawBody(p, t);

        p.glow(originX, originY + 1.15, originZ, 0.35f + 0.9f * t,
                Colors.scaleAlpha(ice, 0.8f * window(t, 0f, 0.35f) * p.fade));
        float frost = smooth((t - 0.05f) / 0.7f);
        float floor = frost * (1f - smooth((t - 1.72f) / 2.4f)) * p.fade;
        float floorRadius = 0.3f + 1.25f * frost;
        p.disc(originX, groundY + 0.04, originZ, floorRadius, Colors.scaleAlpha(primary, 0.32f * floor));
        p.ring(originX, groundY + 0.045, originZ, floorRadius, 0.12f, Colors.scaleAlpha(ice, 0.6f * floor));
        drawCracks(p, t, ice);
        p.glow(originX, originY + 1.05, originZ, 0.25f + 0.5f * smooth((t - 0.97f) / 0.35f),
                Colors.scaleAlpha(ice, 0.7f * window(t, 0.97f, 1.38f) * p.fade));

        float tau = t - BREAK;
        if (tau >= 0f) {
            p.glow(originX, originY + 1, originZ, 1f + 2.2f * tau, Colors.scaleAlpha(ice, window(tau, 0f, 0.5f) * p.fade));
            if (tau < 0.7f) {
                p.ring(originX, groundY + 0.06, originZ, 0.3f + 3.4f * (1f - cube(1f - tau / 0.7f)), 0.3f,
                        Colors.scaleAlpha(ice, (float) Math.pow(1f - tau / 0.7f, 1.4) * p.fade));
            }
            if (tau < 1.3f) {
                p.wall(originX, groundY, originZ, 0.3f + 2.6f * (1f - cube(1f - tau / 1.3f)), 0.5f,
                        Colors.scaleAlpha(primary, 0.35f * (1f - tau / 1.3f) * p.fade));
            }
            float spread = 1f - (float) Math.exp(-2.5f * tau);
            for (int i = 0; i < 40; i++) {
                double angle = TWO_PI * random(15000 + i);
                double r = (0.2 + 1.6 * random(15100 + i)) * spread;
                double h = 0.2 + 1.7 * random(15200 + i) + tau * (0.5 - 0.45 * tau) * (1 + random(15300 + i));
                float twinkle = 0.45f + 0.55f * (float) Math.pow(Math.max(0, Math.sin(6 * t + 1.9 * i)), 4);
                p.spark(originX + Math.cos(angle) * r, originY + h, originZ + Math.sin(angle) * r,
                        0.022f + 0.02f * random(15400 + i), 0f,
                        Colors.scaleAlpha(ice, window(tau, 0f, 2.3f) * p.fade * twinkle));
            }
        }
        drawShards(p, t, groundY);
    }

    private void drawBody(Paint p, float t) {
        float alpha = smooth((4.6f - t) / 0.75f);
        float bend = smooth(t / 0.16f);
        float shiver = 0.016f * (float) Math.sin(70f * t) * smooth((t - 0.95f) / 0.25f)
                * (1f - smooth((t - 1.25f) / 0.07f));
        for (BodyPart part : BodyPart.values()) {
            int i = part.ordinal();
            float arm = part == BodyPart.RIGHT_ARM ? -1f : part == BodyPart.LEFT_ARM ? 1f : 0f;
            float melt = smooth((t - 2.7f - 0.3f * random(i + 40)) / 1.2f);
            if (!pieces.released) {
                part(p, part, frozenX(i, t), frozenY(i, t), frozenZ(i, t), lean(t), shiver, 0.22f * arm * bend,
                        1f, alpha, melt);
                continue;
            }
            double x = pieces.x(i, p.partial);
            double y = pieces.y(i, p.partial);
            double z = pieces.z(i, p.partial);
            float spin = pieces.spin(i, p.partial);
            if (pieces.landed[i]) {
                part(p, part, x, y, z, HALF_PI, 0f, 0.45f * spin, 1f, alpha, melt);
            } else {
                part(p, part, x, y, z, 0.75f * spin + 0.12f, 0.45f * spin, spin + 0.22f * arm, 1f, alpha, melt);
            }
        }
    }

    /** Jagged lines that spread across the frozen body just before it breaks. */
    private void drawCracks(Paint p, float t, int ice) {
        float alpha = window(t, 0.95f, 1.37f) * p.fade;
        if (alpha <= 0f) {
            return;
        }
        float reveal = smooth((t - 0.95f) / 0.29f) * 5f;
        double leftX = Math.cos(yaw);
        double leftZ = Math.sin(yaw);
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        int color = Colors.scaleAlpha(ice, alpha);
        for (int c = 0; c < CRACKS.length; c++) {
            int i = CRACKS[c][0];
            float face = CRACKS[c][1];
            float halfWidth = BOX[i][0] / 32f * 0.9375f;
            float halfHeight = BOX[i][1] / 32f * 0.9375f;
            float out = (BOX[i][2] / 32f + 0.7f / 16f) * 0.9375f * face;
            double cx = frozenX(i, t) + forwardX * out;
            double cy = frozenY(i, t);
            double cz = frozenZ(i, t) + forwardZ * out;
            double lastX = 0;
            double lastY = 0;
            double lastZ = 0;
            for (int k = 0; k < 6 && k <= reveal + 1; k++) {
                float across = (random(16000 + c * 8L + k) - 0.5f) * 1.6f * halfWidth;
                float down = halfHeight - 2f * halfHeight * k / 5f;
                double x = cx + leftX * across;
                double y = cy + down;
                double z = cz + leftZ * across;
                if (k > 0) {
                    float grown = Math.min(1f, reveal - (k - 1));
                    p.rib(lastX, lastY, lastZ, lastX + (x - lastX) * grown, lastY + (y - lastY) * grown,
                            lastZ + (z - lastZ) * grown, 0.028f, 0.028f, color, color);
                }
                lastX = x;
                lastY = y;
                lastZ = z;
            }
        }
    }

    /**
     * Places every shard where it starts: frost on the faces of the frozen parts, spikes around the feet (raised
     * onto the ground at the break) and shards inside the body.
     */
    private void layoutShards() {
        double leftX = Math.cos(yaw);
        double leftZ = Math.sin(yaw);
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        for (int j = 0; j < SHARDS; j++) {
            Shard s = shards[j];
            long n = 17000 + j * 16L;
            double nx;
            double ny;
            double nz;
            if (j < FROST_SHARDS) {
                int i = frostPart(random(n));
                float halfWidth = BOX[i][0] / 32f * 0.9375f;
                float halfHeight = BOX[i][1] / 32f * 0.9375f;
                float halfDepth = BOX[i][2] / 32f * 0.9375f;
                float a = random(n + 1) * 2f - 1f;
                float b = random(n + 2) * 2f - 1f;
                int face = (int) (random(n + 3) * (i == 0 ? 5 : 4));
                double across;
                double up;
                double along;
                if (face == 4) {
                    across = a * halfWidth;
                    up = halfHeight;
                    along = b * halfDepth;
                    nx = 0;
                    ny = 1;
                    nz = 0;
                } else if (face < 2) {
                    float side = face == 0 ? 1f : -1f;
                    across = side * halfWidth;
                    up = a * halfHeight;
                    along = b * halfDepth;
                    nx = leftX * side;
                    ny = 0;
                    nz = leftZ * side;
                } else {
                    float side = face == 2 ? 1f : -1f;
                    across = a * halfWidth;
                    up = b * halfHeight;
                    along = side * halfDepth;
                    nx = forwardX * side;
                    ny = 0;
                    nz = forwardZ * side;
                }
                double push = 0.5 / 16;
                s.x = frozenX(i, BREAK) + leftX * across + forwardX * along + nx * push;
                s.y = frozenY(i, BREAK) + up + ny * push;
                s.z = frozenZ(i, BREAK) + leftZ * across + forwardZ * along + nz * push;
                s.size = 0.09f + 0.11f * random(n + 4);
                s.growStart = 0.06f + 0.7f * Math.min((float) (s.y - originY) / 1.9f, 1f) + 0.08f * random(n + 5);
                s.growTime = 0.28f;
            } else if (j < FROST_SHARDS + GROUND_SPIKES) {
                int k = j - FROST_SHARDS;
                double angle = (k + 0.5 * random(n)) * TWO_PI / GROUND_SPIKES;
                double distance = 0.45 + 0.6 * random(n + 1);
                s.x = originX + Math.cos(angle) * distance;
                s.y = originY + 0.02;
                s.z = originZ + Math.sin(angle) * distance;
                nx = 0.55 * Math.cos(angle);
                ny = 1;
                nz = 0.55 * Math.sin(angle);
                s.size = 0.12f + 0.18f * random(n + 2);
                s.growStart = 0.05f + 0.45f * (float) (distance / 1.05);
                s.growTime = 0.28f;
                s.spike = true;
            } else {
                double angle = TWO_PI * random(n);
                double r = 0.25 * Math.sqrt(random(n + 1));
                s.x = originX + Math.cos(angle) * r;
                s.y = originY + 0.1 + 1.7 * random(n + 2);
                s.z = originZ + Math.sin(angle) * r;
                nx = Math.cos(angle);
                ny = 0.6;
                nz = Math.sin(angle);
                s.size = 0.05f + 0.07f * random(n + 3);
                s.growStart = BREAK;
                s.growTime = 0.125f;
            }
            double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
            s.pitch = (float) Math.acos(ny / length) + (random(n + 6) - 0.5f) * 0.6f;
            s.yaw = (float) Math.atan2(nx, nz) + (random(n + 7) - 0.5f) * 0.7f;
            s.roll = (random(n + 8) - 0.5f) * 0.4f;
        }
    }

    private static int frostPart(float r) {
        float pick = r * 35f;
        for (int i = 0; i < FROST_WEIGHTS.length; i++) {
            pick -= FROST_WEIGHTS[i];
            if (pick < 0f) {
                return i;
            }
        }
        return 5;
    }

    /** Works out each shard's flight: outward and up, landing on the ground found under where it falls. */
    private void aim(Shard s, long n, float groundY) {
        double outX = s.x - originX;
        double outZ = s.z - originZ;
        double out = Math.hypot(outX, outZ);
        if (out < 1e-3) {
            double angle = TWO_PI * random(n + 9);
            outX = Math.cos(angle);
            outZ = Math.sin(angle);
        } else {
            outX /= out;
            outZ /= out;
        }
        float horizontal = (1.2f + 1.4f * random(n + 10)) * (s.spike ? 0.6f : 1f);
        float tangential = (random(n + 11) - 0.5f) * 1.2f * (s.spike ? 0.6f : 1f);
        s.vx = (float) (outX * horizontal - outZ * tangential);
        s.vz = (float) (outZ * horizontal + outX * tangential);
        s.vy = (1f + 2f * random(n + 12)) * (s.spike ? 0.55f : 1f);
        s.spinYaw = (random(n + 13) - 0.5f) * 9f;
        s.spinPitch = (random(n + 14) - 0.5f) * 11f;
        s.spinRoll = (random(n + 15) - 0.5f) * 7f;
        s.fadeAt = 3.45f + 0.45f * random(n + 16);
        float rest = 0.32f * s.size;
        float land = 0f;
        for (int iteration = 0; iteration < 2; iteration++) {
            float h = ground.at(s.x + s.vx * land, s.z + s.vz * land);
            double floor = (Float.isNaN(h) ? groundY - 4.5 : h) + rest;
            double drop = Math.max(0, s.y - floor);
            land = (float) ((s.vy + Math.sqrt(s.vy * s.vy + 2 * GRAVITY * drop)) / GRAVITY);
        }
        s.landTime = land;
        float impact = Math.abs(s.vy - GRAVITY * land);
        s.bounceSpeed = 0.28f * impact;
        s.bounceTime = 2f * s.bounceSpeed / GRAVITY;
    }

    private void drawShards(Paint p, float t, float groundY) {
        int body = Colors.lerp(primary, secondary, 0.45f);
        float alphaBase = 0.82f;
        for (int j = 0; j < SHARDS; j++) {
            Shard s = shards[j];
            if (!pieces.released) {
                drawGrowing(p, t, s, groundY, body);
                continue;
            }
            float tau = t - BREAK;
            float grow = smooth((t - s.growStart) / s.growTime);
            float alpha = 1f - smooth((t - s.fadeAt) / 0.6f);
            if (grow <= 0f || alpha <= 0f) {
                continue;
            }
            double x;
            double y;
            double z;
            float yawNow = s.yaw;
            float pitchNow = s.pitch;
            float rollNow = s.roll;
            boolean resting = false;
            if (tau <= s.landTime) {
                x = s.x + s.vx * tau;
                y = s.y + s.vy * tau - 0.5f * GRAVITY * tau * tau;
                z = s.z + s.vz * tau;
                yawNow += s.spinYaw * tau;
                pitchNow += s.spinPitch * tau;
                rollNow += s.spinRoll * tau;
            } else {
                float landedYaw = s.yaw + s.spinYaw * s.landTime;
                float landedPitch = s.pitch + s.spinPitch * s.landTime;
                float landedRoll = s.roll + s.spinRoll * s.landTime;
                float after = Math.min(tau - s.landTime, s.bounceTime);
                float settle = s.bounceTime > 0f ? smooth(after / s.bounceTime) : 1f;
                x = s.x + s.vx * s.landTime + 0.45f * s.vx * after;
                z = s.z + s.vz * s.landTime + 0.45f * s.vz * after;
                double landY = s.y + s.vy * s.landTime - 0.5f * GRAVITY * s.landTime * s.landTime;
                y = landY + s.bounceSpeed * after - 0.5f * GRAVITY * after * after;
                yawNow = landedYaw;
                pitchNow = landedPitch + (flatPitch(landedPitch) - landedPitch) * settle;
                rollNow = landedRoll + (flatRoll(landedRoll) - landedRoll) * settle;
                resting = tau - s.landTime >= s.bounceTime;
            }
            shard(p.mesh, x, y, z, s.size * grow, yawNow, pitchNow, rollNow, Colors.scaleAlpha(body, alphaBase * alpha));
            if (resting && j % 3 == 0 && tau > 0.3f) {
                float glint = (float) Math.pow(Math.max(0, Math.sin(4.5 * t + 1.7 * j)), 12) * alpha * p.fade;
                if (glint > 0.02f) {
                    p.spark(x, y + 0.04, z, 0.07f, t, Colors.scaleAlpha(Colors.WHITE, glint));
                }
            }
        }
    }

    /** Before the break, frost grows on the frozen body and spikes push up from the ground. */
    private void drawGrowing(Paint p, float t, Shard s, float groundY, int body) {
        float grow = smooth((t - s.growStart) / s.growTime);
        if (grow > 0f) {
            shard(p.mesh, s.x, s.spike ? groundY + 0.02 : s.y, s.z, s.size * grow, s.yaw, s.pitch, s.roll,
                    Colors.scaleAlpha(body, 0.82f));
        }
    }

    private static float flatPitch(float pitch) {
        return HALF_PI + (float) Math.PI * Math.round((pitch - HALF_PI) / Math.PI);
    }

    private static float flatRoll(float roll) {
        return (float) Math.PI * Math.round(roll / Math.PI);
    }

    /** Draws one shard: roll, then pitch, then yaw, each face shaded by a fixed light. */
    private void shard(Mesh mesh, double x, double y, double z, float size, float yaw, float pitch, float roll, int argb) {
        float cy = (float) Math.cos(yaw);
        float sy = (float) Math.sin(yaw);
        float cp = (float) Math.cos(pitch);
        float sp = (float) Math.sin(pitch);
        float cr = (float) Math.cos(roll);
        float sr = (float) Math.sin(roll);
        for (int v = 0; v < 6; v++) {
            float lx = CORNERS[v * 3] * size;
            float ly = CORNERS[v * 3 + 1] * size;
            float lz = CORNERS[v * 3 + 2] * size;
            float rx = lx * cr - ly * sr;
            float ry = lx * sr + ly * cr;
            float py = ry * cp - lz * sp;
            float pz = ry * sp + lz * cp;
            corner[v * 3] = rx * cy + pz * sy;
            corner[v * 3 + 1] = py;
            corner[v * 3 + 2] = -rx * sy + pz * cy;
        }
        for (int f = 0; f < FACES.length; f += 3) {
            int a = FACES[f] * 3;
            int b = FACES[f + 1] * 3;
            int c = FACES[f + 2] * 3;
            float ux = corner[b] - corner[a];
            float uy = corner[b + 1] - corner[a + 1];
            float uz = corner[b + 2] - corner[a + 2];
            float vx = corner[c] - corner[a];
            float vy = corner[c + 1] - corner[a + 1];
            float vz = corner[c + 2] - corner[a + 2];
            float nx = uy * vz - uz * vy;
            float ny = uz * vx - ux * vz;
            float nz = ux * vy - uy * vx;
            float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            float light = length > 0f ? Math.max(0f, (0.3f * nx + 0.8f * ny + 0.52f * nz) / length) : 0f;
            float shade = 0.68f + 0.32f * light;
            int color = (argb & 0xFF000000)
                    | (int) ((argb >> 16 & 0xFF) * shade) << 16
                    | (int) ((argb >> 8 & 0xFF) * shade) << 8
                    | (int) ((argb & 0xFF) * shade);
            mesh.triangle(Mesh.Layer.ALPHA, x + corner[a], y + corner[a + 1], z + corner[a + 2],
                    x + corner[b], y + corner[b + 1], z + corner[b + 2],
                    x + corner[c], y + corner[c + 1], z + corner[c + 2], color);
        }
    }

    private static float cube(float x) {
        return x * x * x;
    }

    /** One ice shard: where it starts at the break, how it grows, flies, lands and fades. */
    private static final class Shard {
        double x, y, z;
        float vx, vy, vz;
        float yaw, pitch, roll;
        float spinYaw, spinPitch, spinRoll;
        float size;
        float growStart;
        float growTime;
        float landTime;
        float bounceSpeed;
        float bounceTime;
        float fadeAt;
        boolean spike;
    }
}
