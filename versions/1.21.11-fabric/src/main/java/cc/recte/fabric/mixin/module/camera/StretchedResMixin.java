package cc.recte.fabric.mixin.module.camera;

import cc.recte.module.impl.StretchedRes;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Stretched Res: divides the aspect ratio of the world projection, which culling also uses. The hand's projection
 * is built elsewhere and keeps it, as in the reference.
 */
@Mixin(GameRenderer.class)
public abstract class StretchedResMixin {
    @ModifyArg(method = "getProjectionMatrix",
            at = @At(value = "INVOKE", target = "Lorg/joml/Matrix4f;perspective(FFFF)Lorg/joml/Matrix4f;", remap = false),
            index = 1)
    private float recte$camera$stretchAspect(float aspect) {
        return aspect / StretchedRes.stretch();
    }
}
