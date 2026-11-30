package cc.recte.forge.mixin.module.terrain;

import cc.recte.forge.terrain.TerrainRenderer;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Checks shader support once the GL context exists, and lets a failed stage retry after a resource reload. */
@Mixin(Minecraft.class)
public abstract class TerrainBootstrapMixin {
    @Inject(method = "startGame", at = @At("TAIL"))
    private void recte$terrain$init(CallbackInfo ci) {
        TerrainRenderer.init();
    }

    @Inject(method = "refreshResources", at = @At("TAIL"))
    private void recte$terrain$resourcesReloaded(CallbackInfo ci) {
        TerrainRenderer.onResourcesReloaded();
    }
}
