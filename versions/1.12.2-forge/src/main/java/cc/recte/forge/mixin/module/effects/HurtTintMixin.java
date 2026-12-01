package cc.recte.forge.mixin.module.effects;

import cc.recte.module.impl.HitFx;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.FloatBuffer;

/**
 * HitFX's Entity Hit Color: the hurt flash takes the HitFX color instead of red. The flash is the lightmap unit's
 * constant color, which setBrightness has just set.
 */
@Mixin(RenderLivingBase.class)
public abstract class HurtTintMixin {
    @Shadow
    protected FloatBuffer brightnessBuffer;

    @Inject(method = "setBrightness", at = @At("RETURN"))
    private void recte$effects$tintHurtFlash(EntityLivingBase entity, float partialTicks, boolean combineTextures,
                                             CallbackInfoReturnable<Boolean> cir) {
        int tint = HitFx.hurtTint();
        if (tint == 0 || !cir.getReturnValue() || (entity.hurtTime <= 0 && entity.deathTime <= 0)) {
            return;
        }
        brightnessBuffer.clear();
        brightnessBuffer.put(((tint >> 16) & 0xFF) / 255f);
        brightnessBuffer.put(((tint >> 8) & 0xFF) / 255f);
        brightnessBuffer.put((tint & 0xFF) / 255f);
        brightnessBuffer.put(0.3f);
        brightnessBuffer.flip();
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.glTexEnv(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_COLOR, brightnessBuffer);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }
}
