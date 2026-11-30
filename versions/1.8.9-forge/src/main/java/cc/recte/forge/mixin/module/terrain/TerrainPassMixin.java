package cc.recte.forge.mixin.module.terrain;

import cc.recte.forge.terrain.TerrainRenderer;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The terrain materials' places in the world pass: frame setup before terrain, Wet Ground's reflections right
 * after opaque entities (before outlines, particles and rain write the alpha it reads), the scene copy for water
 * before translucent terrain, and snowfall, droplets and the underwater grade after it. Snowfall replaces vanilla's
 * rain and snow while it shows.
 */
@Mixin(EntityRenderer.class)
public abstract class TerrainPassMixin {
    @Inject(method = "renderWorldPass", at = @At(value = "INVOKE_STRING",
            target = "Lnet/minecraft/profiler/Profiler;endStartSection(Ljava/lang/String;)V", args = "ldc=prepareterrain"))
    private void recte$terrain$prepare(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        TerrainRenderer.prepare(partialTicks);
    }

    @Inject(method = "renderWorldPass", at = @At(value = "INVOKE", ordinal = 0, shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/renderer/RenderGlobal;renderEntities(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/renderer/culling/ICamera;F)V"))
    private void recte$terrain$afterEntities(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        TerrainRenderer.afterEntities();
    }

    @Inject(method = "renderWorldPass", at = @At(value = "INVOKE_STRING",
            target = "Lnet/minecraft/profiler/Profiler;endStartSection(Ljava/lang/String;)V", args = "ldc=translucent"))
    private void recte$terrain$beforeTranslucent(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        TerrainRenderer.beforeTranslucent();
    }

    @Inject(method = "renderWorldPass",
            slice = @Slice(from = @At(value = "FIELD",
                    target = "Lnet/minecraft/util/EnumWorldBlockLayer;TRANSLUCENT:Lnet/minecraft/util/EnumWorldBlockLayer;")),
            at = @At(value = "INVOKE", ordinal = 0, shift = At.Shift.AFTER,
                    target = "Lnet/minecraft/client/renderer/RenderGlobal;renderBlockLayer(Lnet/minecraft/util/EnumWorldBlockLayer;DILnet/minecraft/entity/Entity;)I"))
    private void recte$terrain$afterTranslucent(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        TerrainRenderer.afterTranslucent(partialTicks);
    }

    @Inject(method = "renderRainSnow", at = @At("HEAD"), cancellable = true)
    private void recte$terrain$hideWeather(float partialTicks, CallbackInfo ci) {
        if (TerrainRenderer.hidesWeather()) {
            ci.cancel();
        }
    }
}
