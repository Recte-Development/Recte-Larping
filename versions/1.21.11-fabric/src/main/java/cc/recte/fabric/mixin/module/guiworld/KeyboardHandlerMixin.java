package cc.recte.fabric.mixin.module.guiworld;

import cc.recte.Recte;
import cc.recte.module.impl.WorldMenu;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 3D Click UI: in the world, keys go to the panel's GUI first while it takes typing. The priority puts this ahead
 * of Recte's own key hook, so typing toggles no module bound to the key.
 */
@Mixin(value = KeyboardHandler.class, priority = 900)
public abstract class KeyboardHandlerMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void recte$guiworld$panelKey(long window, int action, KeyEvent event, CallbackInfo ci) {
        WorldMenu menu = WorldMenu.active();
        if (menu == null || action == InputConstants.RELEASE || window != minecraft.getWindow().handle()
                || minecraft.screen != null || minecraft.getOverlay() != null) {
            return;
        }
        if (menu.keyPressed(event.key(), Recte.platform().clickGuiKey())) {
            ci.cancel();
        }
    }

    @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void recte$guiworld$panelCharacter(long window, CharacterEvent event, CallbackInfo ci) {
        WorldMenu menu = WorldMenu.active();
        if (menu == null || window != minecraft.getWindow().handle() || minecraft.screen != null) {
            return;
        }
        boolean typed = false;
        for (char character : Character.toChars(event.codepoint())) {
            typed |= menu.charTyped(character);
        }
        if (typed) {
            ci.cancel();
        }
    }
}
