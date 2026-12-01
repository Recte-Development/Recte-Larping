package cc.recte.forge.mixin.module.terrain;

import cc.recte.forge.terrain.TerrainRenderer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Block changes of the client world, from the server and from the player's own predicted edits, for the water
 * Volumetric turns into droplets.
 */
@Mixin(World.class)
public abstract class VolumetricBlockMixin {
    @Inject(method = "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;I)Z",
            at = @At("HEAD"))
    private void recte$terrain$blockChanged(BlockPos pos, IBlockState state, int flags,
                                            CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof WorldClient) {
            WorldClient world = (WorldClient) (Object) this;
            IBlockState before = world.getBlockState(pos);
            if (before != state) {
                TerrainRenderer.onBlockChanged(world, pos, before, state);
            }
        }
    }
}
