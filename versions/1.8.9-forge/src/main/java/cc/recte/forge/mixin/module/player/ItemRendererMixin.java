package cc.recte.forge.mixin.module.player;

import cc.recte.forge.player.FirstPersonItem;
import cc.recte.module.impl.ViewModel;
import cc.recte.module.impl.player.ChatHandEditor;
import cc.recte.module.impl.player.FirstPersonHands;
import cc.recte.module.impl.player.HandBounds;
import cc.recte.module.impl.player.Transform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.FloatBuffer;

/** First-person hand hooks. 1.8.9 has no offhand and no left-handed option, so the hand is always the right main hand. */
@Mixin(ItemRenderer.class)
public abstract class ItemRendererMixin {
    @Unique
    private final FloatBuffer recte$player$glMatrix = BufferUtils.createFloatBuffer(16);
    @Unique
    private final Transform recte$player$toView = new Transform();

    @Shadow
    private void doItemUsedTransformations(float swingProgress) {
        throw new AssertionError();
    }

    @Shadow
    private void transformFirstPersonItem(float equipProgress, float swingProgress) {
        throw new AssertionError();
    }

    @Inject(method = "renderItemInFirstPerson", at = @At("HEAD"))
    private void recte$player$beginHandBounds(float partialTicks, CallbackInfo ci) {
        ChatHandEditor editor = ViewModel.chatEditor();
        if (editor != null) {
            GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, recte$player$glMatrix);
            ScaledResolution gui = new ScaledResolution(Minecraft.getMinecraft());
            editor.bounds().beginFrame(recte$player$glMatrix.get(0), recte$player$glMatrix.get(5),
                    gui.getScaledWidth(), gui.getScaledHeight());
            FirstPersonItem.begin(editor.bounds());
        }
    }

    @Inject(method = "renderItemInFirstPerson", at = @At("RETURN"))
    private void recte$player$endHandBounds(float partialTicks, CallbackInfo ci) {
        FirstPersonItem.end();
    }

    @Inject(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GlStateManager;pushMatrix()V", shift = At.Shift.AFTER))
    private void recte$player$offsetHand(float partialTicks, CallbackInfo ci) {
        Transform offset = FirstPersonHands.handOffset(false, false);
        if (offset != null) {
            GlStateManager.multMatrix(offset.buffer());
        }
    }

    @Redirect(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;doItemUsedTransformations(F)V"))
    private void recte$player$swingOffset(ItemRenderer renderer, float swingProgress) {
        if (!FirstPersonHands.replacesSwing(false)) {
            doItemUsedTransformations(swingProgress);
        }
    }

    // Ordinal 4 is the item that is not in use, after the four item-use cases.
    @Redirect(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;transformFirstPersonItem(FF)V", ordinal = 4))
    private void recte$player$swing(ItemRenderer renderer, float equipProgress, float swingProgress) {
        if (!FirstPersonHands.replacesSwing(false)) {
            transformFirstPersonItem(equipProgress, swingProgress);
            return;
        }
        GlStateManager.multMatrix(FirstPersonHands.swing(false, swingProgress).buffer());
        // transformFirstPersonItem ends with these, and 1.8.9's first-person item models expect them.
        GlStateManager.rotate(45, 0, 1, 0);
        GlStateManager.scale(0.4F, 0.4F, 0.4F);
    }

    // Ordinal 2 is the BLOCK case, where vanilla passes a swing progress of 0.
    @Redirect(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;transformFirstPersonItem(FF)V", ordinal = 2))
    private void recte$player$blockSwing(ItemRenderer renderer, float equipProgress, float swingProgress,
                                         float partialTicks) {
        transformFirstPersonItem(equipProgress, FirstPersonHands.swingsWhileBlocking()
                ? Minecraft.getMinecraft().thePlayer.getSwingProgress(partialTicks)
                : swingProgress);
    }

    @Inject(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItem(Lnet/minecraft/entity/EntityLivingBase;"
                    + "Lnet/minecraft/item/ItemStack;"
                    + "Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;)V"))
    private void recte$player$poseItem(float partialTicks, CallbackInfo ci) {
        Transform pose = FirstPersonHands.itemPose(false, false,
                Minecraft.getMinecraft().thePlayer.ticksExisted + partialTicks);
        if (pose != null) {
            // transformFirstPersonItem leaves the item turned 45 degrees about Y from where 1.9 and later draw it
            // from, and the pose's angles are measured there.
            GlStateManager.rotate(-45, 0, 1, 0);
            GlStateManager.multMatrix(pose.buffer());
            GlStateManager.rotate(45, 0, 1, 0);
        }
    }

    @Redirect(method = "renderPlayerArm", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/RenderPlayer;renderRightArm(Lnet/minecraft/client/entity/AbstractClientPlayer;)V"))
    private void recte$player$poseArm(RenderPlayer renderer, AbstractClientPlayer player) {
        Transform pose = FirstPersonHands.armPose(false);
        if (pose == null) {
            renderer.renderRightArm(player);
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.multMatrix(pose.buffer());
        renderer.renderRightArm(player);
        ChatHandEditor editor = ViewModel.chatEditor();
        if (editor != null) {
            GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, recte$player$glMatrix);
            ModelPlayer model = renderer.getMainModel();
            recte$player$trackPart(editor.bounds(), model.bipedRightArm);
            recte$player$trackPart(editor.bounds(), model.bipedRightArmwear);
        }
        GlStateManager.popMatrix();
    }

    /** A part of the arm as ModelRenderer.render places it, under the model view in recte$player$glMatrix. */
    @Unique
    private void recte$player$trackPart(HandBounds bounds, ModelRenderer part) {
        if (part.isHidden || !part.showModel) {
            return;
        }
        float pixel = 0.0625F;
        Transform toView = recte$player$toView.load(recte$player$glMatrix)
                .translate(part.offsetX, part.offsetY, part.offsetZ)
                .translate(part.rotationPointX * pixel, part.rotationPointY * pixel, part.rotationPointZ * pixel)
                .rotateZ((float) Math.toDegrees(part.rotateAngleZ))
                .rotateY((float) Math.toDegrees(part.rotateAngleY))
                .rotateX((float) Math.toDegrees(part.rotateAngleX));
        for (ModelBox box : part.cubeList) {
            bounds.addBox(false, false, toView, box.posX1 * pixel, box.posY1 * pixel, box.posZ1 * pixel,
                    box.posX2 * pixel, box.posY2 * pixel, box.posZ2 * pixel);
        }
    }
}
