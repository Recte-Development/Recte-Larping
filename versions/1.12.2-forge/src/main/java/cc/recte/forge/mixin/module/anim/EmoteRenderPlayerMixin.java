package cc.recte.forge.mixin.module.anim;

import cc.recte.forge.anim.PlayerAnimation;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderPlayer.class)
public abstract class EmoteRenderPlayerMixin {
    @Inject(method = "doRender(Lnet/minecraft/client/entity/AbstractClientPlayer;DDDFF)V", at = @At("HEAD"))
    private void recte$anim$beginAnimation(AbstractClientPlayer player, double x, double y, double z, float entityYaw,
                                      float partialTicks, CallbackInfo ci) {
        PlayerAnimation.begin(player, partialTicks);
    }

    @Inject(method = "doRender(Lnet/minecraft/client/entity/AbstractClientPlayer;DDDFF)V", at = @At("RETURN"))
    private void recte$anim$endAnimation(AbstractClientPlayer player, double x, double y, double z, float entityYaw,
                                    float partialTicks, CallbackInfo ci) {
        PlayerAnimation.end(player);
    }

    @Inject(method = "applyRotations(Lnet/minecraft/client/entity/AbstractClientPlayer;FFF)V", at = @At("RETURN"))
    private void recte$anim$moveWholeBody(AbstractClientPlayer player, float ageInTicks, float rotationYaw,
                                     float partialTicks, CallbackInfo ci) {
        PlayerAnimation.moveWholeBody(player);
    }
}
