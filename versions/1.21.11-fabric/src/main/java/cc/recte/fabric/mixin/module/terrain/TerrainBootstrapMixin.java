package cc.recte.fabric.mixin.module.terrain;

import cc.recte.fabric.terrain.TerrainRenderer;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class TerrainBootstrapMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void recte$terrain$register(CallbackInfo ci) {
        TerrainRenderer.register();
    }
}
