package cc.recte.forge.mixin.module.cosmetic;

import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(RendererLivingEntity.class)
public interface RendererLivingEntityAccessor {
    @Accessor("layerRenderers")
    List<LayerRenderer<?>> recte$cosmetics$layers();
}
