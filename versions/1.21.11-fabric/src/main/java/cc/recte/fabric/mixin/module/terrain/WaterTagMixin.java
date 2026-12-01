package cc.recte.fabric.mixin.module.terrain;

import cc.recte.fabric.terrain.ChunkTagging;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.LiquidBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Writes the water codes of Realistic Water into the alpha of fluid vertices while a section is meshed. */
@Mixin(LiquidBlockRenderer.class)
public abstract class WaterTagMixin {
    @WrapMethod(method = "tesselate")
    private void recte$terrain$tagWater(BlockAndTintGetter level, BlockPos pos, VertexConsumer consumer,
                                        BlockState state, FluidState fluid, Operation<Void> original) {
        if (!ChunkTagging.prepareFluid(level, pos, fluid)) {
            original.call(level, pos, consumer, state, fluid);
            return;
        }
        try {
            original.call(level, pos, consumer, state, fluid);
        } finally {
            ChunkTagging.clearFluid();
        }
    }

    @ModifyArg(method = "vertex", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;setColor(FFFF)Lcom/mojang/blaze3d/vertex/VertexConsumer;"),
            index = 3)
    private float recte$terrain$waterAlpha(float alpha) {
        return ChunkTagging.waterAlpha(alpha);
    }
}
