package cc.recte.fabric.mixin.module.effects;

import cc.recte.fabric.effects.EffectRenderer;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class EffectBootstrapMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void recte$effects$registerEffects(CallbackInfo ci) {
        EffectRenderer.register();
    }
}
