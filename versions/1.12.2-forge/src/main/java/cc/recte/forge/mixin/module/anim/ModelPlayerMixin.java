package cc.recte.forge.mixin.module.anim;

import cc.recte.forge.anim.AnimatedModel;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.util.EnumHandSide;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelPlayer.class)
public abstract class ModelPlayerMixin {
    @Inject(method = "postRenderArm(FLnet/minecraft/util/EnumHandSide;)V", at = @At("RETURN"))
    private void recte$anim$holdInBentHand(float scale, EnumHandSide side, CallbackInfo ci) {
        ((AnimatedModel) (Object) this).recte$anim$animation().followForearm(side);
    }
}
