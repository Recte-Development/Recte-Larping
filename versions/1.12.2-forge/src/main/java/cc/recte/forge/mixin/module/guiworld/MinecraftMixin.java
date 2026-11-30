package cc.recte.forge.mixin.module.guiworld;

import cc.recte.Recte;
import cc.recte.forge.platform.ScreenHost;
import cc.recte.gui.UiScreen;
import cc.recte.gui.click.ClickGuiScreen;
import cc.recte.module.impl.WorldMenu;
import cc.recte.platform.Keys;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraftforge.client.ForgeHooksClient;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 3D Click UI: the click GUI opening in a world with no screen up goes onto a world panel instead, and opening it
 * again closes the panel. In the world, the panel takes the clicks and scrolling aimed at it and the keys its GUI
 * takes while typing, before Forge's events and vanilla see them.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Shadow
    public GuiScreen currentScreen;
    @Shadow
    public WorldClient world;

    @Inject(method = "displayGuiScreen", at = @At("HEAD"), cancellable = true)
    private void recte$guiworld$claimClickGui(GuiScreen opening, CallbackInfo ci) {
        WorldMenu menu = WorldMenu.active();
        if (menu == null || world == null || currentScreen != null || !(opening instanceof ScreenHost)) {
            return;
        }
        UiScreen shown = ((ScreenHostAccessor) opening).recte$guiworld$screen();
        if (shown instanceof ClickGuiScreen && menu.claim(shown)) {
            ci.cancel();
        }
    }

    /** A mouse event the panel takes counts as one Forge's listeners cancelled, which vanilla then skips. */
    @Redirect(method = "runTickMouse", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/client/ForgeHooksClient;postMouseEvent()Z"))
    private boolean recte$guiworld$panelMouse() {
        WorldMenu menu = WorldMenu.active();
        if (menu != null && currentScreen == null) {
            int button = Mouse.getEventButton();
            int wheel = Mouse.getEventDWheel();
            // LWJGL 2 reports 120 per notch on every platform, as Windows does.
            boolean taken = button >= 0 ? menu.mouseButton(button, Mouse.getEventButtonState())
                    : wheel != 0 && menu.scroll(wheel / 120.0);
            if (taken) {
                return true;
            }
        }
        return ForgeHooksClient.postMouseEvent();
    }

    /** Key events the panel's GUI takes are skipped, so the game neither moves nor runs keybinds on them. */
    @Redirect(method = "runTickKeyboard", at = @At(value = "INVOKE", target = "Lorg/lwjgl/input/Keyboard;next()Z",
            remap = false))
    private boolean recte$guiworld$panelKeys() {
        while (Keyboard.next()) {
            if (!recte$guiworld$takenByPanel()) {
                return true;
            }
        }
        return false;
    }

    @Unique
    private boolean recte$guiworld$takenByPanel() {
        WorldMenu menu = WorldMenu.active();
        if (menu == null || currentScreen != null || !Keyboard.getEventKeyState()) {
            return false;
        }
        int code = Keyboard.getEventKey();
        char character = Keyboard.getEventCharacter();
        boolean printable = character >= ' ' && character != 127;
        // LWJGL 2 sends characters it has no key for, such as accented letters, with key 0.
        if (code == Keyboard.KEY_NONE) {
            return printable && menu.charTyped(character);
        }
        int key = Keys.fromLwjgl2(code);
        if (key == Keys.NONE || !menu.keyPressed(key, Recte.platform().clickGuiKey())) {
            return false;
        }
        if (printable) {
            menu.charTyped(character);
        }
        return true;
    }
}
