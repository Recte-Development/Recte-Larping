package cc.recte.fabric.mixin.module.guiworld;

import cc.recte.fabric.platform.HostScreen;
import cc.recte.gui.UiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 3D Click UI: which common screen a host shows, to take the click GUI out of it. HostScreen has no getter for
 * it yet; drop this accessor once it has one.
 */
@Mixin(value = HostScreen.class, remap = false)
public interface HostScreenAccessor {
    @Accessor("ui")
    UiScreen recte$guiworld$ui();
}
