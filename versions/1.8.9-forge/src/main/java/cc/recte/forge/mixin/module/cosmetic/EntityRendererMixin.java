package cc.recte.forge.mixin.module.cosmetic;

import cc.recte.forge.cosmetic.CosmeticWorldPass;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
    @Inject(method = "renderWorldPass", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ActiveRenderInfo;updateRenderInfo(Lnet/minecraft/entity/player/EntityPlayer;Z)V"))
    private void recte$cosmetics$captureView(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        CosmeticWorldPass.captureView(partialTicks);
    }

    /** Where Forge posts RenderWorldLastEvent: the world and translucent blocks are drawn, the hand is not. */
    @Inject(method = "renderWorldPass", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/client/ForgeHooksClient;dispatchRenderLast(Lnet/minecraft/client/renderer/RenderGlobal;F)V"))
    private void recte$cosmetics$renderWorldCosmetics(int pass, float partialTicks, long finishTimeNano,
            CallbackInfo ci) {
        CosmeticWorldPass.render(partialTicks);
    }
}
