package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.HandPass;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hand Chams and EchoHand around the first-person hands. renderHand only draws them in first person, with the GUI
 * shown, outside spectator mode and not while sleeping, and the depth buffer is cleared right before.
 */
@Mixin(EntityRenderer.class)
public abstract class HandPassMixin {
    @Inject(method = "renderHand", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItemInFirstPerson(F)V"))
    private void recte$chams$beginHands(float partialTicks, int xOffset, CallbackInfo ci) {
        HandPass.begin();
    }

    @Inject(method = "renderHand", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItemInFirstPerson(F)V", shift = At.Shift.AFTER))
    private void recte$chams$endHands(float partialTicks, int xOffset, CallbackInfo ci) {
        HandPass.end(partialTicks);
    }
}
