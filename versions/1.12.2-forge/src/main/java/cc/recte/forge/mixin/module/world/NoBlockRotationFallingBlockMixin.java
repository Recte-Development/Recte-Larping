package cc.recte.forge.mixin.module.world;

import cc.recte.module.impl.NoBlockRotation;
import cc.recte.module.impl.world.EnabledModules;
import net.minecraft.client.renderer.entity.RenderFallingBlock;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3i;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Falling blocks keep the variant they will land with. */
@Mixin(RenderFallingBlock.class)
public abstract class NoBlockRotationFallingBlockMixin {
    @Redirect(method = "doRender(Lnet/minecraft/entity/item/EntityFallingBlock;DDDFF)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/util/math/MathHelper;getPositionRandom(Lnet/minecraft/util/math/Vec3i;)J"))
    private long recte$world$variantSeed(Vec3i pos) {
        return EnabledModules.get(NoBlockRotation.class) != null ? NoBlockRotation.SEED : MathHelper.getPositionRandom(pos);
    }
}
