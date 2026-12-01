package cc.recte.module.impl.cosmetic;

/**
 * Samples a knife's clips into weapon, arm and part transforms. Side is 1 for a hand drawn as a right arm and -1 for
 * a left arm, which mirrors every clip across the YZ plane.
 */
final class KnifePose {
    private static final float[] REST = {0, 0, 0, 0, 0, 0, 1};
    /** The forearm is brought to this angle from the knife's up axis, so the palm wraps the grip. */
    private static final float PALM_TILT = (float) Math.toRadians(70);
    /** Vanilla's arm model leans out by this many radians in first person. */
    static final float ARM_LEAN = 0.1f;

    private KnifePose() {
    }

    /**
     * Applies the frame of a track at stage progress 0..1. Equip and attack clips ease from and back to the rest pose
     * near their ends; the inspect clip fades its first and last frame into the rest pose instead.
     */
    static void sample(Affine out, float[][] track, float[] rest, int stage, float progress, int side) {
        int last = track.length - 1;
        float f = Math.max(0, Math.min(1, progress)) * last;
        int i = Math.min((int) f, Math.max(0, last - 1));
        float a = f - i;
        float[] from = track[i];
        float[] to = track[Math.min(i + 1, last)];
        float tx = from[0] + (to[0] - from[0]) * a;
        float ty = from[1] + (to[1] - from[1]) * a;
        float tz = from[2] + (to[2] - from[2]) * a;
        Quaternion rotation = new Quaternion().frame(from).slerp(new Quaternion().frame(to), a);
        if (stage == KnifeAnimator.INSPECT) {
            float edge = Math.min(f, last - f);
            if (edge < 1) {
                float weight = 1 - smoothstep(Math.max(0, edge));
                float[] end = f < 1 ? track[0] : track[last];
                Quaternion toRest = new Quaternion().frame(end).invert().mul(new Quaternion().frame(rest));
                rotation.mul(new Quaternion().slerp(toRest, weight));
                tx += (rest[0] - end[0]) * weight;
                ty += (rest[1] - end[1]) * weight;
                tz += (rest[2] - end[2]) * weight;
            }
            out.translate(side * tx, ty, tz).rotate(rotation.mirror(side));
            return;
        }
        float weight = stage == KnifeAnimator.IDLE ? 1 : Math.max(0, Math.min(1, (1 - progress) / 0.08f));
        if (stage == KnifeAnimator.ATTACK) {
            weight *= Math.max(0, Math.min(1, progress / 0.06f));
        }
        weight = smoothstep(weight);
        Quaternion blended = new Quaternion().frame(rest).slerp(rotation, weight);
        out.translate(side * (rest[0] + (tx - rest[0]) * weight), rest[1] + (ty - rest[1]) * weight,
                rest[2] + (tz - rest[2]) * weight).rotate(blended.mirror(side));
    }

    /** The arm clearance track: a translation only, sampled at twice the frame rate over the same clip. */
    static void clearance(Affine out, float[][] track, float progress, int side) {
        float f = Math.max(0, Math.min(1, progress)) * (track.length - 1);
        int i = (int) f;
        float a = f - i;
        float[] from = track[i];
        float[] to = track[Math.min(i + 1, track.length - 1)];
        out.translate(side * (from[0] + (to[0] - from[0]) * a), from[1] + (to[1] - from[1]) * a,
                from[2] + (to[2] - from[2]) * a);
    }

    /** The knife in view space, scaled by Model Scale about the model's offset point. */
    static Affine weapon(Affine out, KnifeMesh mesh, KnifeModel model, int stage, float progress, int side,
                         float modelScale) {
        float[][] idle = mesh.root.idle;
        sample(out, mesh.root.track(stage), idle[0], stage, progress, side);
        float scale = mesh.scale * modelScale;
        return out.translate(side * model.offsetX * mesh.scale, 0, 0).scale(scale)
                .translate(-side * model.offsetX, 0, 0);
    }

    /** The forearm, turned so the palm holds the grip, before the arm model's own placement. */
    static Affine arm(Affine out, KnifeMesh mesh, KnifeModel model, int stage, float progress, int side,
                      float modelScale) {
        sample(out, mesh.arm.track(stage), mesh.arm.idle[0], stage, progress, side);
        if (mesh.armFit != null) {
            clearance(out, mesh.armFit.track(stage), progress, side);
        }
        Quaternion palm = palmRotation(mesh, model);
        float[] grip = gripOffset(mesh, model, palm, modelScale);
        return out.rotate(new Quaternion().set(palm).mirror(side)).translate(side * grip[0], grip[1], grip[2]);
    }

    /** Part i's own motion for the stage; parts rest where modeled while idle. */
    static Affine part(Affine out, KnifeMesh.Part part, int stage, float progress, int side) {
        float[][] track = part.track(stage);
        if (track != null) {
            sample(out, track, REST, stage, progress, side);
        }
        return out;
    }

    /**
     * Turns the rest arm so the forearm meets the knife at {@link #PALM_TILT} and the arm's own x axis faces the
     * knife's up axis. Depends only on the rest frames of the root and arm motion.
     */
    static Quaternion palmRotation(KnifeMesh mesh, KnifeModel model) {
        Quaternion armRest = new Quaternion().frame(mesh.arm.idle[0]);
        float[] up = new float[3];
        new Quaternion().frame(mesh.root.idle[0]).transform(0, 1, 0, up);
        float[] lean = new float[3];
        float[] armY = new float[3];
        float[] armX = new float[3];
        Quaternion leanRotation = new Quaternion().axisAngle(0, 0, 1, ARM_LEAN);
        leanRotation.transform(0, 1, 0, lean);
        armRest.transform(lean[0], lean[1], lean[2], armY);
        leanRotation.transform(1, 0, 0, lean);
        armRest.transform(lean[0], lean[1], lean[2], armX);

        Quaternion tilt = new Quaternion();
        float[] axis = cross(armY, up);
        if (model.tiltsPalm && dot(axis, axis) > 1e-8f) {
            float angle = (float) Math.acos(Math.max(-1, Math.min(1, dot(armY, up)))) - PALM_TILT;
            tilt.axisAngle(axis[0], axis[1], axis[2], angle);
        }
        tilt.transform(armY[0], armY[1], armY[2], armY);
        tilt.transform(armX[0], armX[1], armX[2], armX);
        float along = dot(up, armY);
        float[] perpendicular = normalize(new float[] {up[0] - along * armY[0], up[1] - along * armY[1],
                up[2] - along * armY[2]});
        if (dot(armX, perpendicular) < 0) {
            armX[0] = -armX[0];
            armX[1] = -armX[1];
            armX[2] = -armX[2];
        }
        float twistAngle = (float) Math.atan2(dot(cross(armX, perpendicular), armY), dot(armX, perpendicular));
        Quaternion twist = new Quaternion().axisAngle(armY[0], armY[1], armY[2], twistAngle);
        return new Quaternion().set(armRest).conjugate().mul(twist).mul(tilt).mul(armRest).normalize();
    }

    /** Moves the palm along the knife's up axis by the model's grip depth, in the turned arm's frame. */
    static float[] gripOffset(KnifeMesh mesh, KnifeModel model, Quaternion palm, float modelScale) {
        float[] depth = new float[3];
        new Quaternion().frame(mesh.root.idle[0]).transform(0, model.gripDepth * mesh.scale * modelScale, 0, depth);
        Quaternion armToKnife = new Quaternion().frame(mesh.arm.idle[0]).mul(palm).conjugate();
        float[] grip = new float[3];
        armToKnife.transform(depth[0], depth[1], depth[2], grip);
        return grip;
    }

    static float smoothstep(float x) {
        return x * x * (3 - 2 * x);
    }

    private static float dot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static float[] cross(float[] a, float[] b) {
        return new float[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static float[] normalize(float[] v) {
        float length = (float) Math.sqrt(dot(v, v));
        return new float[] {v[0] / length, v[1] / length, v[2] / length};
    }
}
