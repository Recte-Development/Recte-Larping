package cc.recte.forge.mixin.module.misc;

import cc.recte.module.impl.CustomChat;
import cc.recte.module.impl.misc.ChatEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import org.spongepowered.asm.lib.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Custom Chat: stacking, decorations, history, the restyled layout and entry animations. The restyled
 * layout is a transform around the chat's bottom left corner; the mouse coordinates of the hit test go through the
 * same layout, so links and hover text still line up.
 */
@Mixin(GuiNewChat.class)
public abstract class GuiNewChatMixin {
    // What vanilla subtracts from the mouse position before its hit test, in GUI pixels.
    private static final int HIT_TEST_LEFT = 3;
    private static final int HIT_TEST_BOTTOM = 27;

    @Shadow
    @Final
    private Minecraft mc;
    @Shadow
    @Final
    private List<ChatLine> chatLines;
    @Shadow
    @Final
    private List<ChatLine> drawnChatLines;
    @Shadow
    private int scrollPos;
    @Shadow
    private boolean isScrolled;
    @Unique
    private int recte$misc$layoutVersion;
    // The message setChatLine is wrapping, while it runs.
    @Unique
    private ChatEntry recte$misc$wrapping;
    @Unique
    private boolean recte$misc$rewrapAfterStacking;
    // What the current drawChat's text needs.
    @Unique
    private boolean recte$misc$animating;
    @Unique
    private ChatLine recte$misc$drawnLine;
    @Unique
    private int recte$misc$tick;
    @Unique
    private float recte$misc$partialTicks;

    @Shadow
    public abstract void refreshChat();

    @Shadow
    public abstract int getLineCount();

    @Shadow
    public abstract boolean getChatOpen();

    @Shadow
    public abstract int getChatWidth();

    @Shadow
    public abstract float getChatScale();

    @Inject(method = "setChatLine", at = @At("HEAD"))
    private void recte$misc$stackRepeat(IChatComponent component, int id, int tick, boolean rewrapping, CallbackInfo ci) {
        CustomChat chat = CustomChat.active();
        if (chat == null || rewrapping) {
            return;
        }
        String text = component.getUnformattedText();
        int repeat = chat.findRepeat(chatLines, text,
                message -> ((ChatLine) message).getChatComponent().getUnformattedText());
        ChatLine replaced = null;
        if (repeat >= 0) {
            replaced = chatLines.remove(repeat);
            ChatEntry entry = chat.entry(replaced);
            if (entry == null) {
                // Its lines are not linked to it, so the whole history is wrapped again instead.
                recte$misc$rewrapAfterStacking = true;
            } else {
                drawnChatLines.removeIf(line -> chat.entry(line) == entry);
            }
        }
        recte$misc$wrapping = chat.arrive(text, replaced);
    }

    @Redirect(method = "refreshChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/ChatLine;getChatComponent()Lnet/minecraft/util/IChatComponent;"))
    private IChatComponent recte$misc$rewrapMessage(ChatLine message) {
        CustomChat chat = CustomChat.active();
        if (chat != null) {
            ChatEntry entry = chat.entry(message);
            if (entry == null) {
                entry = ChatEntry.withoutTime(message.getChatComponent().getUnformattedText());
                chat.remember(message, entry);
            }
            recte$misc$wrapping = entry;
        }
        return message.getChatComponent();
    }

    @ModifyArg(method = "setChatLine", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiUtilRenderComponents;splitText(Lnet/minecraft/util/IChatComponent;ILnet/minecraft/client/gui/FontRenderer;ZZ)Ljava/util/List;"),
            index = 0)
    private IChatComponent recte$misc$decorate(IChatComponent component) {
        CustomChat chat = CustomChat.active();
        if (chat == null || recte$misc$wrapping == null) {
            return component;
        }
        String time = chat.timestamp(recte$misc$wrapping);
        String repeats = CustomChat.repeatSuffix(recte$misc$wrapping);
        if (time == null && repeats == null) {
            return component;
        }
        // The nearest of the 16 chat colors to the theme's secondary text and accent.
        IChatComponent decorated = new ChatComponentText("");
        if (time != null) {
            decorated.appendSibling(recte$misc$colored(time, EnumChatFormatting.GRAY));
        }
        decorated.appendSibling(component.createCopy());
        if (repeats != null) {
            decorated.appendSibling(recte$misc$colored(repeats, EnumChatFormatting.WHITE));
        }
        return decorated;
    }

    @Unique
    private static IChatComponent recte$misc$colored(String text, EnumChatFormatting color) {
        ChatComponentText component = new ChatComponentText(text);
        component.getChatStyle().setColor(color);
        return component;
    }

    @Inject(method = "setChatLine", at = @At(value = "INVOKE", target = "Ljava/util/List;add(ILjava/lang/Object;)V",
            ordinal = 0, shift = At.Shift.AFTER))
    private void recte$misc$linkWrappedLine(IChatComponent component, int id, int tick, boolean rewrapping,
                                            CallbackInfo ci) {
        recte$misc$link(drawnChatLines.get(0));
    }

    @Inject(method = "setChatLine", at = @At(value = "INVOKE", target = "Ljava/util/List;add(ILjava/lang/Object;)V",
            ordinal = 1, shift = At.Shift.AFTER))
    private void recte$misc$linkMessage(IChatComponent component, int id, int tick, boolean rewrapping, CallbackInfo ci) {
        recte$misc$link(chatLines.get(0));
    }

    @Unique
    private void recte$misc$link(ChatLine line) {
        CustomChat chat = CustomChat.active();
        if (chat != null && recte$misc$wrapping != null) {
            chat.remember(line, recte$misc$wrapping);
        }
    }

    @Inject(method = "setChatLine", at = @At("RETURN"))
    private void recte$misc$endWrapping(IChatComponent component, int id, int tick, boolean rewrapping, CallbackInfo ci) {
        recte$misc$wrapping = null;
        if (recte$misc$rewrapAfterStacking) {
            recte$misc$rewrapAfterStacking = false;
            recte$misc$rewrap();
        }
    }

    @ModifyConstant(method = "setChatLine", constant = @Constant(intValue = 100))
    private int recte$misc$historyLimit(int vanilla) {
        CustomChat chat = CustomChat.active();
        return chat == null ? vanilla : chat.historyLimit(vanilla);
    }

    @Inject(method = "getChatWidth", at = @At("RETURN"), cancellable = true)
    private void recte$misc$width(CallbackInfoReturnable<Integer> cir) {
        CustomChat chat = CustomChat.active();
        if (chat != null) {
            cir.setReturnValue(chat.width(cir.getReturnValue()));
        }
    }

    @ModifyConstant(method = {"drawChat", "getLineCount"}, constant = @Constant(intValue = 9))
    private int recte$misc$linePitch(int vanilla) {
        CustomChat chat = CustomChat.active();
        return chat == null ? vanilla : CustomChat.linePitch(chat.lineSpacing(0));
    }

    @ModifyConstant(method = "drawChat", constant = @Constant(intValue = 8))
    private int recte$misc$textOffset(int vanilla) {
        CustomChat chat = CustomChat.active();
        return chat == null ? vanilla : CustomChat.textOffset(chat.lineSpacing(0));
    }

    // The scroll bar and the hit test measure lines by the font's height.
    @Redirect(method = {"drawChat", "getChatComponent"}, at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/gui/FontRenderer;FONT_HEIGHT:I", opcode = Opcodes.GETFIELD))
    private int recte$misc$lineHeight(FontRenderer font) {
        CustomChat chat = CustomChat.active();
        return chat == null ? font.FONT_HEIGHT : CustomChat.linePitch(chat.lineSpacing(0));
    }

    @ModifyVariable(method = "getChatComponent", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int recte$misc$hitTestX(int mouseX) {
        CustomChat chat = CustomChat.active();
        return chat == null || !chat.restyles() ? mouseX
                : recte$misc$throughLayout(mouseX, HIT_TEST_LEFT, chat.offsetX(), chat.textScale());
    }

    @ModifyVariable(method = "getChatComponent", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int recte$misc$hitTestY(int mouseY) {
        CustomChat chat = CustomChat.active();
        return chat == null || !chat.restyles() ? mouseY
                : recte$misc$throughLayout(mouseY, HIT_TEST_BOTTOM, chat.offsetY(), chat.textScale());
    }

    /**
     * The raw mouse coordinate whose position in vanilla's layout is where the raw coordinate falls in the
     * restyled one. Vanilla divides by the GUI scale and subtracts its margin, both in whole pixels.
     */
    @Unique
    private int recte$misc$throughLayout(int raw, int margin, float offset, float textScale) {
        int guiScale = new ScaledResolution(mc).getScaleFactor();
        int fromChat = raw / guiScale - margin;
        return ((int) Math.floor((fromChat - offset) / textScale) + margin) * guiScale;
    }

    @Inject(method = "drawChat", at = @At("HEAD"))
    private void recte$misc$rewrapWhenStale(int tick, CallbackInfo ci) {
        // Also runs once after the module is turned off, to take its decorations away again.
        int version = CustomChat.layoutVersion();
        if (version != recte$misc$layoutVersion) {
            recte$misc$layoutVersion = version;
            recte$misc$rewrap();
        }
    }

    @Unique
    private void recte$misc$rewrap() {
        int scroll = scrollPos;
        boolean scrolled = isScrolled;
        refreshChat();
        scrollPos = Math.max(0, Math.min(scroll, drawnChatLines.size() - getLineCount()));
        isScrolled = scrolled;
    }

    /**
     * Applies the restyled layout to the chat's matrix. The backgrounds stay vanilla's: they need the platform's
     * renderer, which 1.8.9 does not have yet.
     */
    @Inject(method = "drawChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GlStateManager;scale(FFF)V", shift = At.Shift.AFTER))
    private void recte$misc$applyLayout(int tick, CallbackInfo ci) {
        CustomChat chat = CustomChat.active();
        recte$misc$animating = chat != null;
        if (chat == null) {
            return;
        }
        if (chat.restyles()) {
            float chatScale = getChatScale();
            GlStateManager.translate(chat.offsetX() / chatScale, -chat.offsetY() / chatScale, 0);
            GlStateManager.scale(chat.textScale(), chat.textScale(), 1);
        }
        recte$misc$tick = tick;
        recte$misc$partialTicks = ((MinecraftTimerAccessor) mc).recte$misc$timer().renderPartialTicks;
    }

    @Redirect(method = "drawChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/ChatLine;getChatComponent()Lnet/minecraft/util/IChatComponent;"))
    private IChatComponent recte$misc$noteDrawnLine(ChatLine line) {
        recte$misc$drawnLine = line;
        return line.getChatComponent();
    }

    @Redirect(method = "drawChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/FontRenderer;drawStringWithShadow(Ljava/lang/String;FFI)I"))
    private int recte$misc$animateLine(FontRenderer font, String text, float x, float y, int color) {
        CustomChat chat = CustomChat.active();
        if (!recte$misc$animating || chat == null) {
            return font.drawStringWithShadow(text, x, y, color);
        }
        float progress = chat.entryProgress(recte$misc$tick - recte$misc$drawnLine.getUpdatedCounter() + recte$misc$partialTicks);
        int alpha = (int) ((color >>> 24) * chat.entryOpacity(progress));
        // The font renderer draws an alpha under 4 fully opaque, so such lines are skipped as vanilla skips them.
        if (alpha <= 3) {
            return 0;
        }
        return font.drawStringWithShadow(text, x + chat.entrySlide(progress), y, alpha << 24 | color & 0xFFFFFF);
    }

    @Inject(method = "drawChat", at = @At("RETURN"))
    private void recte$misc$endFrame(int tick, CallbackInfo ci) {
        recte$misc$animating = false;
        recte$misc$drawnLine = null;
    }
}
