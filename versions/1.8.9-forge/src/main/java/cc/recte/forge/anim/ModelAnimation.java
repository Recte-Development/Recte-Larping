package cc.recte.forge.anim;

import cc.recte.module.impl.anim.ModelPose;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;

/**
 * One biped model's emote or walk-style pose. Vanilla sets only some of the parts' values on each pose, so the ones
 * a pose changed are put back before the next, which may be for another player; the limb rig bends on top.
 */
public final class ModelAnimation {
    private final ModelBiped model;
    private final ModelPose vanilla = new ModelPose();
    private boolean changed;
    private LimbRig rig;

    public ModelAnimation(ModelBiped model) {
        this.model = model;
    }

    /** At the start of a pose: the parts as vanilla left them, limbs straight. */
    public void restore() {
        if (changed) {
            write(vanilla, model);
            changed = false;
        }
        if (rig != null) {
            rig.straighten();
        }
    }

    /** Keeps the pose vanilla just set, before an emote or walk style changes it, and returns it. */
    ModelPose remember() {
        read(model, vanilla);
        changed = true;
        return vanilla;
    }

    void bend(float[] bends) {
        if (rig == null) {
            rig = new LimbRig(model);
        }
        rig.bend(bends);
    }

    /** In the right arm's frame, the only one that holds items here: turns the item with the bent forearm. */
    public void followRightForearm() {
        if (rig != null) {
            rig.followForearm(0);
        }
    }

    /** The same in the left arm's frame, for props held in both hands. */
    public void followLeftForearm() {
        if (rig != null) {
            rig.followForearm(1);
        }
    }

    static void read(ModelBiped model, ModelPose pose) {
        read(pose, ModelPose.HEAD, model.bipedHead);
        read(pose, ModelPose.BODY, model.bipedBody);
        read(pose, ModelPose.RIGHT_ARM, model.bipedRightArm);
        read(pose, ModelPose.LEFT_ARM, model.bipedLeftArm);
        read(pose, ModelPose.RIGHT_LEG, model.bipedRightLeg);
        read(pose, ModelPose.LEFT_LEG, model.bipedLeftLeg);
    }

    static void write(ModelPose pose, ModelBiped model) {
        write(pose, ModelPose.HEAD, model.bipedHead);
        write(pose, ModelPose.BODY, model.bipedBody);
        write(pose, ModelPose.RIGHT_ARM, model.bipedRightArm);
        write(pose, ModelPose.LEFT_ARM, model.bipedLeftArm);
        write(pose, ModelPose.RIGHT_LEG, model.bipedRightLeg);
        write(pose, ModelPose.LEFT_LEG, model.bipedLeftLeg);
    }

    private static void read(ModelPose pose, int part, ModelRenderer renderer) {
        pose.read(part, renderer.rotationPointX, renderer.rotationPointY, renderer.rotationPointZ,
                renderer.rotateAngleX, renderer.rotateAngleY, renderer.rotateAngleZ);
    }

    private static void write(ModelPose pose, int part, ModelRenderer renderer) {
        renderer.rotationPointX = pose.get(part, ModelPose.X);
        renderer.rotationPointY = pose.get(part, ModelPose.Y);
        renderer.rotationPointZ = pose.get(part, ModelPose.Z);
        renderer.rotateAngleX = pose.get(part, ModelPose.X_ROT);
        renderer.rotateAngleY = pose.get(part, ModelPose.Y_ROT);
        renderer.rotateAngleZ = pose.get(part, ModelPose.Z_ROT);
    }
}
