package cc.recte.forge.mixin.module.misc;

import cc.recte.module.impl.CustomChat;
import cc.recte.module.impl.misc.ChatEntry;
import cc.recte.module.impl.misc.ChatFrame;
import cc.recte.module.impl.misc.CornerMask;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MathHelper;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Custom Chat: stacking, decorations, history, restyled layout and backgrounds, and entry animations. The restyled
 * layout is a transform around the chat's bottom left corner; the mouse coordinates of the hit test go through the
 * same layout, so links and hover text still line up.
 */
@Mixin(GuiNewChat.class)
public abstract class GuiNewChatMixin {
    // The chat starts 2 pixels in from the screen's edge, so restyled backgrounds start 2 units left of the text.
    private static final float RESTYLED_LEFT = -2;
    // What vanilla subtracts from the mouse position before its hit test, in GUI pixels.
    private static final int HIT_TEST_LEFT = 3;
    private static final int HIT_TEST_BOTTOM = 27;

    @Unique
    private static final Map<CornerMask, DynamicTexture> recte$maskTextures = new HashMap<CornerMask, DynamicTexture>();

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
    private int recte$layoutVersion;
    // The message setChatLine is wrapping, while it runs.
    @Unique
    private ChatEntry recte$wrapping;
    @Unique
    private boolean recte$rewrapAfterStacking;
    // The current drawChat's backgrounds, and what its text needs.
    @Unique
    private ChatFrame recte$frame;
    @Unique
    private ChatLine recte$drawnLine;
    @Unique
    private int recte$tick;
    @Unique
    private float recte$partialTicks;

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
    private void recte$stackRepeat(IChatComponent component, int id, int tick, boolean rewrapping, CallbackInfo ci) {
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
                recte$rewrapAfterStacking = true;
            } else {
                drawnChatLines.removeIf(line -> chat.entry(line) == entry);
            }
        }
        recte$wrapping = chat.arrive(text, replaced);
    }

    @Redirect(method = "refreshChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/ChatLine;getChatComponent()Lnet/minecraft/util/IChatComponent;"))
    private IChatComponent recte$rewrapMessage(ChatLine message) {
        CustomChat chat = CustomChat.active();
        if (chat != null) {
            ChatEntry entry = chat.entry(message);
            if (entry == null) {
                entry = ChatEntry.withoutTime(message.getChatComponent().getUnformattedText());
                chat.remember(message, entry);
            }
            recte$wrapping = entry;
        }
        return message.getChatComponent();
    }

    @ModifyArg(method = "setChatLine", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiUtilRenderComponents;splitText(Lnet/minecraft/util/IChatComponent;ILnet/minecraft/client/gui/FontRenderer;ZZ)Ljava/util/List;"),
            index = 0)
    private IChatComponent recte$decorate(IChatComponent component) {
        CustomChat chat = CustomChat.active();
        if (chat == null || recte$wrapping == null) {
            return component;
        }
        String time = chat.timestamp(recte$wrapping);
        String repeats = CustomChat.repeatSuffix(recte$wrapping);
        if (time == null && repeats == null) {
            return component;
        }
        // The nearest of the 16 chat colors to the theme's secondary text and accent.
        IChatComponent decorated = new ChatComponentText("");
        if (time != null) {
            decorated.appendSibling(recte$colored(time, EnumChatFormatting.GRAY));
        }
        decorated.appendSibling(component.createCopy());
        if (repeats != null) {
            decorated.appendSibling(recte$colored(repeats, EnumChatFormatting.WHITE));
        }
        return decorated;
    }

    @Unique
    private static IChatComponent recte$colored(String text, EnumChatFormatting color) {
        ChatComponentText component = new ChatComponentText(text);
        component.getChatStyle().setColor(color);
        return component;
    }

    @Inject(method = "setChatLine", at = @At(value = "INVOKE", target = "Ljava/util/List;add(ILjava/lang/Object;)V",
            ordinal = 0, shift = At.Shift.AFTER))
    private void recte$linkWrappedLine(IChatComponent component, int id, int tick, boolean rewrapping,
                                       CallbackInfo ci) {
        recte$link(drawnChatLines.get(0));
    }

    @Inject(method = "setChatLine", at = @At(value = "INVOKE", target = "Ljava/util/List;add(ILjava/lang/Object;)V",
            ordinal = 1, shift = At.Shift.AFTER))
    private void recte$linkMessage(IChatComponent component, int id, int tick, boolean rewrapping, CallbackInfo ci) {
        recte$link(chatLines.get(0));
    }

    @Unique
    private void recte$link(ChatLine line) {
        CustomChat chat = CustomChat.active();
        if (chat != null && recte$wrapping != null) {
            chat.remember(line, recte$wrapping);
        }
    }

    @Inject(method = "setChatLine", at = @At("RETURN"))
    private void recte$endWrapping(IChatComponent component, int id, int tick, boolean rewrapping, CallbackInfo ci) {
        recte$wrapping = null;
        if (recte$rewrapAfterStacking) {
            recte$rewrapAfterStacking = false;
            recte$rewrap();
        }
    }

    @ModifyConstant(method = "setChatLine", constant = @Constant(intValue = 100))
    private int recte$historyLimit(int vanilla) {
        CustomChat chat = CustomChat.active();
        return chat == null ? vanilla : chat.historyLimit(vanilla);
    }

    @Inject(method = "getChatWidth", at = @At("RETURN"), cancellable = true)
    private void recte$width(CallbackInfoReturnable<Integer> cir) {
        CustomChat chat = CustomChat.active();
        if (chat != null) {
            cir.setReturnValue(chat.width(cir.getReturnValue()));
        }
    }

    @ModifyConstant(method = {"drawChat", "getLineCount"}, constant = @Constant(intValue = 9))
    private int recte$linePitch(int vanilla) {
        CustomChat chat = CustomChat.active();
        return chat == null ? vanilla : CustomChat.linePitch(chat.lineSpacing(0));
    }

    @ModifyConstant(method = "drawChat", constant = @Constant(intValue = 8))
    private int recte$textOffset(int vanilla) {
        CustomChat chat = CustomChat.active();
        return chat == null ? vanilla : CustomChat.textOffset(chat.lineSpacing(0));
    }

    // The scroll bar and the hit test measure lines by the font's height.
    @Redirect(method = {"drawChat", "getChatComponent"}, at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/gui/FontRenderer;FONT_HEIGHT:I", opcode = Opcodes.GETFIELD))
    private int recte$lineHeight(FontRenderer font) {
        CustomChat chat = CustomChat.active();
        return chat == null ? font.FONT_HEIGHT : CustomChat.linePitch(chat.lineSpacing(0));
    }

    @ModifyVariable(method = "getChatComponent", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int recte$hitTestX(int mouseX) {
        CustomChat chat = CustomChat.active();
        return chat == null || !chat.restyles() ? mouseX
                : recte$throughLayout(mouseX, HIT_TEST_LEFT, chat.offsetX(), chat.textScale());
    }

    @ModifyVariable(method = "getChatComponent", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int recte$hitTestY(int mouseY) {
        CustomChat chat = CustomChat.active();
        return chat == null || !chat.restyles() ? mouseY
                : recte$throughLayout(mouseY, HIT_TEST_BOTTOM, chat.offsetY(), chat.textScale());
    }

    /**
     * The raw mouse coordinate whose position in vanilla's layout is where the raw coordinate falls in the
     * restyled one. Vanilla divides by the GUI scale and subtracts its margin, both in whole pixels.
     */
    @Unique
    private int recte$throughLayout(int raw, int margin, float offset, float textScale) {
        int guiScale = new ScaledResolution(mc).getScaleFactor();
        int fromChat = raw / guiScale - margin;
        return ((int) Math.floor((fromChat - offset) / textScale) + margin) * guiScale;
    }

    @Inject(method = "drawChat", at = @At("HEAD"))
    private void recte$rewrapWhenStale(int tick, CallbackInfo ci) {
        // Also runs once after the module is turned off, to take its decorations away again.
        int version = CustomChat.layoutVersion();
        if (version != recte$layoutVersion) {
            recte$layoutVersion = version;
            recte$rewrap();
        }
    }

    @Unique
    private void recte$rewrap() {
        int scroll = scrollPos;
        boolean scrolled = isScrolled;
        refreshChat();
        scrollPos = Math.max(0, Math.min(scroll, drawnChatLines.size() - getLineCount()));
        isScrolled = scrolled;
    }

    @Inject(method = "drawChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GlStateManager;scale(FFF)V", shift = At.Shift.AFTER))
    private void recte$drawBackgrounds(int tick, CallbackInfo ci) {
        CustomChat chat = CustomChat.active();
        recte$frame = null;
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
        ChatFrame frame = chat.frame(unitsPerGuiPixel, new ScaledResolution(mc).getScaleFactor() / unitsPerGuiPixel);
        recte$frame = frame;
        recte$tick = tick;
        recte$partialTicks = ((MinecraftTimerAccessor) mc).recte$timer().renderPartialTicks;

        // The lines vanilla is about to draw, as it decides them, reported from the top.
        boolean open = getChatOpen();
        float chatOpacity = mc.gameSettings.chatOpacity * 0.9F + 0.1F;
        int pitch = CustomChat.linePitch(chat.lineSpacing(0));
        float left = chat.restyles() ? RESTYLED_LEFT : 0;
        float right = MathHelper.ceiling_float_int(getChatWidth() / chatScale) + 4;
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
            double fade = MathHelper.clamp_double((1 - age / 200.0) * 10, 0, 1);
            fade = open ? 1 : fade * fade;
            if ((int) ((int) (255 * fade) * chatOpacity) <= 3) {
                continue;
            }
            ChatEntry entry = chat.entry(line);
            float bottom = -n * pitch;
            // Text starts at 0, so a bubble keeps as much room right of the text as left of it.
            float bubbleRight = mc.fontRendererObj.getStringWidth(line.getChatComponent().getFormattedText()) - left;
            frame.line(left, bottom - pitch, right, bottom, bubbleRight, (float) fade, age + recte$partialTicks,
                    entry == null || entry != above);
            above = entry;
        }
        GlStateManager.disableAlpha();
        frame.paint(this::recte$quad);
        frame.finish();
    }

    @Redirect(method = "drawChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiNewChat;drawRect(IIIII)V", ordinal = 0))
    private void recte$lineBackground(int left, int top, int right, int bottom, int color) {
        if (recte$frame == null) {
            Gui.drawRect(left, top, right, bottom, color);
        }
    }

    @Redirect(method = "drawChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/ChatLine;getChatComponent()Lnet/minecraft/util/IChatComponent;"))
    private IChatComponent recte$noteDrawnLine(ChatLine line) {
        recte$drawnLine = line;
        return line.getChatComponent();
    }

    @Redirect(method = "drawChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/FontRenderer;drawStringWithShadow(Ljava/lang/String;FFI)I"))
    private int recte$animateLine(FontRenderer font, String text, float x, float y, int color) {
        CustomChat chat = CustomChat.active();
        if (recte$frame == null || chat == null) {
            return font.drawStringWithShadow(text, x, y, color);
        }
        float progress = chat.entryProgress(recte$tick - recte$drawnLine.getUpdatedCounter() + recte$partialTicks);
        int alpha = (int) ((color >>> 24) * chat.entryOpacity(progress));
        // The font renderer draws an alpha under 4 fully opaque, so such lines are skipped as vanilla skips them.
        if (alpha <= 3) {
            return 0;
        }
        return font.drawStringWithShadow(text, x + chat.entrySlide(progress), y, alpha << 24 | color & 0xFFFFFF);
    }

    @Inject(method = "drawChat", at = @At("RETURN"))
    private void recte$endFrame(int tick, CallbackInfo ci) {
        recte$frame = null;
        recte$drawnLine = null;
    }

    @Unique
    private void recte$quad(CornerMask mask, float x0, float y0, float x1, float y1, float u0, float v0, float u1,
                            float v1, int argb) {
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color((argb >> 16 & 0xFF) / 255f, (argb >> 8 & 0xFF) / 255f, (argb & 0xFF) / 255f,
                (argb >>> 24) / 255f);
        if (mask == null) {
            GlStateManager.disableTexture2D();
            buffer.begin(7, DefaultVertexFormats.POSITION);
            buffer.pos(x0, y1, 0).endVertex();
            buffer.pos(x1, y1, 0).endVertex();
            buffer.pos(x1, y0, 0).endVertex();
            buffer.pos(x0, y0, 0).endVertex();
            tessellator.draw();
            GlStateManager.enableTexture2D();
        } else {
            GlStateManager.bindTexture(recte$maskTexture(mask));
            buffer.begin(7, DefaultVertexFormats.POSITION_TEX);
            buffer.pos(x0, y1, 0).tex(u0, v1).endVertex();
            buffer.pos(x1, y1, 0).tex(u1, v1).endVertex();
            buffer.pos(x1, y0, 0).tex(u1, v0).endVertex();
            buffer.pos(x0, y0, 0).tex(u0, v0).endVertex();
            tessellator.draw();
        }
        GlStateManager.color(1, 1, 1, 1);
    }

    @Unique
    private static int recte$maskTexture(CornerMask mask) {
        DynamicTexture texture = recte$maskTextures.get(mask);
        if (texture == null) {
            texture = new DynamicTexture(mask.size(), mask.size());
            System.arraycopy(mask.argb(), 0, texture.getTextureData(), 0, mask.argb().length);
            texture.updateDynamicTexture();
            recte$maskTextures.put(mask, texture);
        }
        return texture.getGlTextureId();
    }
}
