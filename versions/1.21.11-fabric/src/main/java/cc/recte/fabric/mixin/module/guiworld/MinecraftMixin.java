package cc.recte.fabric.mixin.module.guiworld;

import cc.recte.fabric.platform.HostScreen;
import cc.recte.gui.UiScreen;
import cc.recte.gui.click.ClickGuiScreen;
import cc.recte.module.impl.WorldMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 3D Click UI: the click GUI opening in a world with no screen up goes onto a world panel instead, and opening it
 * again while the panel is up closes the panel.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Shadow
    public @Nullable ClientLevel level;
    @Shadow
    public @Nullable Screen screen;

    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void recte$guiworld$claimClickGui(@Nullable Screen opening, CallbackInfo ci) {
        WorldMenu menu = WorldMenu.active();
        if (menu == null || level == null || screen != null || !(opening instanceof HostScreen)) {
            return;
        }
        UiScreen shown = ((HostScreenAccessor) opening).recte$guiworld$ui();
        if (shown instanceof ClickGuiScreen && menu.claim(shown)) {
            ci.cancel();
        }
    }
}
