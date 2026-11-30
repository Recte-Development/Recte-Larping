package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.CrystalRenderer;
import cc.recte.forge.chams.CrystalViewRenderer;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class ChamsWorldMixin {
    @Inject(method = "renderWorldPass", at = @At("HEAD"))
    private void recte$chams$trackCrystals(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        CrystalViewRenderer.track(partialTicks);
    }

    /** Where Forge posts RenderWorldLastEvent: the world and translucent blocks are drawn, the hand is not. */
    @Inject(method = "renderWorldPass", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/client/ForgeHooksClient;dispatchRenderLast(Lnet/minecraft/client/renderer/RenderGlobal;F)V"))
    private void recte$chams$drawWorld(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        CrystalRenderer.drawModels(partialTicks);
        CrystalViewRenderer.draw();
    }
}
