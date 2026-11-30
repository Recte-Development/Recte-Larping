package cc.recte.forge.mixin.module.misc;

import cc.recte.Recte;
import cc.recte.forge.misc.LegacyChat;
import cc.recte.forge.platform.ForgePlatform;
import cc.recte.forge.platform.GuiRenderer;
import cc.recte.module.impl.CustomChat;
import cc.recte.module.impl.misc.ChatEntry;
import cc.recte.module.impl.misc.ChatFrame;
import cc.recte.module.impl.misc.ChatText;
import cc.recte.theme.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.GuiUtilRenderComponents;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import org.spongepowered.asm.lib.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Custom Chat: stacking, decorations, history, restyled layout, backgrounds and font, and entry animations. The
 * restyled layout is a transform around the chat's bottom left corner; the mouse coordinates of the hit test go
 * through the same layout, so links and hover text still line up. While the module is on, Recte draws the lines,
 * so the timestamp and the repeat count get the theme's colors.
 */
@Mixin(GuiNewChat.class)
public abstract class GuiNewChatMixin {
    // Vanilla's backgrounds start 2 units left of the text, at the screen's edge.
    private static final float LEFT = -2;
    // What vanilla subtracts from the mouse position before its hit test, in GUI pixels.
    private static final int HIT_TEST_LEFT = 2;
    private static final int HIT_TEST_BOTTOM = 40;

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
    // The current drawChat's backgrounds, and what its text needs.
    @Unique
    private ChatFrame recte$misc$frame;
    @Unique
    private ChatLine recte$misc$drawnLine;
    @Unique
    private int recte$misc$tick;
    @Unique
    private float recte$misc$partialTicks;
    @Unique
    private int recte$misc$scaleFactor;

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
    private void recte$misc$stackRepeat(ITextComponent component, int id, int tick, boolean rewrapping,
                                        CallbackInfo ci) {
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
            target = "Lnet/minecraft/client/gui/ChatLine;getChatComponent()Lnet/minecraft/util/text/ITextComponent;"))
    private ITextComponent recte$misc$rewrapMessage(ChatLine message) {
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

    @Redirect(method = "setChatLine", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiUtilRenderComponents;splitText(Lnet/minecraft/util/text/ITextComponent;ILnet/minecraft/client/gui/FontRenderer;ZZ)Ljava/util/List;"))
    private List<ITextComponent> recte$misc$wrap(ITextComponent component, int width, FontRenderer font,
                                                 boolean trimSpace, boolean forceTextColor) {
        CustomChat chat = CustomChat.active();
        if (chat == null) {
            return GuiUtilRenderComponents.splitText(component, width, font, trimSpace, forceTextColor);
        }
        ITextComponent decorated = recte$misc$decorate(chat, component);
        LegacyChat.wrapInter(chat.drawsInter());
        try {
            return GuiUtilRenderComponents.splitText(decorated, width, font, trimSpace, forceTextColor);
        } finally {
            LegacyChat.wrapInter(false);
        }
    }

    @Unique
    private ITextComponent recte$misc$decorate(CustomChat chat, ITextComponent component) {
        if (recte$misc$wrapping == null) {
            return component;
        }
        String time = chat.timestamp(recte$misc$wrapping);
        String repeats = CustomChat.repeatSuffix(recte$misc$wrapping);
        if (time == null && repeats == null) {
            return component;
        }
        // Components only have the 16 chat colors; the lines are drawn in the theme's own.
        ITextComponent decorated = new TextComponentString("");
        if (time != null) {
            decorated.appendSibling(recte$misc$colored(time, TextFormatting.GRAY));
        }
        decorated.appendSibling(component.createCopy());
        if (repeats != null) {
            decorated.appendSibling(recte$misc$colored(repeats, TextFormatting.WHITE));
        }
        return decorated;
    }

    @Unique
    private static ITextComponent recte$misc$colored(String text, TextFormatting color) {
        TextComponentString component = new TextComponentString(text);
        component.getStyle().setColor(color);
        return component;
    }

    @Inject(method = "setChatLine", at = @At(value = "INVOKE", target = "Ljava/util/List;add(ILjava/lang/Object;)V",
            ordinal = 0, shift = At.Shift.AFTER))
    private void recte$misc$linkWrappedLine(ITextComponent component, int id, int tick, boolean rewrapping,
                                            CallbackInfo ci) {
        recte$misc$link(drawnChatLines.get(0));
    }

    @Inject(method = "setChatLine", at = @At(value = "INVOKE", target = "Ljava/util/List;add(ILjava/lang/Object;)V",
            ordinal = 1, shift = At.Shift.AFTER))
    private void recte$misc$linkMessage(ITextComponent component, int id, int tick, boolean rewrapping,
                                        CallbackInfo ci) {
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
    private void recte$misc$endWrapping(ITextComponent component, int id, int tick, boolean rewrapping,
                                        CallbackInfo ci) {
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

    // Inter text is narrower than the game font's, so the hit test walks the line by Inter's widths.
    @Redirect(method = "getChatComponent", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/FontRenderer;getStringWidth(Ljava/lang/String;)I"))
    private int recte$misc$hitTestWidth(FontRenderer font, String text) {
        CustomChat chat = CustomChat.active();
        return chat != null && chat.drawsInter() ? Math.round(LegacyChat.text().legacyWidth(text))
                : font.getStringWidth(text);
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

    @Inject(method = "drawChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GlStateManager;scale(FFF)V", shift = At.Shift.AFTER))
    private void recte$misc$drawBackgrounds(int tick, CallbackInfo ci) {
        CustomChat chat = CustomChat.active();
        recte$misc$frame = null;
        if (chat == null) {
            return;
        }
        float chatScale = getChatScale();
        float textScale = chat.textScale();
        if (chat.restyles()) {
            GlStateManager.translate(chat.offsetX() / chatScale, -chat.offsetY() / chatScale, 0);
            GlStateManager.scale(textScale, textScale, 1);
        }
        float unitsPerGuiPixel = 1 / (chatScale * textScale);
        recte$misc$scaleFactor = new ScaledResolution(mc).getScaleFactor();
        ChatFrame frame = chat.frame(unitsPerGuiPixel, recte$misc$scaleFactor / unitsPerGuiPixel);
        recte$misc$frame = frame;
        recte$misc$tick = tick;
        recte$misc$partialTicks = mc.getRenderPartialTicks();

        // The lines vanilla is about to draw, as it decides them, reported from the top.
        boolean open = getChatOpen();
        float chatOpacity = mc.gameSettings.chatOpacity * 0.9F + 0.1F;
        int pitch = CustomChat.linePitch(chat.lineSpacing(0));
        float right = MathHelper.ceil(getChatWidth() / chatScale) + 4;
        ChatEntry above = null;
        for (int n = Math.min(getLineCount(), drawnChatLines.size() - scrollPos) - 1; n >= 0; n--) {
            ChatLine line = drawnChatLines.get(n + scrollPos);
            if (line == null) {
                continue;
            }
            int age = tick - line.getUpdatedCounter();
            if (age >= 200 && !open) {
                continue;
            }
            double fade = MathHelper.clamp((1 - age / 200.0) * 10, 0, 1);
            fade = open ? 1 : fade * fade;
            if ((int) ((int) (255 * fade) * chatOpacity) <= 3) {
                continue;
            }
            ChatEntry entry = chat.entry(line);
            float bottom = -n * pitch;
            String text = line.getChatComponent().getFormattedText();
            float textWidth = chat.drawsInter() ? LegacyChat.text().legacyWidth(text)
                    : mc.fontRenderer.getStringWidth(text);
            // Text starts at 0, so a bubble keeps as much room right of the text as left of it.
            frame.line(LEFT, bottom - pitch, right, bottom, textWidth - LEFT, (float) fade,
                    age + recte$misc$partialTicks, entry == null || entry != above);
            above = entry;
        }
        // The renderer draws in the chat's units: its own transform starts at identity, under the chat's GL one.
        GuiRenderer renderer = ((ForgePlatform) Recte.platform()).renderer();
        renderer.beginFrame(recte$misc$scaleFactor);
        try {
            frame.paint(renderer);
        } finally {
            renderer.endFrame();
        }
        frame.finish();
    }

    @Redirect(method = "drawChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiNewChat;drawRect(IIIII)V", ordinal = 0))
    private void recte$misc$lineBackground(int left, int top, int right, int bottom, int color) {
        if (recte$misc$frame == null) {
            Gui.drawRect(left, top, right, bottom, color);
        }
    }

    @Redirect(method = "drawChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/ChatLine;getChatComponent()Lnet/minecraft/util/text/ITextComponent;"))
    private ITextComponent recte$misc$noteDrawnLine(ChatLine line) {
        recte$misc$drawnLine = line;
        return line.getChatComponent();
    }

    @Redirect(method = "drawChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/FontRenderer;drawStringWithShadow(Ljava/lang/String;FFI)I"))
    private int recte$misc$drawLine(FontRenderer font, String text, float x, float y, int color) {
        CustomChat chat = CustomChat.active();
        if (recte$misc$frame == null || chat == null) {
            return font.drawStringWithShadow(text, x, y, color);
        }
        float progress = chat.entryProgress(recte$misc$tick - recte$misc$drawnLine.getUpdatedCounter()
                + recte$misc$partialTicks);
        int alpha = (int) ((color >>> 24) * chat.entryOpacity(progress));
        // The font renderer draws an alpha under 4 fully opaque, so such lines are skipped as vanilla skips them.
        if (alpha <= 3) {
            return 0;
        }
        ChatText chatText = LegacyChat.text();
        List<ChatText.Run> runs = recte$misc$exactDecorations(chat, ChatText.parseLegacy(text));
        List<ChatText.Segment> segments = chat.drawsInter() ? chatText.layout(runs) : chatText.layoutInGameFont(runs);
        float left = x + chat.entrySlide(progress);
        GuiRenderer renderer = ((ForgePlatform) Recte.platform()).renderer();
        renderer.beginFrame(recte$misc$scaleFactor);
        try {
            chatText.drawInter(renderer, segments, left, y, color, alpha / 255f, true);
            ChatText.drawGameFont(renderer, segments, left, y, color, alpha / 255f, true);
        } finally {
            renderer.endFrame();
        }
        return (int) (left + ChatText.width(segments));
    }

    /** Gives the timestamp and the repeat count the theme's colors, which the 16 chat colors only approach. */
    @Unique
    private List<ChatText.Run> recte$misc$exactDecorations(CustomChat chat, List<ChatText.Run> runs) {
        ChatEntry entry = chat.entry(recte$misc$drawnLine);
        String time = chat.timestamp(entry);
        if (time != null && !runs.isEmpty() && runs.get(0).text().equals(time)) {
            runs.set(0, runs.get(0).withRgb(Theme.TEXT_SECONDARY & 0xFFFFFF));
        }
        String repeats = CustomChat.repeatSuffix(entry);
        int last = runs.size() - 1;
        if (repeats != null && last >= 0 && runs.get(last).text().equals(repeats)) {
            runs.set(last, runs.get(last).withRgb(Theme.ACCENT & 0xFFFFFF));
        }
        return runs;
    }

    @Inject(method = "drawChat", at = @At("RETURN"))
    private void recte$misc$endFrame(int tick, CallbackInfo ci) {
        recte$misc$frame = null;
        recte$misc$drawnLine = null;
    }
}
