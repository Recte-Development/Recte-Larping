package cc.recte.fabric.mixin.module.effects;

import cc.recte.fabric.effects.FabricEffectWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class JumpMixin {
    @Inject(method = "jumpFromGround", at = @At("RETURN"))
    private void recte$effects$observeJump(CallbackInfo ci) {
        if ((Object) this == Minecraft.getInstance().player) {
            FabricEffectWorld.INSTANCE.onJump();
        }
    }
}
