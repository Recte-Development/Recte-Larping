package cc.recte.fabric.mixin.module.cosmetic;

import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(ModelPart.class)
public interface ModelPartAccessor {
    /** Mutable for baked parts. */
    @Accessor("children")
    Map<String, ModelPart> recte$cosmetics$children();
}
