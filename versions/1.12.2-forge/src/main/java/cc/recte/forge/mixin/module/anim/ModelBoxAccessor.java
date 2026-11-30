package cc.recte.forge.mixin.module.anim;

import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.TexturedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ModelBox.class)
public interface ModelBoxAccessor {
    /** The six faces, in vanilla's order: +x, -x, -y, +y, -z, +z. */
    @Accessor("quadList")
    TexturedQuad[] recte$anim$quads();
}
