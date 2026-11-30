package cc.recte.forge.mixin.module.world;

import cc.recte.module.impl.NoBlockRotation;
import cc.recte.module.impl.world.EnabledModules;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.client.ForgeHooksClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * The block-breaking overlay is a copy of the block's model that picks its weighted variant from the position's
 * random. With No Block Rotation on it is built at the origin instead: weighted models pick by bits 16 to 31 of the
 * random, which are zero both for the origin's random and for {@link NoBlockRotation#SEED}, so the cracks follow
 * the block's uniform variant.
 */
@Mixin(value = ForgeHooksClient.class, remap = false)
public abstract class NoBlockRotationDamageMixin {
    @ModifyArg(method = "getDamageModel", index = 3, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/model/SimpleBakedModel$Builder;<init>(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/client/renderer/block/model/IBakedModel;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;Lnet/minecraft/util/math/BlockPos;)V"))
    private static BlockPos recte$world$damageVariantPos(BlockPos pos) {
        return EnabledModules.get(NoBlockRotation.class) != null ? BlockPos.ORIGIN : pos;
    }
}
