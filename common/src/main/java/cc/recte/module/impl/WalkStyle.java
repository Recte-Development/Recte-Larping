package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.anim.ModelPose;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

/**
 * Restyles your own walk cycle in third person, with elbows and knees that bend. Versions call {@link #pose} for the
 * local player's model while it walks, is not riding, gliding, swimming or emoting, and the camera is not first
 * person, then bend the limbs.
 */
public final class WalkStyle extends Module {
    private final ModeSetting style = add(new ModeSetting("Style", "Local walking choreography", "Natural",
            "Natural", "Swagger", "Robot", "Sneaky", "Hands in pockets", "Ninja run", "Zombie", "Bouncy", "Runway"));
    private final NumberSetting strength = add(new NumberSetting("Strength", "Animation strength in percent",
            100.0, 30.0, 150.0, 5.0));

    public WalkStyle() {
        super("Walk Style", "Walking animations where your knees and elbows actually bend", Category.COSMETICS);
    }

    /**
     * Changes the vanilla walk pose for the style and writes the elbow and knee bends in radians, in the order of
     * {@link ModelPose#LIMBS}, into {@code bends}. Walk position and speed are vanilla's limb swing and its amount.
     * Returns false, changing nothing, while the player barely moves.
     */
    public boolean pose(ModelPose pose, float walkPosition, float walkSpeed, float[] bends) {
        float amount = Math.min(1f, walkSpeed) * strength.floatValue() / 100f;
        if (amount < 0.02f) {
            return false;
        }
        float phase = walkPosition * 0.6662f;
        float sin = (float) Math.sin(phase);
        float cos = (float) Math.cos(phase);
        // A knee bends while its leg swings forward, as vanilla's right leg does while sin is positive.
        float rightSwing = Math.max(0f, sin);
        float leftSwing = Math.max(0f, -sin);
        float rightElbow = 0.3f + Math.max(0f, -cos) * 0.4f;
        float leftElbow = 0.3f + Math.max(0f, cos) * 0.4f;
        float rightKnee = rightSwing * 1.1f;
        float leftKnee = leftSwing * 1.1f;
        switch (style.get()) {
            case "Swagger":
                add(pose, ModelPose.BODY, ModelPose.Y_ROT, sin * 0.28f * amount);
                pose.set(ModelPose.RIGHT_ARM, ModelPose.X_ROT, cos * 1.25f * amount);
                pose.set(ModelPose.LEFT_ARM, ModelPose.X_ROT, -cos * 1.25f * amount);
                add(pose, ModelPose.RIGHT_ARM, ModelPose.Z_ROT, 0.18f * amount);
                add(pose, ModelPose.LEFT_ARM, ModelPose.Z_ROT, -0.18f * amount);
                add(pose, ModelPose.HEAD, ModelPose.Z_ROT, sin * 0.08f * amount);
                rightElbow = 0.45f + Math.max(0f, -cos) * 0.4f;
                leftElbow = 0.45f + Math.max(0f, cos) * 0.4f;
                rightKnee = rightSwing * 0.9f;
                leftKnee = leftSwing * 0.9f;
                break;
            case "Robot":
                float step = Math.round(cos * 2f) / 2f;
                pose.set(ModelPose.RIGHT_ARM, ModelPose.X_ROT, step * 0.8f * amount);
                pose.set(ModelPose.LEFT_ARM, ModelPose.X_ROT, -step * 0.8f * amount);
                pose.set(ModelPose.RIGHT_ARM, ModelPose.Z_ROT, 0f);
                pose.set(ModelPose.LEFT_ARM, ModelPose.Z_ROT, 0f);
                pose.set(ModelPose.RIGHT_LEG, ModelPose.X_ROT, -step * 0.7f * amount);
                pose.set(ModelPose.LEFT_LEG, ModelPose.X_ROT, step * 0.7f * amount);
                pose.set(ModelPose.HEAD, ModelPose.X_ROT, 0f);
                pose.set(ModelPose.HEAD, ModelPose.Y_ROT, 0f);
                rightElbow = 1.57f;
                leftElbow = 1.57f;
                rightKnee = Math.max(0f, step) * 0.6f;
                leftKnee = Math.max(0f, -step) * 0.6f;
                break;
            case "Sneaky":
                pose.set(ModelPose.RIGHT_ARM, ModelPose.X_ROT, (-0.7f + cos * 0.25f) * amount);
                pose.set(ModelPose.LEFT_ARM, ModelPose.X_ROT, (-0.7f - cos * 0.25f) * amount);
                add(pose, ModelPose.RIGHT_ARM, ModelPose.Z_ROT, -0.1f * amount);
                add(pose, ModelPose.LEFT_ARM, ModelPose.Z_ROT, 0.1f * amount);
                add(pose, ModelPose.BODY, ModelPose.X_ROT, 0.2f * amount);
                add(pose, ModelPose.HEAD, ModelPose.X_ROT, 0.15f * amount);
                pose.set(ModelPose.RIGHT_LEG, ModelPose.X_ROT, cos * 0.7f * amount);
                pose.set(ModelPose.LEFT_LEG, ModelPose.X_ROT, -cos * 0.7f * amount);
                rightElbow = 1.5f;
                leftElbow = 1.5f;
                rightKnee = 0.7f + rightSwing * 0.5f;
                leftKnee = 0.7f + leftSwing * 0.5f;
                break;
            case "Hands in pockets":
                pose.set(ModelPose.RIGHT_ARM, ModelPose.X_ROT, 0.2f * amount);
                pose.set(ModelPose.LEFT_ARM, ModelPose.X_ROT, 0.2f * amount);
                pose.set(ModelPose.RIGHT_ARM, ModelPose.Z_ROT, 0.05f);
                pose.set(ModelPose.LEFT_ARM, ModelPose.Z_ROT, -0.05f);
                scale(pose, ModelPose.RIGHT_LEG, ModelPose.X_ROT, 0.75f);
                scale(pose, ModelPose.LEFT_LEG, ModelPose.X_ROT, 0.75f);
                add(pose, ModelPose.HEAD, ModelPose.Z_ROT, sin * 0.05f * amount);
                rightElbow = 0.9f;
                leftElbow = 0.9f;
                rightKnee = rightSwing * 0.6f;
                leftKnee = leftSwing * 0.6f;
                break;
            case "Ninja run":
                pose.set(ModelPose.RIGHT_ARM, ModelPose.X_ROT, 1.25f * amount);
                pose.set(ModelPose.LEFT_ARM, ModelPose.X_ROT, 1.25f * amount);
                pose.set(ModelPose.RIGHT_ARM, ModelPose.Z_ROT, 0.2f * amount);
                pose.set(ModelPose.LEFT_ARM, ModelPose.Z_ROT, -0.2f * amount);
                add(pose, ModelPose.BODY, ModelPose.X_ROT, 0.35f * amount);
                add(pose, ModelPose.HEAD, ModelPose.X_ROT, -0.2f * amount);
                pose.set(ModelPose.RIGHT_LEG, ModelPose.X_ROT, cos * 1.6f * amount);
                pose.set(ModelPose.LEFT_LEG, ModelPose.X_ROT, -cos * 1.6f * amount);
                rightElbow = 0.1f;
                leftElbow = 0.1f;
                rightKnee = rightSwing * 1.5f;
                leftKnee = leftSwing * 1.5f;
                break;
            case "Zombie":
                pose.set(ModelPose.RIGHT_ARM, ModelPose.X_ROT, -1.45f + sin * 0.06f);
                pose.set(ModelPose.LEFT_ARM, ModelPose.X_ROT, -1.45f - sin * 0.06f);
                scale(pose, ModelPose.RIGHT_LEG, ModelPose.X_ROT, 0.45f);
                scale(pose, ModelPose.LEFT_LEG, ModelPose.X_ROT, 0.45f);
                add(pose, ModelPose.HEAD, ModelPose.Z_ROT, sin * 0.12f * amount);
                add(pose, ModelPose.BODY, ModelPose.Z_ROT, sin * 0.05f * amount);
                rightElbow = 0.15f;
                leftElbow = 0.15f;
                rightKnee = rightSwing * 0.3f;
                leftKnee = leftSwing * 0.3f;
                break;
            case "Bouncy":
                pose.set(ModelPose.RIGHT_ARM, ModelPose.X_ROT, cos * 1.3f * amount);
                pose.set(ModelPose.LEFT_ARM, ModelPose.X_ROT, -cos * 1.3f * amount);
                pose.set(ModelPose.RIGHT_LEG, ModelPose.X_ROT, cos * 1.5f * amount);
                pose.set(ModelPose.LEFT_LEG, ModelPose.X_ROT, -cos * 1.5f * amount);
                add(pose, ModelPose.HEAD, ModelPose.X_ROT, Math.abs(sin) * 0.12f * amount);
                rightElbow = 0.8f;
                leftElbow = 0.8f;
                rightKnee = rightSwing * 1.6f;
                leftKnee = leftSwing * 1.6f;
                break;
            case "Runway":
                add(pose, ModelPose.BODY, ModelPose.Z_ROT, sin * 0.1f * amount);
                add(pose, ModelPose.BODY, ModelPose.Y_ROT, sin * 0.12f * amount);
                pose.set(ModelPose.RIGHT_ARM, ModelPose.X_ROT, cos * 0.45f * amount);
                pose.set(ModelPose.LEFT_ARM, ModelPose.X_ROT, -cos * 0.45f * amount);
                pose.set(ModelPose.RIGHT_LEG, ModelPose.Y_ROT, -0.18f * amount);
                pose.set(ModelPose.LEFT_LEG, ModelPose.Y_ROT, 0.18f * amount);
                add(pose, ModelPose.HEAD, ModelPose.Z_ROT, -sin * 0.04f * amount);
                rightElbow = 0.25f;
                leftElbow = 0.25f;
                rightKnee = rightSwing * 0.7f;
                leftKnee = leftSwing * 0.7f;
                break;
            default:
                break;
        }
        // Elbows fold the forearm forward, knees the shin back.
        bends[0] = -rightElbow * amount;
        bends[1] = -leftElbow * amount;
        bends[2] = rightKnee * amount;
        bends[3] = leftKnee * amount;
        return true;
    }

    private static void add(ModelPose pose, int part, int axis, float value) {
        pose.set(part, axis, pose.get(part, axis) + value);
    }

    private static void scale(ModelPose pose, int part, int axis, float factor) {
        pose.set(part, axis, pose.get(part, axis) * factor);
    }
}
