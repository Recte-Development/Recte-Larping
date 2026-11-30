package cc.recte.forge.mixin.module.player;

import cc.recte.Recte;
import cc.recte.forge.platform.ForgePlatform;
import cc.recte.forge.platform.GuiRenderer;
import cc.recte.module.impl.ViewModel;
import cc.recte.module.impl.player.ChatHandEditor;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.IChatComponent;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** ViewModel's hand editor in chat. GuiScreenMixin passes on the drags and releases that GuiChat inherits. */
@Mixin(GuiChat.class)
public abstract class GuiChatMixin extends GuiScreen {
    @Inject(method = "initGui", at = @At("HEAD"))
    private void recte$player$openHandEditor(CallbackInfo ci) {
        // The chat in bed keeps vanilla's mouse handling, as in the reference.
        ViewModel.setChatOpen(((Object) this).getClass() == GuiChat.class);
    }

    @Inject(method = "onGuiClosed", at = @At("HEAD"))
    private void recte$player$closeHandEditor(CallbackInfo ci) {
        ViewModel.setChatOpen(false);
    }

    /** A dragged hand keeps every click; otherwise hands only get the clicks the chat leaves. */
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void recte$player$grabHand(int mouseX, int mouseY, int mouseButton, CallbackInfo ci) {
        ChatHandEditor editor = ViewModel.chatEditor();
        if (editor == null) {
            return;
        }
        if (editor.isDragging()
                || !recte$player$overChat(mouseY) && editor.mouseClicked(mouseX, mouseY, mouseButton)) {
            ci.cancel();
        } else {
            editor.clearSelection();
        }
    }

    @Inject(method = "handleMouseInput", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiNewChat;scroll(I)V"), cancellable = true)
    private void recte$player$resizeHand(CallbackInfo ci) {
        ChatHandEditor editor = ViewModel.chatEditor();
        if (editor == null) {
            return;
        }
        int x = Mouse.getEventX() * width / mc.displayWidth;
        int y = height - Mouse.getEventY() * height / mc.displayHeight - 1;
        // LWJGL 2 reports 120 per wheel notch, and an event can carry several or part of one.
        if (!recte$player$overChat(y) && editor.mouseScrolled(x, y, Mouse.getEventDWheel() / 120f)) {
            ci.cancel();
        }
    }

    @Inject(method = "drawScreen", at = @At("HEAD"))
    private void recte$player$paintHandEditor(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        ChatHandEditor editor = ViewModel.chatEditor();
        if (editor == null) {
            return;
        }
        GuiRenderer renderer = ((ForgePlatform) Recte.platform()).renderer();
        renderer.beginFrame(new ScaledResolution(mc).getScaleFactor());
        try {
            editor.paint(renderer, mouseX, mouseY, recte$player$overChat(mouseY));
        } finally {
            renderer.endFrame();
        }
    }

    /** Over the input line or clickable chat text, which keep the mouse. */
    @Unique
    private boolean recte$player$overChat(int mouseY) {
        if (mouseY >= height - 14) {
            return true;
        }
        IChatComponent component = mc.ingameGUI.getChatGUI().getChatComponent(Mouse.getX(), Mouse.getY());
        if (component == null) {
            return false;
        }
        ChatStyle style = component.getChatStyle();
        return style.getChatClickEvent() != null || style.getInsertion() != null;
    }
}
