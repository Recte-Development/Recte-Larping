package cc.recte.module.impl.effect.finisher;

import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.BodyPart;
import cc.recte.module.impl.effect.Colors;
import cc.recte.module.impl.effect.EffectSound;
import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.Sprite;

/**
 * A towering Tung Tung Tung Sahur appears behind the victim, swings his wooden bat up over his head and slams it
 * down on theirs; the victim falls flat and burns away while he straightens up and fades.
 */
public final class TungTung extends Finisher {
    public static final int PRIMARY = 0xFFFFB75E;
    public static final int SECONDARY = 0xFFFFEBBC;
    /** His height in blocks. */
    static final float HEIGHT = 3.6f;
    static final float STRIKE = 1.56f;
    private static final float WINDUP_END = 1.28f;
    /** How high above the victim's feet the bat lands: on their head. */
    private static final float IMPACT_HEIGHT = 1.65f;
    /** In model space: the shoulder the bat arm turns about, and the head of the bat. */
    private static final float[] SHOULDER = {-0.031f, 0.08f, -0.067f};
    private static final float[] BAT_HEAD = {-0.088521f, -0.283297f, 0.098837f};
    /** The model's waist height, which his upper body leans about. */
    private static final float WAIST_Y = -0.105f;
    private static final int TRAIL_POINTS = 14;

    /** The model in two parts, his bat arm and the rest; null when it did not load. */
    private final SahurModel.Split model;
    private final float minY;
    private final float scale;
    /** How much of the arm swing and of the body lean each vertex takes. */
    private final float[] armWeight;
    private final float[] bodyWeight;
    /** The posed model as offsets from his feet, with texture coordinates. */
    private final float[] posed;
    private final Affine arm = new Affine();
    private final Affine body = new Affine();
    private final float[] point = new float[3];
    private final double[] trail = new double[TRAIL_POINTS * 3];
    private final float strikePitch;
    /** Where he stands: behind the victim, so that the bat lands on their head. */
    private final double feetX, feetZ;

    public TungTung(int victimId, Avatar avatar, long seed, int primary, int secondary) {
        super(victimId, avatar, seed, primary, secondary);
        cue(STRIKE, EffectSound.ANVIL_LAND, 1.25f);
        model = SahurModel.batArm();
        if (model == null) {
            minY = 0f;
            scale = 0f;
            armWeight = bodyWeight = posed = null;
            strikePitch = 0f;
            feetX = originX;
            feetZ = originZ;
            return;
        }
        SahurModel source = SahurModel.get();
        minY = source.minY;
        scale = HEIGHT / source.height;
        int count = model.colors.length;
        armWeight = new float[count];
        bodyWeight = new float[count];
        posed = new float[count * 5];
        for (int v = 0; v < count; v++) {
            armWeight[v] = model.parts[v] == 1 ? 1f : 0f;
            bodyWeight[v] = Math.max(armWeight[v], smooth((model.vertices[v * 5 + 1] + 0.17f) / 0.1f));
            posed[v * 5 + 3] = model.vertices[v * 5 + 3];
            posed[v * 5 + 4] = model.vertices[v * 5 + 4];
        }
        // The arm pitch at the strike that brings the bat head down to the victim's head.
        float low = -1.5f;
        float high = 0f;
        for (int i = 0; i < 40; i++) {
            float mid = (low + high) * 0.5f;
            pose(mid, bodyTilt(STRIKE), 0f);
            batHead();
            if ((point[1] - minY) * scale > IMPACT_HEIGHT) {
                low = mid;
            } else {
                high = mid;
            }
        }
        strikePitch = (low + high) * 0.5f;
        pose(armPitch(STRIKE), bodyTilt(STRIKE), armYaw(STRIKE));
        batHead();
        double backX = -point[0] * scale;
        double backZ = -point[2] * scale;
        feetX = originX + backX * Math.cos(yaw) - backZ * Math.sin(yaw);
        feetZ = originZ + backX * Math.sin(yaw) + backZ * Math.cos(yaw);
    }

    @Override
    public float duration() {
        return 4.6f;
    }

    @Override
    public EffectSound openingSound() {
        return EffectSound.IRON_GOLEM_ATTACK;
    }

    @Override
    void paint(Paint p, float t) {
        drawVictim(p, t);
        if (model != null) {
            drawSahur(p, t);
            drawSwing(p, t);
        }
        float tau = t - STRIKE;
        float impact = window(tau, 0f, 0.65f) * p.fade;
        double headY = originY + IMPACT_HEIGHT;
        p.spark(originX, headY, originZ, 0.18f + 0.22f * impact, t, Colors.scaleAlpha(secondary, impact));
        p.ring(originX, originY + 0.04, originZ, 0.15f + 3.1f * Math.max(0f, tau), 0.06f,
                Colors.scaleAlpha(primary, impact));
        p.ring(originX, originY + 0.045, originZ, 0.12f + 2.35f * Math.max(0f, tau), 0.018f,
                Colors.scaleAlpha(secondary, 0.7f * impact));
        burst(p, tau, originX, headY, originZ, 40, 1.7f);
    }

    /** The victim stands until the bat lands, then falls flat on their face and burns away. */
    private void drawVictim(Paint p, float t) {
        float fall = smooth((t - STRIKE) / 0.28f);
        float angle = fall * HALF_PI;
        float alpha = smooth((3.65f - t) / 0.9f);
        float dissolve = smooth((t - 2.6f) / 1.05f);
        for (BodyPart part : BodyPart.values()) {
            int i = part.ordinal();
            double ahead = restY[i] * Math.sin(angle);
            part(p, part, originX + restX[i] - ahead * Math.sin(yaw),
                    originY + restY[i] * Math.cos(angle) + 0.27 * fall, originZ + restZ[i] + ahead * Math.cos(yaw),
                    -angle, 0f, 0f, 1f, alpha, dissolve);
        }
    }

    private void drawSahur(Paint p, float t) {
        float opacity = smooth(t / 0.42f) * smooth((4.6f - t) / 1.15f) * p.fade;
        if (opacity <= 0f) {
            return;
        }
        pose(armPitch(t), bodyTilt(t), armYaw(t));
        float cos = (float) Math.cos(yaw);
        float sin = (float) Math.sin(yaw);
        float[] rest = model.vertices;
        for (int v = 0; v < armWeight.length; v++) {
            float x = rest[v * 5];
            float y = rest[v * 5 + 1];
            float z = rest[v * 5 + 2];
            arm.transform(x, y, z, point, 0);
            x += (point[0] - x) * armWeight[v];
            y += (point[1] - y) * armWeight[v];
            z += (point[2] - z) * armWeight[v];
            body.transform(x, y, z, point, 0);
            x = (x + (point[0] - x) * bodyWeight[v]) * scale;
            y = (y + (point[1] - y) * bodyWeight[v] - minY) * scale;
            z = (z + (point[2] - z) * bodyWeight[v]) * scale;
            posed[v * 5] = x * cos - z * sin;
            posed[v * 5 + 1] = y;
            posed[v * 5 + 2] = x * sin + z * cos;
        }
        p.mesh.triangles(Mesh.Layer.MODEL, Sprite.SAHUR, feetX, originY, feetZ, posed, model.colors, opacity);
    }

    /**
     * Rings at his feet, sparks spiralling up his height, the bat's streak as it comes down, and motes rising
     * around him as he fades.
     */
    private void drawSwing(Paint p, float t) {
        float opening = window(t, 0f, 1.8f) * p.fade;
        p.ring(feetX, originY + 0.035, feetZ, 0.72f, 0.024f, Colors.scaleAlpha(primary, 0.65f * opening));
        p.ring(feetX, originY + 0.04, feetZ, 0.92f, 0.01f, Colors.scaleAlpha(secondary, 0.35f * opening));
        float rise = window(t, 0f, 0.85f) * p.fade;
        for (int k = 0; rise > 0f && k < 24; k++) {
            float f = k / 24f;
            float angle = 5f * (float) Math.PI * f + 5f * t;
            p.spark(feetX + 0.52 * Math.cos(angle), originY + HEIGHT * f, feetZ + 0.52 * Math.sin(angle), 0.025f,
                    angle, Colors.scaleAlpha(secondary, rise * (float) Math.sin(Math.PI * f)));
        }
        float swing = window(t, WINDUP_END, 1.86f) * p.fade;
        if (swing > 0f) {
            for (int k = 0; k < TRAIL_POINTS; k++) {
                batHeadAt(Math.max(WINDUP_END, t - 0.13f + k * 0.13f / (TRAIL_POINTS - 1)), trail, k * 3);
            }
            for (int k = 1; k < TRAIL_POINTS; k++) {
                float f = (float) k / TRAIL_POINTS;
                int a = (k - 1) * 3;
                int b = k * 3;
                p.beam(trail[a], trail[a + 1], trail[a + 2], trail[b], trail[b + 1], trail[b + 2],
                        0.085f * f, 0.085f * f, swing * f, swing * f);
            }
            // The streak ends at the bat head as it is now.
            int head = (TRAIL_POINTS - 1) * 3;
            p.spark(trail[head], trail[head + 1], trail[head + 2], 0.09f, 0f,
                    Colors.scaleAlpha(secondary, 0.8f * swing));
        }
        float fading = window(t, 3.25f, 4.6f) * p.fade;
        for (int k = 0; fading > 0f && k < 16; k++) {
            float r = random(930 + k);
            float angle = TWO_PI * random(950 + k);
            double reach = 0.35 + 0.4 * r;
            p.spark(feetX + Math.cos(angle) * reach, originY + HEIGHT * r + 0.45 * Math.max(0f, t - 3.25f),
                    feetZ + Math.sin(angle) * reach, 0.025f, angle, Colors.scaleAlpha(primary, 0.65f * fading));
        }
    }

    /** Sets the arm swing about the shoulder and the upper body's lean about the waist. */
    private void pose(float pitch, float tilt, float turn) {
        arm.identity().translate(SHOULDER[0], SHOULDER[1], SHOULDER[2]).rotateY(turn).rotateX(pitch)
                .translate(-SHOULDER[0], -SHOULDER[1], -SHOULDER[2]);
        body.identity().translate(0, WAIST_Y, 0).rotateX(tilt).translate(0, -WAIST_Y, 0);
    }

    /** The bat head in model space under the current pose, into {@link #point}. */
    private void batHead() {
        arm.transform(BAT_HEAD[0], BAT_HEAD[1], BAT_HEAD[2], point, 0);
        body.transform(point[0], point[1], point[2], point, 0);
    }

    /** The bat head in the world at age {@code t}, into {@code out} at {@code offset}. */
    private void batHeadAt(float t, double[] out, int offset) {
        pose(armPitch(t), bodyTilt(t), armYaw(t));
        batHead();
        double x = point[0] * scale;
        double z = point[2] * scale;
        out[offset] = feetX + x * Math.cos(yaw) - z * Math.sin(yaw);
        out[offset + 1] = originY + (point[1] - minY) * scale;
        out[offset + 2] = feetZ + x * Math.sin(yaw) + z * Math.cos(yaw);
    }

    /** Raised over his head by the end of the wind-up, down on the victim at the strike, then back to rest. */
    private float armPitch(float t) {
        if (t < WINDUP_END) {
            return -2.65f * smooth((t - 0.36f) / 0.76f);
        }
        if (t < STRIKE) {
            float f = Math.min(1f, (t - WINDUP_END) / (STRIKE - WINDUP_END));
            return -2.65f + (strikePitch + 2.65f) * f * f;
        }
        if (t < STRIKE + 0.12f) {
            return strikePitch + 0.13f * smooth((t - STRIKE) / 0.12f);
        }
        if (t < 2.12f) {
            return strikePitch + 0.13f - 0.27f * smooth((t - STRIKE - 0.12f) / 0.44f);
        }
        return (strikePitch - 0.14f) * (1f - smooth((t - 2.35f) / 0.8f));
    }

    /** The arm swings out to the side and back in as it rises. */
    private static float armYaw(float t) {
        return 0.7f * (float) Math.sin(Math.PI * smooth((t - 0.36f) / 0.76f));
    }

    /** He leans back a little while winding up, into the strike, then straightens. */
    private static float bodyTilt(float t) {
        if (t < WINDUP_END) {
            return -0.055f * smooth((t - 0.36f) / 0.76f);
        }
        if (t < STRIKE) {
            return -0.055f + 0.235f * smooth((t - WINDUP_END) / (STRIKE - WINDUP_END));
        }
        if (t < 2.12f) {
            return 0.18f - 0.12f * smooth((t - STRIKE) / 0.56f);
        }
        return 0.06f * (1f - smooth((t - 2.35f) / 0.8f));
    }
}
