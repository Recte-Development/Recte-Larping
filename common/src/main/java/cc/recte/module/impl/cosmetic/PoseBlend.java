package cc.recte.module.impl.cosmetic;

/**
 * One hand's knife poses with a short cross-fade over a cut: when an inspect is interrupted, or a clip changes again
 * while a fade is still running. The arm fades relative to the knife, so the hand stays on the grip.
 */
final class PoseBlend {
    static final int WEAPON = 0;
    static final int ARM = 1;
    /** Part i's pose is at index FIRST_PART + i. */
    static final int FIRST_PART = 2;
    private static final double BLEND_SECONDS = 0.08;
    private static final double MAX_FRAME_GAP = 0.5;

    private KnifeMesh mesh;
    private int side;
    private float modelScale;
    private int lastStage;
    private double lastTime = Double.NaN;
    private double blendStart = Double.NEGATIVE_INFINITY;
    private Affine[] current;
    private Affine[] previous;
    private final Quaternion fromRotation = new Quaternion();
    private final Quaternion toRotation = new Quaternion();
    private final float[] fromScale = new float[3];
    private final float[] toScale = new float[3];

    void reset() {
        mesh = null;
        current = previous = null;
        lastTime = Double.NaN;
        blendStart = Double.NEGATIVE_INFINITY;
    }

    /** The poses for this frame: weapon, arm, then each part. Reused by the next call. */
    Affine[] poses(KnifeMesh mesh, KnifeModel model, KnifeAnimator.Frame frame, int side, float modelScale,
                   double time) {
        boolean continuous = mesh == this.mesh && side == this.side && modelScale == this.modelScale
                && !Double.isNaN(time) && !Double.isInfinite(time) && !Double.isNaN(lastTime)
                && time >= lastTime && time - lastTime <= MAX_FRAME_GAP;
        if (!continuous) {
            reset();
            this.mesh = mesh;
            this.side = side;
            this.modelScale = modelScale;
            current = affines(mesh.parts.size() + FIRST_PART);
            previous = affines(current.length);
        } else if (frame.interrupted || time - blendStart < BLEND_SECONDS && frame.stage != lastStage) {
            for (int i = 0; i < current.length; i++) {
                previous[i].set(current[i]);
            }
            blendStart = time;
        }

        KnifePose.weapon(current[WEAPON].identity(), mesh, model, frame.stage, frame.progress, side, modelScale);
        KnifePose.arm(current[ARM].identity(), mesh, model, frame.stage, frame.progress, side, modelScale);
        for (int i = 0; i < mesh.parts.size(); i++) {
            KnifePose.part(current[FIRST_PART + i].identity(), mesh.parts.get(i), frame.stage, frame.progress, side);
        }

        float blend = (float) Math.max(0, Math.min(1, (time - blendStart) / BLEND_SECONDS));
        if (blend < 1) {
            blend = 1 - (1 - blend) * (1 - blend);
            Affine armOnWeapon = new Affine().set(current[WEAPON]).invert().multiply(current[ARM]);
            Affine previousArmOnWeapon = new Affine().set(previous[WEAPON]).invert().multiply(previous[ARM]);
            blend(previousArmOnWeapon, armOnWeapon, blend);
            blend(previous[WEAPON], current[WEAPON], blend);
            current[ARM].set(current[WEAPON]).multiply(armOnWeapon);
            for (int i = FIRST_PART; i < current.length; i++) {
                blend(previous[i], current[i], blend);
            }
        }
        lastTime = time;
        lastStage = frame.stage;
        return current;
    }

    /** to = the blend from from to to by t: translations and scales lerp, rotations slerp. */
    private void blend(Affine from, Affine to, float t) {
        from.rotation(fromRotation).normalize();
        to.rotation(toRotation).normalize();
        fromRotation.slerp(toRotation, t);
        from.axisLengths(fromScale);
        to.axisLengths(toScale);
        to.translationRotateScale(lerp(from.translationX(), to.translationX(), t),
                lerp(from.translationY(), to.translationY(), t), lerp(from.translationZ(), to.translationZ(), t),
                fromRotation, lerp(fromScale[0], toScale[0], t), lerp(fromScale[1], toScale[1], t),
                lerp(fromScale[2], toScale[2], t));
    }

    private static float lerp(float from, float to, float t) {
        return from + (to - from) * t;
    }

    private static Affine[] affines(int count) {
        Affine[] affines = new Affine[count];
        for (int i = 0; i < count; i++) {
            affines[i] = new Affine();
        }
        return affines;
    }
}
