package cc.recte.forge.mixin.module.cosmetic;

import net.minecraft.client.model.ModelDragon;
import net.minecraft.client.model.ModelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ModelDragon.class)
public interface ModelDragonAccessor {
    /** The right wing, with the wing tip as its only child. */
    @Accessor("wing")
    ModelRenderer recte$cosmetics$wing();
}
