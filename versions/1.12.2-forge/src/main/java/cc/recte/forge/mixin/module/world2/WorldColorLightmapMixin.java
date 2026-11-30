package cc.recte.forge.mixin.module.world2;

import cc.recte.module.impl.WorldColor;
import cc.recte.module.impl.world.EnabledModules;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;

/**
 * WorldColor's ambient tint, multiplied into each lightmap texel's red, green and blue once sky and block light
 * are summed (and the End's override applied), before the clamp, night vision and the brightness curve.
 */
@Mixin(EntityRenderer.class)
public abstract class WorldColorLightmapMixin {
    @Shadow
    private boolean lightmapUpdateNeeded;

    /** Filled at the head of every update, before any texel reads it: Mixin 0.7 cannot merge an array literal. */
    @Unique
    private final float[] recte$world2$lightTint = new float[3];
    @Unique
    private final float[] recte$world2$nextLightTint = new float[3];

    /** A changed tint redraws the lightmap now rather than at the next tick. */
    @Inject(method = "updateLightmap", at = @At("HEAD"))
    private void recte$world2$readTint(float partialTicks, CallbackInfo ci) {
        WorldColor color = EnabledModules.get(WorldColor.class);
        float[] next = recte$world2$nextLightTint;
        if (color == null) {
            Arrays.fill(next, 1);
        } else {
            color.lightTint(next);
        }
        if (!Arrays.equals(next, recte$world2$lightTint)) {
            System.arraycopy(next, 0, recte$world2$lightTint, 0, 3);
            lightmapUpdateNeeded = true;
        }
    }

    /** The texel's colors as Forge hands them to the dimension's own lightmap hook. */
    @ModifyArg(method = "updateLightmap", at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/world/WorldProvider;getLightmapColors(FFFF[F)V"), index = 4)
    private float[] recte$world2$tintTexel(float[] colors) {
        for (int i = 0; i < 3; i++) {
            colors[i] *= recte$world2$lightTint[i];
        }
        return colors;
    }
}
