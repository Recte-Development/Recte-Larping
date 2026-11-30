package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.SelfVisualsRenderer;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.entity.Entity;
import net.minecraftforge.client.MinecraftForgeClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** SelfVisuals around the first entity pass, which draws the player before translucent terrain. */
@Mixin(RenderGlobal.class)
public abstract class SelfWorldMixin {
    @Inject(method = "renderEntities", at = @At("HEAD"))
    private void recte$chams$beginSelf(Entity viewEntity, ICamera camera, float partialTicks, CallbackInfo ci) {
        if (MinecraftForgeClient.getRenderPass() == 0) {
            SelfVisualsRenderer.beginEntities(partialTicks);
        }
    }

    @Inject(method = "renderEntities", at = @At("RETURN"))
    private void recte$chams$endSelf(Entity viewEntity, ICamera camera, float partialTicks, CallbackInfo ci) {
        if (MinecraftForgeClient.getRenderPass() == 0) {
            SelfVisualsRenderer.endEntities();
        }
    }
}
