package cc.recte.forge.mixin.module.effects;

import cc.recte.forge.effects.HandTrails;
import net.minecraft.client.renderer.ItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
public abstract class HandMixin {
    @Inject(method = "renderItemInFirstPerson", at = @At("HEAD"))
    private void recte$effects$beginHand(float partialTicks, CallbackInfo ci) {
        HandTrails.begin(partialTicks);
    }

    @Inject(method = "renderItemInFirstPerson", at = @At("RETURN"))
    private void recte$effects$drawHandTrails(float partialTicks, CallbackInfo ci) {
        HandTrails.end();
    }
}
