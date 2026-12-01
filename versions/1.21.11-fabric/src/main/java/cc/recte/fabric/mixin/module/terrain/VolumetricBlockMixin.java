package cc.recte.fabric.mixin.module.terrain;

import cc.recte.fabric.terrain.TerrainRenderer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Block changes the client sees, for the water Volumetric turns into droplets. */
@Mixin(ClientLevel.class)
public abstract class VolumetricBlockMixin {
    @Inject(method = "sendBlockUpdated", at = @At("HEAD"))
    private void recte$terrain$blockChanged(BlockPos pos, BlockState before, BlockState after, int flags,
                                            CallbackInfo ci) {
        if (before != after) {
            TerrainRenderer.onBlockChanged(pos, before, after);
        }
    }
}
