package cc.recte.fabric.mixin.module.terrain;

import cc.recte.fabric.terrain.SodiumTerrain;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Patches the chunk shader sources while Sodium compiles the material variant of its program. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.gl.shader.ShaderLoader", remap = false)
public abstract class SodiumShaderSourceMixin {
    @Inject(method = "getShaderSource", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void recte$terrain$patchSource(Identifier id, CallbackInfoReturnable<String> cir) {
        String source = cir.getReturnValue();
        String patched = SodiumTerrain.patchSource(id, source);
        if (patched != source) {
            cir.setReturnValue(patched);
        }
    }
}
