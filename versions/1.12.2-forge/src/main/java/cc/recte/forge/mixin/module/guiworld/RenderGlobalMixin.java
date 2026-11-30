package cc.recte.forge.mixin.module.guiworld;

import cc.recte.forge.guiworld.WorldPass;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 3D UI's Player Facing turns the player only while entities are drawn into the world. */
@Mixin(RenderGlobal.class)
public abstract class RenderGlobalMixin {
    @Inject(method = "renderEntities", at = @At("HEAD"))
    private void recte$guiworld$startEntities(Entity viewer, ICamera camera, float partialTicks, CallbackInfo ci) {
        WorldPass.setDrawing(true);
    }

    @Inject(method = "renderEntities", at = @At("RETURN"))
    private void recte$guiworld$endEntities(Entity viewer, ICamera camera, float partialTicks, CallbackInfo ci) {
        WorldPass.setDrawing(false);
    }
}
