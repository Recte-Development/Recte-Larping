package cc.recte.forge.mixin.module.guiworld;

import net.minecraft.client.gui.inventory.GuiContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 3D UI fits a container by its own box. */
@Mixin(GuiContainer.class)
public interface GuiContainerAccessor {
    @Accessor("guiLeft")
    int recte$guiworld$left();

    @Accessor("guiTop")
    int recte$guiworld$top();

    @Accessor("xSize")
    int recte$guiworld$xSize();

    @Accessor("ySize")
    int recte$guiworld$ySize();
}
