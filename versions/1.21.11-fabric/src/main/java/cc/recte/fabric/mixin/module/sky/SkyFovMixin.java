package cc.recte.fabric.mixin.module.sky;

import cc.recte.fabric.sky.SkyPass;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Keeps the frame's field of view for the shader skies, which rebuild their view rays from it. */
@Mixin(GameRenderer.class)
public abstract class SkyFovMixin {
    @ModifyArg(method = "renderLevel", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/renderer/GameRenderer;getProjectionMatrix(F)Lorg/joml/Matrix4f;"))
    private float recte$sky$captureFov(float fov) {
        SkyPass.captureFov(fov);
        return fov;
    }
}
