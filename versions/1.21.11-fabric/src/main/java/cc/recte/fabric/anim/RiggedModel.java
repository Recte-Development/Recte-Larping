package cc.recte.fabric.anim;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.HumanoidArm;

/** Implemented on every player model, the skin and the armor ones: elbows and knees through a {@link LimbRig}. */
public interface RiggedModel {
    /** Bends by the angles in {@link cc.recte.module.impl.anim.ModelPose#LIMBS} order until the next pose. */
    void recte$anim$bend(float[] bends);

    /** Back to the vanilla limbs, before each pose and before a first-person arm is drawn. */
    void recte$anim$straighten();

    /** Turns a held item's transform with the bent forearm. */
    void recte$anim$followForearm(HumanoidArm arm, PoseStack poseStack);
}
