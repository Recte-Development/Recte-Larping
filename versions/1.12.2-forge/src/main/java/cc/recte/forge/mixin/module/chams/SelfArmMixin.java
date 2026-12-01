package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.SelfVisualsRenderer;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * SelfVisuals' First Person Arms, around the arm's two parts; only the first-person hands draw a lone arm. Vanilla
 * turns blending off right after them.
 */
@Mixin(RenderPlayer.class)
public abstract class SelfArmMixin {
    private static final String recte$chams$PART = "Lnet/minecraft/client/model/ModelRenderer;render(F)V";
    private static final String recte$chams$DONE = "Lnet/minecraft/client/renderer/GlStateManager;disableBlend()V";

    @Inject(method = "renderRightArm", at = @At(value = "INVOKE", target = recte$chams$PART, ordinal = 0))
    private void recte$chams$beginRightArm(AbstractClientPlayer player, CallbackInfo ci) {
        SelfVisualsRenderer.beginArm();
    }

    @Inject(method = "renderRightArm", at = @At(value = "INVOKE", target = recte$chams$DONE))
    private void recte$chams$endRightArm(AbstractClientPlayer player, CallbackInfo ci) {
        SelfVisualsRenderer.endArm();
    }

    @Inject(method = "renderLeftArm", at = @At(value = "INVOKE", target = recte$chams$PART, ordinal = 0))
    private void recte$chams$beginLeftArm(AbstractClientPlayer player, CallbackInfo ci) {
        SelfVisualsRenderer.beginArm();
    }

    @Inject(method = "renderLeftArm", at = @At(value = "INVOKE", target = recte$chams$DONE))
    private void recte$chams$endLeftArm(AbstractClientPlayer player, CallbackInfo ci) {
        SelfVisualsRenderer.endArm();
    }
}
