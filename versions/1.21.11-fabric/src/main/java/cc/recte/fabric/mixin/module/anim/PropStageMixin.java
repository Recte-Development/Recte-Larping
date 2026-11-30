package cc.recte.fabric.mixin.module.anim;

import cc.recte.fabric.anim.PropStage;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class PropStageMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void recte$anim$registerPropStage(CallbackInfo ci) {
        PropStage.register();
    }
}
