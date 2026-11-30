package cc.recte.module.impl.anim;

/**
 * One frame of an emote: a value per part and axis of {@link EmoteAnimation}, NaN where the emote leaves the model
 * alone. Versions keep one per rendered player and blend it into the model by the emote's weight.
 */
public final class EmoteSample {
    /** Height in blocks of the point the whole player turns around, measured from the feet. */
    public static final float WHOLE_BODY_PIVOT = 0.7f;

    final float[] values = new float[EmoteAnimation.TRACKS];

    /** Moves each animated part and axis of the pose toward the emote, all the way at weight 1. */
    public void applyTo(ModelPose pose, float weight) {
        for (int part = 0; part < ModelPose.PARTS; part++) {
            for (int axis = 0; axis < ModelPose.AXES; axis++) {
                float target = values[part * EmoteAnimation.AXES + axis];
                if (!Float.isNaN(target)) {
                    float current = pose.get(part, axis);
                    pose.set(part, axis, current + (target - current) * weight);
                }
            }
        }
    }

    /**
     * Writes the elbow and knee bends, scaled by weight, into {@code bends} in the order of
     * {@link ModelPose#LIMBS}, 0 for limbs the emote keeps straight. Returns false if it bends none.
     */
    public boolean bends(float weight, float[] bends) {
        boolean bent = false;
        for (int limb = 0; limb < ModelPose.LIMBS; limb++) {
            float bend = values[(ModelPose.RIGHT_ARM + limb) * EmoteAnimation.AXES + EmoteAnimation.BEND];
            bent |= !Float.isNaN(bend);
            bends[limb] = Float.isNaN(bend) ? 0f : bend * weight;
        }
        return bent;
    }

    /**
     * The whole-player offset in blocks ({@link ModelPose#X} to {@link ModelPose#Z}) or rotation in radians
     * ({@link ModelPose#X_ROT} to {@link ModelPose#Z_ROT}) on an axis, scaled by weight; 0 where not animated.
     * Versions apply it right after the body's yaw: translate by the offset with {@link #WHOLE_BODY_PIVOT} added
     * to y, rotate around z, y, then x, and translate back down by the pivot.
     */
    public float wholeBody(int axis, float weight) {
        float value = values[EmoteAnimation.WHOLE_BODY * EmoteAnimation.AXES + axis];
        return Float.isNaN(value) ? 0f : value * weight;
    }

    /** A {@link EmoteAnimation#PROP} or {@link EmoteAnimation#TOOL} channel, or the fallback where not animated. */
    public float prop(int part, int axis, float fallback) {
        float value = values[part * EmoteAnimation.AXES + axis];
        return Float.isNaN(value) ? fallback : value;
    }
}
