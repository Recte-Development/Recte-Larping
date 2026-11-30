package cc.recte.forge.mixin.module.effects;

import cc.recte.forge.effects.ForgeEffectWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityLivingBase.class)
public abstract class JumpMixin {
    @Inject(method = "jump", at = @At("RETURN"))
    private void recte$effects$observeJump(CallbackInfo ci) {
        if ((Object) this == Minecraft.getMinecraft().thePlayer) {
            ForgeEffectWorld.INSTANCE.onJump();
        }
    }
}
