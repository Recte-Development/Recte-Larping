package cc.recte.forge.anim;

import cc.recte.forge.mixin.module.anim.ModelBoxAccessor;
import cc.recte.module.impl.anim.ModelPose;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;

/**
 * Elbows and knees for a biped model. Each arm and leg, and a player model's sleeves and pants, gets a copy cut at
 * the elbow, 4 pixels below the shoulder pivot, or at the knee, 6 below the hip, whose lower half turns on a joint.
 * While bent the copies draw in place of the parts' own boxes; they keep the boxes' texture layout, so skins and
 * armor map as before.
 */
final class LimbRig {
    private static final float ELBOW = 4f;
    private static final float KNEE = 6f;
    /** The +y face of a box, its hand or foot end. */
    private static final int END_FACE = 3;
    private static final float DEGREES = (float) (180 / Math.PI);

    /** Parts in {@link ModelPose#LIMBS} order, then a player model's overlays in the same order. */
    private final ModelRenderer[] parts;
    private final ModelRenderer[] uppers;
    private final ModelRenderer[] joints;
    private boolean bent;

    LimbRig(ModelBiped model) {
        if (model instanceof ModelPlayer) {
            ModelPlayer player = (ModelPlayer) model;
            parts = new ModelRenderer[] {model.bipedRightArm, model.bipedLeftArm, model.bipedRightLeg,
                    model.bipedLeftLeg, player.bipedRightArmwear, player.bipedLeftArmwear, player.bipedRightLegwear,
                    player.bipedLeftLegwear};
        } else {
            parts = new ModelRenderer[] {model.bipedRightArm, model.bipedLeftArm, model.bipedRightLeg,
                    model.bipedLeftLeg};
        }
        uppers = new ModelRenderer[parts.length];
        joints = new ModelRenderer[parts.length];
        for (int i = 0; i < parts.length; i++) {
            cut(model, i, i % ModelPose.LIMBS < 2 ? ELBOW : KNEE);
        }
    }

    /** Leaves parts that are not a single box with whole-pixel sides, such as modded ones, straight. */
    private void cut(ModelBiped model, int index, float joint) {
        ModelRenderer part = parts[index];
        if (part.cubeList.size() != 1) {
            return;
        }
        ModelBox box = part.cubeList.get(0);
        float top = joint - 1f;
        if (!(box.posY1 < top && box.posY2 > joint) || box.posY1 != Math.round(box.posY1)) {
            return;
        }
        int width = Math.round(box.posX2 - box.posX1);
        int depth = Math.round(box.posZ2 - box.posZ1);
        // The top face lies the box's inflation above its stored corner.
        float inflation = box.posY1 - (float) ((ModelBoxAccessor) box).recte$anim$quads()[2].vertexPositions[0].vector3D.yCoord;
        int u = ((LimbPart) part).recte$anim$textureU();
        int v = ((LimbPart) part).recte$anim$textureV();

        ModelRenderer upper = childOf(model, part);
        upper.cubeList.add(new ModelBox(upper, u, v, box.posX1, box.posY1, box.posZ1, width,
                Math.round(joint - box.posY1), depth, inflation, part.mirror));
        // The lower half starts a pixel above the joint, so a bend opens no gap. Its sides read the texture rows
        // below that cut; its end face is the box's own.
        ModelRenderer lower = childOf(model, part);
        lower.setRotationPoint(0f, joint, 0f);
        int lowerHeight = Math.round(box.posY2 - top);
        ModelBox sides = new ModelBox(lower, u, v + Math.round(top - box.posY1), box.posX1, top - joint, box.posZ1,
                width, lowerHeight, depth, inflation, part.mirror);
        ModelBox end = new ModelBox(lower, u, v, box.posX1, top - joint, box.posZ1, width, lowerHeight, depth,
                inflation, part.mirror);
        ((ModelBoxAccessor) sides).recte$anim$quads()[END_FACE] = ((ModelBoxAccessor) end).recte$anim$quads()[END_FACE];
        lower.cubeList.add(sides);
        upper.addChild(lower);
        upper.showModel = false;
        part.addChild(upper);
        uppers[index] = upper;
        joints[index] = lower;
    }

    /** A part with the original's texture layout, kept out of the model's own list, which picks arrow spots. */
    private static ModelRenderer childOf(ModelBiped model, ModelRenderer part) {
        ModelRenderer child = new ModelRenderer(model);
        model.boxList.remove(child);
        child.setTextureSize((int) part.textureWidth, (int) part.textureHeight);
        child.mirror = part.mirror;
        return child;
    }

    void bend(float[] bends) {
        for (int i = 0; i < parts.length; i++) {
            if (uppers[i] != null) {
                ((LimbPart) parts[i]).recte$anim$skipBox(true);
                uppers[i].showModel = true;
                joints[i].rotateAngleX = bends[i % ModelPose.LIMBS];
            }
        }
        bent = true;
    }

    void straighten() {
        if (!bent) {
            return;
        }
        for (int i = 0; i < parts.length; i++) {
            if (uppers[i] != null) {
                ((LimbPart) parts[i]).recte$anim$skipBox(false);
                uppers[i].showModel = false;
            }
        }
        bent = false;
    }

    /** Arm 0 is the right one. Turns around the elbow, in model pixels of 1/16 block. */
    void followForearm(int arm) {
        ModelRenderer joint = joints[arm];
        if (bent && joint != null) {
            GlStateManager.translate(0f, ELBOW / 16f, 0f);
            GlStateManager.rotate(joint.rotateAngleX * DEGREES, 1f, 0f, 0f);
            GlStateManager.translate(0f, -ELBOW / 16f, 0f);
        }
    }
}
