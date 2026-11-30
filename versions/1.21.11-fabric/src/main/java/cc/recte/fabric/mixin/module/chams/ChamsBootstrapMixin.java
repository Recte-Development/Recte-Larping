package cc.recte.fabric.mixin.module.chams;

import cc.recte.fabric.chams.CrystalRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class ChamsBootstrapMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void recte$chams$registerWorldPass(CallbackInfo ci) {
        WorldRenderEvents.END_MAIN.register(CrystalRenderer::drawModels);
    }
}
