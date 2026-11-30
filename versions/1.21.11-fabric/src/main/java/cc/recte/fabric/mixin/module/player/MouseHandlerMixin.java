package cc.recte.fabric.mixin.module.player;

import cc.recte.module.impl.ViewModel;
import cc.recte.module.impl.player.ChatHandEditor;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Drags and releases for ViewModel's hand editor, which the chat screen inherits rather than declares. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @WrapOperation(method = "handleAccumulatedMovement", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;mouseDragged(Lnet/minecraft/client/input/MouseButtonEvent;DD)Z"))
    private boolean recte$player$dragHand(Screen screen, MouseButtonEvent event, double dragX, double dragY,
                                          Operation<Boolean> original) {
        ChatHandEditor editor = ViewModel.chatEditor();
        return editor != null && editor.mouseDragged((float) event.x(), (float) event.y(), event.button())
                || original.call(screen, event, dragX, dragY);
    }

    @WrapOperation(method = "onButton", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;mouseReleased(Lnet/minecraft/client/input/MouseButtonEvent;)Z"))
    private boolean recte$player$releaseHand(Screen screen, MouseButtonEvent event, Operation<Boolean> original) {
        ChatHandEditor editor = ViewModel.chatEditor();
        return editor != null && editor.mouseReleased(event.button()) || original.call(screen, event);
    }
}
