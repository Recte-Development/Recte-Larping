package cc.recte.fabric.mixin.module.guiworld;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 3D UI fits a container it has not seen drawn yet by its own box. */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
    @Accessor("leftPos")
    int recte$guiworld$left();

    @Accessor("topPos")
    int recte$guiworld$top();

    @Accessor("imageWidth")
    int recte$guiworld$imageWidth();

    @Accessor("imageHeight")
    int recte$guiworld$imageHeight();
}
