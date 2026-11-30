package cc.recte.forge.mixin.module.world;

import cc.recte.module.impl.NoBlockRotation;
import cc.recte.module.impl.world.EnabledModules;
import net.minecraft.client.renderer.block.model.SimpleBakedModel;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3i;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The breaking overlay picks the same model variant as the block it covers. */
@Mixin(SimpleBakedModel.Builder.class)
public abstract class NoBlockRotationOverlaySeedMixin {
    @Redirect(method = "<init>(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/client/renderer/block/model/IBakedModel;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;Lnet/minecraft/util/math/BlockPos;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/util/math/MathHelper;getPositionRandom(Lnet/minecraft/util/math/Vec3i;)J"))
    private long recte$variantSeed(Vec3i pos) {
        return EnabledModules.get(NoBlockRotation.class) != null ? NoBlockRotation.SEED : MathHelper.getPositionRandom(pos);
    }
}
