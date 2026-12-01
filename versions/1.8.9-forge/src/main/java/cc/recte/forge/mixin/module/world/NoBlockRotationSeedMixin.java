package cc.recte.forge.mixin.module.world;

import cc.recte.module.impl.NoBlockRotation;
import cc.recte.module.impl.world.EnabledModules;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3i;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The random that picks a weighted block model variant, for terrain and for the breaking overlay. Only these calls
 * change: BlockModelRenderer offsets plants with the same position random, and they keep moving.
 */
@Mixin(BlockRendererDispatcher.class)
public abstract class NoBlockRotationSeedMixin {
    @Redirect(method = {"getModelFromBlockState", "getBakedModel"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/MathHelper;getPositionRandom(Lnet/minecraft/util/Vec3i;)J"))
    private long recte$world$variantSeed(Vec3i pos) {
        return EnabledModules.get(NoBlockRotation.class) != null ? NoBlockRotation.SEED : MathHelper.getPositionRandom(pos);
    }
}
