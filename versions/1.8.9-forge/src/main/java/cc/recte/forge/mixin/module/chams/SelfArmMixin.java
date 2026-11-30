package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.SelfVisualsRenderer;
import net.minecraft.client.model.ModelPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** SelfVisuals' First Person Arms; only the first-person hands draw a lone arm. */
@Mixin(ModelPlayer.class)
public abstract class SelfArmMixin {
    @Inject(method = "renderRightArm", at = @At("HEAD"))
    private void recte$chams$beginRightArm(CallbackInfo ci) {
        SelfVisualsRenderer.beginArm();
    }

    @Inject(method = "renderRightArm", at = @At("RETURN"))
    private void recte$chams$endRightArm(CallbackInfo ci) {
        SelfVisualsRenderer.endArm();
    }

    @Inject(method = "renderLeftArm", at = @At("HEAD"))
    private void recte$chams$beginLeftArm(CallbackInfo ci) {
        SelfVisualsRenderer.beginArm();
    }

    @Inject(method = "renderLeftArm", at = @At("RETURN"))
    private void recte$chams$endLeftArm(CallbackInfo ci) {
        SelfVisualsRenderer.endArm();
    }
}
