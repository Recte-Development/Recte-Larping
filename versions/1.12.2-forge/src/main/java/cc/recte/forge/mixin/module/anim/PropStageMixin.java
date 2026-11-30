package cc.recte.forge.mixin.module.anim;

import cc.recte.forge.anim.PropStage;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class PropStageMixin {
    /** Where Forge posts RenderWorldLastEvent: the world and translucent blocks are drawn, the hand is not. */
    @Inject(method = "renderWorldPass", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/client/ForgeHooksClient;dispatchRenderLast(Lnet/minecraft/client/renderer/RenderGlobal;F)V"))
    private void recte$anim$renderProps(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        PropStage.render(partialTicks);
    }
}
