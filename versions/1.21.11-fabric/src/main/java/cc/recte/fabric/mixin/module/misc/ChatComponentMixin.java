package cc.recte.fabric.mixin.module.misc;

import cc.recte.fabric.misc.ChatRendering;
import cc.recte.fabric.platform.GuiGraphicsRenderer;
import cc.recte.module.impl.CustomChat;
import cc.recte.module.impl.misc.ChatFrame;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.function.Consumer;

/** Custom Chat: stacking, history, restyled layout and backgrounds, and wrapping the history again. */
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
    private static final String DRAW = "render(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IIZ)V";
    private static final String RENDER = "render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;IIIZZ)V";

    // The line background lambda is static, so the frame it reports to is too; there is one chat.
    @Unique
    private static ChatFrame recte$misc$frame;
    @Unique
    private static boolean recte$misc$messageStarts;

    @Shadow
    @Final
    Minecraft minecraft;
    @Shadow
    @Final
    private List<GuiMessage> allMessages;
    @Shadow
    @Final
    private List<GuiMessage.Line> trimmedMessages;
    @Shadow
    private int chatScrollbarPos;
    @Shadow
    private boolean newMessageSinceScroll;
    @Unique
    private int recte$misc$layoutVersion;

    @Shadow
    private void refreshTrimmedMessages() {
        throw new AssertionError();
    }

    @Shadow
    public abstract int getLinesPerPage();

    @Shadow
    private double getScale() {
        throw new AssertionError();
    }

    @ModifyArg(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/ChatComponent;addMessageToDisplayQueue(Lnet/minecraft/client/GuiMessage;)V"))
    private GuiMessage recte$misc$stackRepeat(GuiMessage message) {
        CustomChat chat = CustomChat.active();
        if (chat == null) {
            return message;
        }
        String text = message.content().getString();
        int repeat = chat.findRepeat(allMessages, text, other -> ((GuiMessage) other).content().getString());
        GuiMessage replaced = null;
        if (repeat >= 0) {
            replaced = allMessages.remove(repeat);
            recte$misc$removeLines(repeat);
        }
        chat.remember(message, chat.arrive(text, replaced));
        return message;
    }

    /**
     * Removes the wrapped lines of the message at that index of allMessages. Lines are newest first, and each
     * message's lines start with its last one, the one marked as the end of its entry.
     */
    @Unique
    private void recte$misc$removeLines(int messageIndex) {
        int entry = -1;
        int start = -1;
        int end = trimmedMessages.size();
        for (int i = 0; i < trimmedMessages.size(); i++) {
            if (trimmedMessages.get(i).endOfEntry()) {
                entry++;
                if (entry == messageIndex) {
                    start = i;
                } else if (entry == messageIndex + 1) {
                    end = i;
                    break;
                }
            }
        }
        if (start >= 0) {
            trimmedMessages.subList(start, end).clear();
        }
    }

    @ModifyConstant(method = {"addMessageToDisplayQueue", "addMessageToQueue"}, constant = @Constant(intValue = 100))
    private int recte$misc$historyLimit(int vanilla) {
        CustomChat chat = CustomChat.active();
        return chat == null ? vanilla : chat.historyLimit(vanilla);
    }

    @Inject(method = "getWidth()I", at = @At("RETURN"), cancellable = true)
    private void recte$misc$width(CallbackInfoReturnable<Integer> cir) {
        CustomChat chat = CustomChat.active();
        if (chat != null) {
            cir.setReturnValue(chat.width(cir.getReturnValueI()));
        }
    }

    @ModifyExpressionValue(method = "getLineHeight",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"))
    private Object recte$misc$lineHeightSpacing(Object spacing) {
        return recte$misc$lineSpacing(spacing);
    }

    // The third option the draw reads, after Chat Text Opacity and Text Background Opacity.
    @ModifyExpressionValue(method = DRAW,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;", ordinal = 2))
    private Object recte$misc$drawSpacing(Object spacing) {
        return recte$misc$lineSpacing(spacing);
    }

    @Unique
    private static Object recte$misc$lineSpacing(Object spacing) {
        CustomChat chat = CustomChat.active();
        return chat == null ? spacing : (Object) chat.lineSpacing((Double) spacing);
    }

    @Inject(method = RENDER, at = @At("HEAD"))
    private void recte$misc$captureGraphics(GuiGraphics graphics, Font font, int tick, int mouseX, int mouseY,
                                            boolean focused, boolean insertions, CallbackInfo ci) {
        ChatRendering.beginDraw(graphics);
    }

    @Inject(method = RENDER, at = @At("RETURN"))
    private void recte$misc$releaseGraphics(GuiGraphics graphics, Font font, int tick, int mouseX, int mouseY,
                                            boolean focused, boolean insertions, CallbackInfo ci) {
        ChatRendering.endDraw();
    }

    @Inject(method = DRAW, at = @At("HEAD"))
    private void recte$misc$beginFrame(ChatComponent.ChatGraphicsAccess access, int guiHeight, int tick,
                                       boolean focused, CallbackInfo ci) {
        CustomChat chat = CustomChat.active();
        recte$misc$frame = null;
        if (chat != null) {
            float unitsPerGuiPixel = (float) (1 / (getScale() * chat.textScale()));
            recte$misc$frame = chat.frame(unitsPerGuiPixel, minecraft.getWindow().getGuiScale() / unitsPerGuiPixel);
            recte$misc$messageStarts = true;
        }
    }

    /** Moves and scales the restyled chat around its bottom left corner, for drawing and for clicks alike. */
    @ModifyArg(method = DRAW, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;updatePose(Ljava/util/function/Consumer;)V"))
    private Consumer<Matrix3x2f> recte$misc$layout(Consumer<Matrix3x2f> vanilla) {
        CustomChat chat = CustomChat.active();
        if (chat == null || !chat.restyles()) {
            return vanilla;
        }
        float scale = (float) getScale();
        float bottom = Mth.floor((minecraft.getWindow().getGuiScaledHeight() - 40) / scale);
        float right = chat.offsetX() / scale;
        float up = chat.offsetY() / scale;
        float textScale = chat.textScale();
        return pose -> {
            vanilla.accept(pose);
            pose.translate(right, -up).translate(0, bottom).scale(textScale).translate(0, -bottom);
        };
    }

    @WrapOperation(method = "method_75802", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;fill(IIIII)V"))
    private static void recte$misc$lineBackground(ChatComponent.ChatGraphicsAccess access, int x0, int y0, int x1,
                                                  int y1, int color, Operation<Void> original,
                                                  @Local(argsOnly = true) GuiMessage.Line line,
                                                  @Local(argsOnly = true, ordinal = 1) float fade) {
        ChatFrame frame = recte$misc$frame;
        if (frame == null) {
            original.call(access, x0, y0, x1, y1, color);
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        float age = minecraft.gui.getGuiTicks() - line.addedTime()
                + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        // Text starts at 0 and the background at -4, so a bubble keeps 4 units on both sides.
        float bubbleRight = (CustomChat.active().drawsInter() ? ChatRendering.width(line.content())
                : minecraft.font.width(line.content())) + 4;
        frame.line(x0, y0, x1, y1, bubbleRight, fade, age, recte$misc$messageStarts);
        // Lines come top to bottom, and a message's last line is the one marked as the end of its entry.
        recte$misc$messageStarts = line.endOfEntry();
    }

    @Inject(method = DRAW, at = @At(value = "NEW", target = "Lnet/minecraft/client/gui/components/ChatComponent$1;"))
    private void recte$misc$paintBackgrounds(ChatComponent.ChatGraphicsAccess access, int guiHeight, int tick,
                                             boolean focused, CallbackInfo ci) {
        GuiGraphicsRenderer renderer = recte$misc$frame == null ? null : ChatRendering.renderer();
        if (renderer != null) {
            recte$misc$frame.paint(renderer);
            // Before the text, which vanilla submits as elements of its own.
            renderer.flush();
        }
    }

    @Inject(method = DRAW, at = @At("RETURN"))
    private void recte$misc$endFrame(ChatComponent.ChatGraphicsAccess access, int guiHeight, int tick,
                                     boolean focused, CallbackInfo ci) {
        if (recte$misc$frame != null && ChatRendering.drawing()) {
            recte$misc$frame.finish();
        }
        recte$misc$frame = null;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void recte$misc$rewrapWhenStale(CallbackInfo ci) {
        // Also runs once after the module is turned off, to take its decorations away again.
        int version = CustomChat.layoutVersion();
        if (version == recte$misc$layoutVersion) {
            return;
        }
        recte$misc$layoutVersion = version;
        int scroll = chatScrollbarPos;
        boolean scrolledPastNew = newMessageSinceScroll;
        refreshTrimmedMessages();
        chatScrollbarPos = Math.max(0, Math.min(scroll, trimmedMessages.size() - getLinesPerPage()));
        newMessageSinceScroll = scrolledPastNew;
    }
}
