package cc.recte.module.impl.cosmetic;

/**
 * Where the watch, the Ledger and the silicone case are held, built from vanilla's first-person arm placement. The
 * weapon transform places the model; the arm transform places the arm model, before its 0.72 scale.
 */
final class NoveltyPose {
    private static final float DEGREES = (float) (Math.PI / 180);
    /** The point of the watch the inspect pose turns about, and the case's center, in the watch's frame. */
    private static final float PIVOT_Y = -0.375f;
    private static final float PIVOT_Z = 0.21f;
    private static final float CASE_Z = 0.165f;

    final Affine weapon = new Affine();
    final Affine arm = new Affine();

    /** Vanilla's arm placement with its swing and equip lowering: applyItemArmTransform then swingArm. */
    private static Affine armTransform(Affine out, int side, float swing, float equip) {
        float s = clamp01(swing);
        float e = clamp01(equip);
        float root = (float) Math.sqrt(s);
        float sinRoot = (float) Math.sin(root * Math.PI);
        out.translate(side * 0.56f, -0.52f - 0.6f * e, -0.72f);
        out.translate(side * -0.4f * sinRoot, 0.2f * (float) Math.sin(root * 2 * Math.PI),
                -0.2f * (float) Math.sin(s * Math.PI));
        return out.rotateY(side * (45 - 20 * (float) Math.sin(s * s * Math.PI)) * DEGREES)
                .rotateZ(side * -20 * sinRoot * DEGREES)
                .rotateX(-80 * sinRoot * DEGREES)
                .rotateY(side * -45 * DEGREES);
    }

    /** The watch: worn on the wrist of an arm that swings with vanilla's attack. */
    NoveltyPose block(int side, float swing, float equip) {
        armTransform(arm.identity(), side, swing, equip).translate(side * -0.25f, 0.35f, -0.18f)
                .rotate(new Quaternion().rotationXYZ(-50 * DEGREES, 0, 25 * DEGREES).mirror(side));
        weapon.set(arm).scale(0.72f).rotateZ(side * 0.1f);
        return this;
    }

    /** The Ledger and the silicone case: held upright in the palm, Model Scale sizing all of it. */
    NoveltyPose item(int side, float equip, float modelScale) {
        block(side, 0, equip);
        armTransform(weapon.identity(), side, 0, equip).translate(side * -0.25f, 0.35f, -0.18f)
                .rotate(new Quaternion().rotationXYZ(15 * DEGREES, -20 * DEGREES, 15 * DEGREES).mirror(side))
                .scale(0.72f * modelScale);
        return this;
    }

    /**
     * Raises the wrist to look at the watch by weight 0..1, turning the dial toward the eye with a small wobble over
     * the inspect's phase 0..1.
     */
    NoveltyPose guard(int side, float phase, float weight) {
        float w = clamp01(weight);
        if (w <= 0) {
            return this;
        }
        float p = clamp01(phase);
        float[] pivot = new float[3];
        weapon.transform(0, PIVOT_Y, PIVOT_Z, pivot, 0);
        float[] face = new float[3];
        float[] down = new float[3];
        weapon.transformDirection(0, 0, 1, face);
        weapon.transformDirection(0, -1, 0, down);
        float[][] from = basis(face, down);
        float[] target = {side * 0.09f, -0.18f, -0.5f};
        float[][] to = basis(new float[] {-target[0], -target[1] + 0.1f, -target[2]},
                new float[] {side * 0.72f, -0.5f, 0.48f});
        // The rotation that carries the watch's basis onto the one facing the eye: to * transpose(from).
        float[][] r = new float[3][3];
        for (int column = 0; column < 3; column++) {
            for (int row = 0; row < 3; row++) {
                r[column][row] = to[0][row] * from[0][column] + to[1][row] * from[1][column]
                        + to[2][row] * from[2][column];
            }
        }
        Quaternion turn = new Quaternion().fromBasis(r[0][0], r[0][1], r[0][2], r[1][0], r[1][1], r[1][2], r[2][0],
                r[2][1], r[2][2]);
        Quaternion rotation = new Quaternion().slerp(turn, w);
        float wobble = Math.max(0, Math.min(1, (p - 0.22f) / 0.56f));
        float[] dial = new float[3];
        float downLength = (float) Math.sqrt(down[0] * down[0] + down[1] * down[1] + down[2] * down[2]);
        rotation.transform(down[0] / downLength, down[1] / downLength, down[2] / downLength, dial);
        rotation.premul(new Quaternion().axisAngle(dial[0], dial[1], dial[2],
                side * 11 * DEGREES * (float) Math.sin(wobble * Math.PI * 2) * w));
        float lift = 0.012f * (float) Math.sin(wobble * Math.PI) * w;
        Affine move = new Affine().translate(pivot[0] + (target[0] - pivot[0]) * w,
                        pivot[1] + (target[1] - pivot[1]) * w + lift, pivot[2] + (target[2] - pivot[2]) * w)
                .rotate(rotation).translate(-pivot[0], -pivot[1], -pivot[2]);
        weapon.set(move.copy().multiply(weapon));
        arm.set(move.multiply(arm));
        return this;
    }

    /** Model Scale sizes only the watch case, about its center. */
    static void scaleCase(Affine out, float modelScale) {
        out.translate(0, PIVOT_Y, CASE_Z).scale(modelScale).translate(0, -PIVOT_Y, -CASE_Z);
    }

    /** Turns a part about its pivot's z axis. */
    static void spin(Affine out, KnifeMesh.Part part, float degrees) {
        out.translate(part.pivotX, part.pivotY, part.pivotZ).rotateZ(degrees * DEGREES)
                .translate(-part.pivotX, -part.pivotY, -part.pivotZ);
    }

    /** 0 at both ends of the watch inspect, 1 in between, with a smooth 22% ramp at each end. */
    static float easeInOut(float phase) {
        float p = clamp01(phase);
        return smootherstep(Math.min(1, p / 0.22f)) * smootherstep(Math.min(1, (1 - p) / 0.22f));
    }

    private static float smootherstep(float x) {
        return x * x * x * (x * (x * 6 - 15) + 10);
    }

    /** Clamps to 0..1, reading NaN and infinities as 0. */
    static float clamp01(float value) {
        return Float.isNaN(value) || Float.isInfinite(value) ? 0 : Math.max(0, Math.min(1, value));
    }

    /** The orthonormal basis with a along its first axis and b, made perpendicular, along its second: columns. */
    private static float[][] basis(float[] a, float[] b) {
        float[] x = normalized(a);
        float along = x[0] * b[0] + x[1] * b[1] + x[2] * b[2];
        float[] y = normalized(new float[] {b[0] - x[0] * along, b[1] - x[1] * along, b[2] - x[2] * along});
        float[] z = {x[1] * y[2] - x[2] * y[1], x[2] * y[0] - x[0] * y[2], x[0] * y[1] - x[1] * y[0]};
        return new float[][] {x, y, z};
    }

    private static float[] normalized(float[] v) {
        float length = (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        return new float[] {v[0] / length, v[1] / length, v[2] / length};
    }
}
