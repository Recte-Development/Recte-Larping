package cc.recte.fabric.mixin;

import net.minecraft.client.gui.render.TextureSetup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** GuiRenderer's recorded draws, a record only its own package can read. */
@Mixin(targets = "net.minecraft.client.gui.render.GuiRenderer$Draw")
public interface GuiRendererDrawAccessor {
    @Accessor("textureSetup")
    TextureSetup recte$textureSetup();
}
