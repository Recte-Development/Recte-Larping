package cc.recte.forge.mixin.module.camera;

import cc.recte.module.impl.StretchedRes;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Stretched Res: divides the aspect ratio of every world projection, the sky's and the clouds' included so they line
 * up with the terrain; renderHand's projection keeps it, as the reference leaves the hand alone.
 */
@Mixin(EntityRenderer.class)
public abstract class StretchedResMixin {
    @ModifyArg(method = {"setupCameraTransform", "renderWorldPass", "renderCloudsCheck"},
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/util/glu/Project;gluPerspective(FFFF)V", remap = false),
            index = 1)
    private float recte$camera$stretchAspect(float aspect) {
        return aspect / StretchedRes.stretch();
    }
}
