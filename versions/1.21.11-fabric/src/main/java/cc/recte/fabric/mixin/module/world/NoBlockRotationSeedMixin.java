package cc.recte.fabric.mixin.module.world;

import cc.recte.module.impl.NoBlockRotation;
import cc.recte.module.impl.world.EnabledModules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The seed every block model variant is picked with, in section meshing (vanilla and Sodium), moving blocks and
 * the breaking overlay. Plant offsets use their own seed and keep moving.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class NoBlockRotationSeedMixin {
    @Inject(method = "getSeed", at = @At("HEAD"), cancellable = true)
    private void recte$world$uniformSeed(BlockPos pos, CallbackInfoReturnable<Long> cir) {
        if (EnabledModules.get(NoBlockRotation.class) != null) {
            cir.setReturnValue(NoBlockRotation.SEED);
        }
    }
}
