package cc.recte.forge.mixin.module.world2;

import cc.recte.module.impl.WorldColor;
import cc.recte.module.impl.world.EnabledModules;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;

/**
 * WorldColor's ambient tint, multiplied into each lightmap texel's red, green and blue once sky and block light
 * are summed (and the End's override applied), before night vision, the clamp and the brightness curve.
 */
@Mixin(EntityRenderer.class)
public abstract class WorldColorLightmapMixin {
    /** A texel's color locals in updateLightmap, right before its night vision check. */
    @Unique
    private static final String recte$world2$NIGHT_VISION =
            "Lnet/minecraft/client/entity/EntityPlayerSP;isPotionActive(Lnet/minecraft/potion/Potion;)Z";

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

    @ModifyVariable(method = "updateLightmap", at = @At(value = "INVOKE", target = recte$world2$NIGHT_VISION), index = 12)
    private float recte$world2$tintRed(float red) {
        return red * recte$world2$lightTint[0];
    }

    @ModifyVariable(method = "updateLightmap", at = @At(value = "INVOKE", target = recte$world2$NIGHT_VISION), index = 13)
    private float recte$world2$tintGreen(float green) {
        return green * recte$world2$lightTint[1];
    }

    @ModifyVariable(method = "updateLightmap", at = @At(value = "INVOKE", target = recte$world2$NIGHT_VISION), index = 14)
    private float recte$world2$tintBlue(float blue) {
        return blue * recte$world2$lightTint[2];
    }
}
