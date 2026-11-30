package cc.recte.forge.mixin.module.misc;

import cc.recte.module.impl.SmoothCamera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * SmoothCamera. orientCamera keeps the eye position in its first three locals and pulls the third person camera
 * back from there, stopping at walls: the eye is swapped for the smoothed pivot before that, and since the world is
 * drawn relative to the entity's position, the camera is then moved from the eye to the pivot.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
    @Shadow
    @Final
    private Minecraft mc;
    @Unique
    private boolean recte$smoothing;
    @Unique
    private double recte$eyeX;
    @Unique
    private double recte$eyeY;
    @Unique
    private double recte$eyeZ;

    @Inject(method = "orientCamera", at = @At("HEAD"))
    private void recte$followEye(float partialTicks, CallbackInfo ci) {
        recte$smoothing = false;
        SmoothCamera camera = SmoothCamera.active();
        if (camera == null) {
            return;
        }
        Entity entity = mc.getRenderViewEntity();
        if (mc.world == null || mc.player == null || !mc.player.isEntityAlive() || entity == null
                || entity instanceof EntityLivingBase && ((EntityLivingBase) entity).isPlayerSleeping()) {
            camera.reset();
            return;
        }
        double x = entity.prevPosX + (entity.posX - entity.prevPosX) * partialTicks;
        double y = entity.prevPosY + (entity.posY - entity.prevPosY) * partialTicks + entity.getEyeHeight();
        double z = entity.prevPosZ + (entity.posZ - entity.prevPosZ) * partialTicks;
        int view = mc.gameSettings.thirdPersonView;
        if (camera.follow(mc.world, entity, view, view == 0, x, y, z)) {
            recte$smoothing = true;
            recte$eyeX = x;
            recte$eyeY = y;
            recte$eyeZ = z;
        }
    }

    @ModifyVariable(method = "orientCamera", at = @At(value = "STORE", ordinal = 0), index = 4)
    private double recte$pivotX(double eyeX) {
        return recte$smoothing ? SmoothCamera.active().x() : eyeX;
    }

    @ModifyVariable(method = "orientCamera", at = @At(value = "STORE", ordinal = 0), index = 6)
    private double recte$pivotY(double eyeY) {
        return recte$smoothing ? SmoothCamera.active().y() : eyeY;
    }

    @ModifyVariable(method = "orientCamera", at = @At(value = "STORE", ordinal = 0), index = 8)
    private double recte$pivotZ(double eyeZ) {
        return recte$smoothing ? SmoothCamera.active().z() : eyeZ;
    }

    @Inject(method = "orientCamera", at = @At("TAIL"))
    private void recte$moveToPivot(float partialTicks, CallbackInfo ci) {
        if (recte$smoothing) {
            SmoothCamera camera = SmoothCamera.active();
            GlStateManager.translate((float) (recte$eyeX - camera.x()), (float) (recte$eyeY - camera.y()),
                    (float) (recte$eyeZ - camera.z()));
        }
    }
}
