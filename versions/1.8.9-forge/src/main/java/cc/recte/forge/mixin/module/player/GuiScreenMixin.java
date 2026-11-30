package cc.recte.forge.mixin.module.player;

import cc.recte.module.impl.ViewModel;
import cc.recte.module.impl.player.ChatHandEditor;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Drags and releases for ViewModel's hand editor, which GuiChat inherits from here. */
@Mixin(GuiScreen.class)
public abstract class GuiScreenMixin {
    @Inject(method = "mouseClickMove", at = @At("HEAD"), cancellable = true)
    private void recte$player$dragHand(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick,
                                       CallbackInfo ci) {
        ChatHandEditor editor = ViewModel.chatEditor();
        if (editor != null && editor.mouseDragged(mouseX, mouseY, clickedMouseButton)) {
            ci.cancel();
        }
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void recte$player$releaseHand(int mouseX, int mouseY, int state, CallbackInfo ci) {
        ChatHandEditor editor = ViewModel.chatEditor();
        if (editor != null && editor.mouseReleased(state)) {
            ci.cancel();
        }
    }
}
