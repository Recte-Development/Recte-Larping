package cc.recte.forge.mixin.module.world;

import cc.recte.module.impl.NoBlockRotation;
import cc.recte.module.impl.world.EnabledModules;
import net.minecraft.client.renderer.BlockModelRenderer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3i;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The random a block model picks its weighted variant with when a chunk is meshed. Plant offsets come from
 * Block.getOffset's own random and keep moving.
 */
@Mixin(BlockModelRenderer.class)
public abstract class NoBlockRotationSeedMixin {
    @Redirect(method = "renderModel(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/renderer/block/model/IBakedModel;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/client/renderer/BufferBuilder;Z)Z",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/util/math/MathHelper;getPositionRandom(Lnet/minecraft/util/math/Vec3i;)J"))
    private long recte$world$variantSeed(Vec3i pos) {
        return EnabledModules.get(NoBlockRotation.class) != null ? NoBlockRotation.SEED : MathHelper.getPositionRandom(pos);
    }
}
