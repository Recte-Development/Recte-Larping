package cc.recte.forge.mixin.module.sky;

import cc.recte.forge.sky.SkyPass;
import cc.recte.module.impl.Sky;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Starts each world render pass for the Sky module, gives atmospheric fog the sky's horizon color, and scales the
 * atmospheric fog distances under a world style. Priority 900 scales the sky fog end before the Fog module's
 * Clear Sky raises it, the reference's order.
 */
@Mixin(value = EntityRenderer.class, priority = 900)
public abstract class SkyFogMixin {
    @Shadow
    private float fogColorRed;
    @Shadow
    private float fogColorGreen;
    @Shadow
    private float fogColorBlue;

    @Inject(method = "renderWorldPass", at = @At("HEAD"))
    private void recte$sky$beginPass(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        SkyPass.beginPass(partialTicks);
    }

    /** Where vanilla's atmospheric color is complete: after sunrise, sky and weather, before fluids and effects. */
    @Inject(method = "updateFogColor", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ActiveRenderInfo;getBlockStateAtEntityViewpoint(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;F)Lnet/minecraft/block/state/IBlockState;"))
    private void recte$sky$matchFog(float partialTicks, CallbackInfo ci) {
        Sky sky = SkyPass.current();
        if (sky != null && sky.tintsFog()) {
            int color = sky.fogColor();
            fogColorRed = (color >> 16 & 0xFF) / 255f;
            fogColorGreen = (color >> 8 & 0xFF) / 255f;
            fogColorBlue = (color & 0xFF) / 255f;
        }
    }

    @ModifyArg(method = "setupFog",
            slice = @Slice(from = @At(value = "FIELD", ordinal = 1,
                    target = "Lnet/minecraft/client/renderer/EntityRenderer;farPlaneDistance:F")),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;setFogStart(F)V"))
    private float recte$sky$scaleFogStart(float start) {
        return start * SkyPass.fogScale();
    }

    @ModifyArg(method = "setupFog",
            slice = @Slice(from = @At(value = "FIELD", ordinal = 1,
                    target = "Lnet/minecraft/client/renderer/EntityRenderer;farPlaneDistance:F")),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;setFogEnd(F)V"))
    private float recte$sky$scaleFogEnd(float end) {
        return end * SkyPass.fogScale();
    }
}
