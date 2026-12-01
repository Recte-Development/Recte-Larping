package cc.recte.forge.mixin.module.guiworld;

import cc.recte.forge.platform.ScreenHost;
import cc.recte.gui.UiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 3D Click UI: which common screen a host shows, to take the click GUI out of it. ScreenHost has no getter for
 * it yet; drop this accessor once it has one.
 */
@Mixin(value = ScreenHost.class, remap = false)
public interface ScreenHostAccessor {
    @Accessor("screen")
    UiScreen recte$guiworld$screen();
}
