package cc.recte.fabric.mixin;

import cc.recte.Recte;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "createTitle", at = @At("HEAD"), cancellable = true)
    private void recte$createTitle(CallbackInfoReturnable<String> cir) {
        cir.setReturnValue(Recte.NAME + " 1.21.11");
    }
}
