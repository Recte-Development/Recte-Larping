package cc.recte.forge.mixin.module.effects;

import cc.recte.forge.effects.ForgeEffectWorld;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class EffectTickMixin {
    @Inject(method = "runTick", at = @At("TAIL"))
    private void recte$effects$tickEffects(CallbackInfo ci) {
        ForgeEffectWorld.INSTANCE.tick();
    }
}
