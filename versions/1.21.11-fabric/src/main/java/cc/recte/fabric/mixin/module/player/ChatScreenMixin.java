package cc.recte.fabric.mixin.module.player;

import cc.recte.fabric.platform.GuiGraphicsRenderer;
import cc.recte.module.impl.ViewModel;
import cc.recte.module.impl.player.ChatHandEditor;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ViewModel's hand editor in chat. The chat screen does not handle drags or releases itself; MouseHandlerMixin passes
 * those on.
 */
@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin extends Screen {
    @Shadow
    CommandSuggestions commandSuggestions;

    protected ChatScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("HEAD"))
    private void recte$player$openHandEditor(CallbackInfo ci) {
        // The chat in bed keeps vanilla's mouse handling, as in the reference.
        ViewModel.setChatOpen(((Object) this).getClass() == ChatScreen.class);
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void recte$player$closeHandEditor(CallbackInfo ci) {
        ViewModel.setChatOpen(false);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void recte$player$keepDraggedHand(MouseButtonEvent event, boolean doubleClick,
                                              CallbackInfoReturnable<Boolean> cir) {
        ChatHandEditor editor = ViewModel.chatEditor();
        if (editor == null) {
            return;
        }
        if (editor.isDragging()) {
            cir.setReturnValue(true);
        } else if (recte$player$overChat(event.x(), event.y())) {
            editor.clearSelection();
        }
    }

    /** Hands only get the clicks the chat leaves. */
    @Inject(method = "mouseClicked", at = @At("RETURN"), cancellable = true)
    private void recte$player$grabHand(MouseButtonEvent event, boolean doubleClick,
                                       CallbackInfoReturnable<Boolean> cir) {
        ChatHandEditor editor = ViewModel.chatEditor();
        if (editor == null || cir.getReturnValue()) {
            return;
        }
        if (!recte$player$overChat(event.x(), event.y())
                && editor.mouseClicked((float) event.x(), (float) event.y(), event.button())) {
            cir.setReturnValue(true);
        } else {
            editor.clearSelection();
        }
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void recte$player$resizeHand(double x, double y, double horizontal, double vertical,
                                         CallbackInfoReturnable<Boolean> cir) {
        ChatHandEditor editor = ViewModel.chatEditor();
        if (editor != null && !recte$player$overChat(x, y)
                && editor.mouseScrolled((float) x, (float) y, (float) vertical)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void recte$player$paintHandEditor(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                                              CallbackInfo ci) {
        ChatHandEditor editor = ViewModel.chatEditor();
        if (editor == null) {
            return;
        }
        // A stratum of its own, over the HUD and under the chat.
        graphics.nextStratum();
        GuiGraphicsRenderer renderer = new GuiGraphicsRenderer(graphics);
        editor.paint(renderer, mouseX, mouseY, recte$player$overChat(mouseX, mouseY));
        renderer.flush();
        graphics.nextStratum();
    }

    /** Over the input line, the open command suggestions or clickable chat text, which keep the mouse. */
    @Unique
    private boolean recte$player$overChat(double x, double y) {
        if (y >= height - 14) {
            return true;
        }
        CommandSuggestions.SuggestionsList suggestions =
                ((CommandSuggestionsAccessor) commandSuggestions).recte$player$suggestions();
        if (suggestions != null
                && ((SuggestionsListAccessor) suggestions).recte$player$rect().contains((int) x, (int) y)) {
            return true;
        }
        ActiveTextCollector.ClickableStyleFinder finder =
                new ActiveTextCollector.ClickableStyleFinder(font, (int) x, (int) y).includeInsertions(true);
        minecraft.gui.getChat().captureClickableText(finder, height, minecraft.gui.getGuiTicks(), true);
        return finder.result() != null;
    }
}
