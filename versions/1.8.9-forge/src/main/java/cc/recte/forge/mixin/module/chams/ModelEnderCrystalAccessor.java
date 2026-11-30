package cc.recte.forge.mixin.module.chams;

import net.minecraft.client.model.ModelEnderCrystal;
import net.minecraft.client.model.ModelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ModelEnderCrystal.class)
public interface ModelEnderCrystalAccessor {
    @Accessor("base")
    ModelRenderer recte$chams$base();

    @Accessor("glass")
    ModelRenderer recte$chams$glass();

    @Accessor("cube")
    ModelRenderer recte$chams$cube();
}
