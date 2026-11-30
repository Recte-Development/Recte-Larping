package cc.recte.fabric.mixin.module.terrain;

import cc.recte.fabric.terrain.ChunkTagging;
import cc.recte.module.impl.terrain.TerrainMaterials;
import com.mojang.blaze3d.vertex.BufferBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Writes the current block's material tag into the alpha byte of each vertex the section compiler adds. */
@Mixin(BufferBuilder.class)
public abstract class VertexTagMixin {
    @ModifyVariable(method = "addVertex(FFFIFFIIFFF)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int recte$terrain$tagVertex(int color, float x, float y, float z) {
        if (!TerrainMaterials.tagsSnow() && !TerrainMaterials.tagsFoliage()) {
            return color;
        }
        return ChunkTagging.tagger().tag(color, x, y, z);
    }
}
