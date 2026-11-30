package cc.recte.module.impl.effect.finisher;

import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.Colors;
import cc.recte.module.impl.effect.EffectSound;
import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.Sprite;

/**
 * The victim falls on their face; behind them Tung Tung Tung Sahur crouches, leaps onto their back and dances the
 * Floss there, arms swinging from side to side while his hips sway the other way, until both fade.
 */
public final class TungTungFloss extends Finisher {
    public static final int PRIMARY = TungTung.PRIMARY;
    public static final int SECONDARY = TungTung.SECONDARY;
    static final float LAND = 1.62f;
    private static final float CROUCH_END = 0.78f;
    private static final float DANCE_START = 2.16f;
    /** One Floss cycle, out to one side and back from the other. */
    private static final float CYCLE = 1.12f;
    private static final float DANCE_END = 6.64f;
    private static final float DURATION = 7.5f;
    /** Where he lands, ahead of the victim's feet along their facing, and how high: on their back. */
    private static final float LANDING_AHEAD = 0.84f;
    private static final float LANDING_HEIGHT = 0.42f;
    private static final float START_BEHIND = 1.48f;
    /** In model space: the point his body sways and leans about, and his chest, which his upper body turns about. */
    private static final double[] PIVOT = {0.028, -0.105, -0.062};
    private static final double[] CHEST = {0.028, 0.135, -0.062};
    /** Shoulder, elbow and hand, then hip, knee and foot, for his right side and then his left. */
    private static final double[][] SHOULDER = {{-0.031, 0.08, -0.067}, {0.088, 0.08, -0.067}};
    private static final double[][] ELBOW = {{-0.038, 0.002, -0.068}, {0.096, 0.002, -0.068}};
    private static final double[][] HAND = {{-0.027, -0.077, -0.05}, {0.077, -0.077, -0.05}};
    private static final double[][] HIP = {{0.001, -0.105, -0.062}, {0.055, -0.105, -0.062}};
    private static final double[][] KNEE = {{-0.001, -0.194, -0.067}, {0.057, -0.194, -0.067}};
    private static final double[][] FOOT = {{-0.003, -0.28, -0.068}, {0.057, -0.28, -0.068}};
    /** Elbows bend backward, knees forward. */
    private static final double[] ELBOW_BEND = {0, 0, -1};
    private static final double[] KNEE_BEND = {0, 0, 1};
    /** Across one cycle, in six steps: which side the arms swing to, and when the front hand lifts back. */
    private static final float[] STEP_SIDE = {1, 1, 1, -1, -1, -1, 1};
    private static final float[] STEP_LIFT = {0, 1, 0, 0, 1, 0, 0};

    /** The model in five parts: body, right and left arm, right and left leg; null when it did not load. */
    private final SahurModel.Split model;
    private final float minY;
    private final float scale;
    private final float[] posed;
    private final Affine body = new Affine();
    private final Affine upper = new Affine();
    private final Limb[] arms = {new Limb(), new Limb()};
    private final Limb[] legs = {new Limb(), new Limb()};
    private final float[] point = new float[3];
    private final float[] other = new float[3];
    private final double[] target = new double[3];
    private final double[] joint = new double[3];
    /** This frame's pose: where his feet are in the world, and the parts of his dance. */
    private double rootX, rootY, rootZ;
    private float compression, hipShift, lean, roll, tuck;
    private final double[][] hands = new double[2][3];

    public TungTungFloss(int victimId, Avatar avatar, long seed, int primary, int secondary) {
        super(victimId, avatar, seed, primary, secondary);
        cue(LAND, EffectSound.BIG_FALL, 1.25f);
        model = SahurModel.limbs();
        if (model == null) {
            minY = 0f;
            scale = 0f;
            posed = null;
            return;
        }
        SahurModel source = SahurModel.get();
        minY = source.minY;
        scale = TungTung.HEIGHT / source.height;
        posed = new float[model.colors.length * 5];
        for (int v = 0; v < model.colors.length; v++) {
            posed[v * 5 + 3] = model.vertices[v * 5 + 3];
            posed[v * 5 + 4] = model.vertices[v * 5 + 4];
        }
    }

    @Override
    public float duration() {
        return DURATION;
    }

    @Override
    public EffectSound openingSound() {
        return EffectSound.ATTACK_SWEEP;
    }

    @Override
    void paint(Paint p, float t) {
        fallForward(p, smooth((t - 0.22f) / 0.48f), smooth((DURATION - t) / 0.65f), smooth((t - 6.79f) / 0.65f));
        pose(t);
        if (model != null) {
            drawSahur(p, t);
        }

        double landX = originX - Math.sin(yaw) * LANDING_AHEAD;
        double landY = originY + LANDING_HEIGHT;
        double landZ = originZ + Math.cos(yaw) * LANDING_AHEAD;
        float crouching = window(t, 0f, CROUCH_END) * p.fade;
        p.ring(rootX, rootY + 0.025, rootZ, 0.52f, 0.025f, Colors.scaleAlpha(primary, 0.7f * crouching));
        float sinceLanding = t - LAND;
        float landing = window(sinceLanding, 0f, 0.55f) * p.fade;
        float spread = Math.max(0f, sinceLanding);
        p.ring(landX, landY, landZ, 0.18f + 2.4f * spread, 0.04f, Colors.scaleAlpha(primary, landing));
        p.ring(landX, landY + 0.015, landZ, 0.15f + 1.8f * spread, 0.016f,
                Colors.scaleAlpha(secondary, 0.7f * landing));
        burst(p, sinceLanding, landX, landY, landZ, 28, 1.1f, 0.7f);
        float dancing = window(t, DANCE_START, 6.94f) * p.fade;
        if (dancing > 0f) {
            float beat = 0.5f + 0.5f * (float) Math.cos((t - DANCE_START) * 4 * Math.PI / CYCLE);
            p.ring(landX, landY + 0.025, landZ, 0.38f + 0.06f * beat, 0.012f,
                    Colors.scaleAlpha(primary, 0.22f * dancing));
            if (model != null) {
                for (Limb arm : arms) {
                    double[] hand = world(arm.tip);
                    p.spark(hand[0], hand[1], hand[2], 0.035f, 0f, Colors.scaleAlpha(secondary, 0.65f * dancing));
                }
            }
        }
        float leaving = window(t, DANCE_END, DURATION) * p.fade;
        for (int k = 0; leaving > 0f && k < 12; k++) {
            float angle = TWO_PI * random(970 + k);
            p.spark(rootX + Math.cos(angle) * 0.45, rootY + TungTung.HEIGHT * random(990 + k) + 0.3 * (t - DANCE_END),
                    rootZ + Math.sin(angle) * 0.45, 0.022f, angle, Colors.scaleAlpha(primary, 0.5f * leaving));
        }
    }

    /**
     * Sets his pose at age {@code t}: a crouch behind the victim, a leap onto their back that lands at
     * {@link #LAND} with a squat, then the Floss: the arms swing together to one side, the front hand flicking
     * back behind the hips, while the hips and upper body sway the other way.
     */
    private void pose(float t) {
        float s = Math.max(0f, t);
        float jump = Math.max(0f, Math.min(1f, (s - CROUCH_END) / (LAND - CROUCH_END)));
        float leap = smooth(jump);
        float arc = 4f * jump * (1f - jump);
        boolean flying = s >= CROUCH_END && s < LAND;
        float crouch = s < CROUCH_END ? smooth((s - 0.32f) / 0.34f) : 0f;
        float spring = 1f - smooth((s - CROUCH_END) / 0.14f);
        float squat = smooth((s - LAND) / 0.085f) * (1f - smooth((s - LAND - 0.085f) / 0.31f));
        float dance = smooth((s - DANCE_START) / 0.22f) * (1f - smooth((s - DANCE_END) / 0.3f));
        float beats = Math.max(0f, s - DANCE_START) / CYCLE;
        float phase = (beats - (float) Math.floor(beats)) * 6f;
        int step = (int) phase;
        float blend = smooth(phase - step);
        float side = STEP_SIDE[step] + (STEP_SIDE[step + 1] - STEP_SIDE[step]) * blend;
        float lift = STEP_LIFT[step] + (STEP_LIFT[step + 1] - STEP_LIFT[step]) * blend;

        hipShift = -side * 0.018f * dance;
        compression = 0.008f + 0.043f * crouch + (flying ? 0.043f * spring : 0f) + 0.05f * squat
                + 0.007f * dance * (0.5f + 0.5f * (float) Math.cos(beats * 4 * Math.PI));
        lean = 0.18f * crouch + (flying ? 0.18f * spring - 0.09f * arc : 0f) + 0.15f * squat;
        tuck = flying ? 0.05f * arc : 0f;
        roll = -side * 0.045f * dance;
        for (int i = 0; i < 2; i++) {
            float sign = i == 0 ? -1f : 1f;
            float swing = (1f + sign * side) * 0.5f;
            float jumpArc = flying ? arc : 0f;
            float held = s < CROUCH_END ? crouch : flying ? spring : 0f;
            double restX = HAND[i][0] + sign * 0.028 * jumpArc;
            double restY = HAND[i][1] + 0.105 * jumpArc;
            double restZ = HAND[i][2] - 0.055 * held + 0.095 * jumpArc;
            double flossX = 0.028 + side * 0.102 + sign * 0.017;
            double flossZ = 0.025 + (-0.173 - 0.025) * lift * swing;
            hands[i][0] = restX + (flossX - restX) * dance;
            hands[i][1] = restY + (-0.02 - restY) * dance;
            hands[i][2] = restZ + (flossZ - restZ) * dance;
        }
        double ahead = -START_BEHIND + (LANDING_AHEAD + START_BEHIND) * leap;
        rootX = originX - Math.sin(yaw) * ahead;
        rootY = originY + LANDING_HEIGHT * leap + 1.75 * arc;
        rootZ = originZ + Math.cos(yaw) * ahead;
    }

    private void drawSahur(Paint p, float t) {
        float opacity = smooth(t / 0.3f) * smooth((DURATION - t) / 0.65f) * p.fade;
        body.identity().translate(PIVOT[0] + hipShift, PIVOT[1] - compression, PIVOT[2]).rotateY(roll * 2.2f)
                .rotateX(lean).rotateZ(roll).translate(-PIVOT[0], -PIVOT[1], -PIVOT[2]);
        upper.set(body).translate(CHEST[0], CHEST[1], CHEST[2]).rotateY(-roll * 1.5f).rotateZ(-roll * 0.7f)
                .rotateX(-lean * 0.55f).translate(-CHEST[0], -CHEST[1], -CHEST[2]);
        for (int i = 0; i < 2; i++) {
            transform(body, SHOULDER[i], joint);
            arms[i].solve(SHOULDER[i], ELBOW[i], HAND[i], joint, hands[i], ELBOW_BEND);
            target[0] = FOOT[i][0] + (i == 0 ? 0.011 : -0.011);
            target[1] = FOOT[i][1] + tuck;
            target[2] = FOOT[i][2] - 0.007 + tuck * 0.42;
            transform(body, HIP[i], joint);
            legs[i].solve(HIP[i], KNEE[i], FOOT[i], joint, target, KNEE_BEND);
        }
        if (opacity <= 0f) {
            return;
        }
        float cos = (float) Math.cos(yaw);
        float sin = (float) Math.sin(yaw);
        float[] rest = model.vertices;
        for (int v = 0; v < model.colors.length; v++) {
            float x = rest[v * 5];
            float y = rest[v * 5 + 1];
            float z = rest[v * 5 + 2];
            int part = model.parts[v];
            if (part == 0) {
                body.transform(x, y, z, point, 0);
                upper.transform(x, y, z, other, 0);
                mix(point, other, smooth((y - 0.105f) / 0.07f));
            } else {
                boolean leg = part >= 3;
                Limb limb = (leg ? legs : arms)[(part - 1) % 2];
                limb.root.transform(x, y, z, point, 0);
                limb.lower.transform(x, y, z, other, 0);
                mix(point, other, smooth(((leg ? -0.194f : 0.002f) + 0.013f - y) / 0.026f));
                if (leg) {
                    limb.end.transform(x, y, z, other, 0);
                    mix(point, other, smooth((-0.257f - y) / 0.018f));
                }
            }
            float px = (point[0] - (float) PIVOT[0]) * scale;
            float py = (point[1] - minY) * scale;
            float pz = (point[2] - (float) PIVOT[2]) * scale;
            posed[v * 5] = px * cos - pz * sin;
            posed[v * 5 + 1] = py;
            posed[v * 5 + 2] = px * sin + pz * cos;
        }
        p.mesh.triangles(Mesh.Layer.MODEL, Sprite.SAHUR, rootX, rootY, rootZ, posed, model.colors, opacity);
    }

    /** A point in model space as the world sees it, his pivot standing on the root. */
    private double[] world(double[] modelPoint) {
        double x = (modelPoint[0] - PIVOT[0]) * scale;
        double y = (modelPoint[1] - minY) * scale;
        double z = (modelPoint[2] - PIVOT[2]) * scale;
        return new double[] {rootX + x * Math.cos(yaw) - z * Math.sin(yaw), rootY + y,
                rootZ + x * Math.sin(yaw) + z * Math.cos(yaw)};
    }

    private void transform(Affine affine, double[] in, double[] out) {
        affine.transform(in[0], in[1], in[2], point, 0);
        out[0] = point[0];
        out[1] = point[1];
        out[2] = point[2];
    }

    private static void mix(float[] into, float[] toward, float amount) {
        into[0] += (toward[0] - into[0]) * amount;
        into[1] += (toward[1] - into[1]) * amount;
        into[2] += (toward[2] - into[2]) * amount;
    }

    /**
     * Two bones reaching for a target, as an arm or a leg: the upper bone turns about its root, the lower one about
     * the joint between them, which bends toward a hint direction. The end follows the reached tip.
     */
    private static final class Limb {
        final Affine root = new Affine();
        final Affine lower = new Affine();
        final Affine end = new Affine();
        final double[] tip = new double[3];
        private final double[] middle = new double[3];

        /**
         * Rest positions of the root, joint and end, where the root now is, the target to reach and the bend hint,
         * all in model space.
         */
        void solve(double[] restRoot, double[] restJoint, double[] restEnd, double[] newRoot, double[] target,
                   double[] bend) {
            double upperLength = distance(restRoot, restJoint);
            double lowerLength = distance(restJoint, restEnd);
            double dx = target[0] - newRoot[0];
            double dy = target[1] - newRoot[1];
            double dz = target[2] - newRoot[2];
            double toTarget = Math.sqrt(dx * dx + dy * dy + dz * dz);
            double reach = Math.max(0.001, Math.min(toTarget, upperLength + lowerLength - 1e-5));
            if (toTarget < 1e-6) {
                dx = 0;
                dy = -1;
                dz = 0;
            } else {
                dx /= toTarget;
                dy /= toTarget;
                dz /= toTarget;
            }
            for (int axis = 0; axis < 3; axis++) {
                tip[axis] = newRoot[axis] + (axis == 0 ? dx : axis == 1 ? dy : dz) * reach;
            }
            double along = bend[0] * dx + bend[1] * dy + bend[2] * dz;
            double bx = bend[0] - dx * along;
            double by = bend[1] - dy * along;
            double bz = bend[2] - dz * along;
            double bendLength = Math.sqrt(bx * bx + by * by + bz * bz);
            if (bendLength < 1e-5) {
                // The hint lies along the reach: bend across both the reach and X instead.
                bx = 0;
                by = -dz;
                bz = dy;
                bendLength = Math.max(1e-9, Math.sqrt(by * by + bz * bz));
            }
            double toJoint = (upperLength * upperLength - lowerLength * lowerLength + reach * reach) / (2 * reach);
            double out = Math.sqrt(Math.max(0, upperLength * upperLength - toJoint * toJoint)) / bendLength;
            middle[0] = newRoot[0] + dx * toJoint + bx * out;
            middle[1] = newRoot[1] + dy * toJoint + by * out;
            middle[2] = newRoot[2] + dz * toJoint + bz * out;
            bone(root, restRoot, restJoint, newRoot, middle);
            bone(lower, restJoint, restEnd, middle, tip);
            end.identity().translate(tip[0] - restEnd[0], tip[1] - restEnd[1], tip[2] - restEnd[2]);
        }

        /** Moves the bone from its rest start to its new start and turns it from its rest direction to its new one. */
        private static void bone(Affine affine, double[] from, double[] to, double[] newFrom, double[] newTo) {
            double restLength = distance(from, to);
            double newLength = distance(newFrom, newTo);
            affine.identity().translate(newFrom[0], newFrom[1], newFrom[2])
                    .rotateTo((to[0] - from[0]) / restLength, (to[1] - from[1]) / restLength,
                            (to[2] - from[2]) / restLength, (newTo[0] - newFrom[0]) / newLength,
                            (newTo[1] - newFrom[1]) / newLength, (newTo[2] - newFrom[2]) / newLength)
                    .translate(-from[0], -from[1], -from[2]);
        }

        private static double distance(double[] a, double[] b) {
            double dx = a[0] - b[0];
            double dy = a[1] - b[1];
            double dz = a[2] - b[2];
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
    }
}
