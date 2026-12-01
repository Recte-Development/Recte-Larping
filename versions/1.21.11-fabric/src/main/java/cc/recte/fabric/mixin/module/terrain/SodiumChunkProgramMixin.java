package cc.recte.fabric.mixin.module.terrain;

import cc.recte.fabric.terrain.SodiumTerrain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sodium asks for its chunk program before every terrain pass: hands it the material variant instead. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.ShaderChunkRenderer", remap = false)
public abstract class SodiumChunkProgramMixin {
    @Inject(method = "compileProgram", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void recte$terrain$variant(@Coerce Object options, CallbackInfoReturnable<Object> cir) {
        Object variant = SodiumTerrain.program(this, options);
        if (variant != null) {
            cir.setReturnValue(variant);
        }
    }

    @Inject(method = "delete", at = @At("TAIL"), require = 0, remap = false)
    private void recte$terrain$forgetVariants(CallbackInfo ci) {
        SodiumTerrain.forget(this);
    }
}
