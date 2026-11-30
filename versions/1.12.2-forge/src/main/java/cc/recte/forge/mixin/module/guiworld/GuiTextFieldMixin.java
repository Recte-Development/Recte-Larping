package cc.recte.forge.mixin.module.guiworld;

import cc.recte.module.impl.GuiAnimation;
import cc.recte.module.impl.guiworld.TextFade;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * GUI Animation's Chat Messages, for typed chat: characters typed into the chat box rise into place and fade up.
 * While any is still moving, the text before and after the cursor is drawn a character at a time.
 */
@Mixin(GuiTextField.class)
public abstract class GuiTextFieldMixin {
    @Shadow
    private String text;
    @Shadow
    private int lineScrollOffset;
    @Shadow
    private int cursorPosition;
    @Unique
    private final TextFade recte$guiworld$fade = new TextFade();

    @Inject(method = "drawTextBox", at = @At("HEAD"))
    private void recte$guiworld$noteTyping(CallbackInfo ci) {
        GuiAnimation animation = GuiAnimation.active();
        boolean animate = animation != null && animation.animatesChat()
                && Minecraft.getMinecraft().currentScreen instanceof GuiChat;
        recte$guiworld$fade.update(text, System.nanoTime(), animate);
    }

    @Redirect(method = "drawTextBox", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/gui/FontRenderer;drawStringWithShadow(Ljava/lang/String;FFI)I"))
    private int recte$guiworld$drawBeforeCursor(FontRenderer font, String shown, float x, float y, int color) {
        return recte$guiworld$draw(font, shown, x, y, color, lineScrollOffset);
    }

    @Redirect(method = "drawTextBox", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/client/gui/FontRenderer;drawStringWithShadow(Ljava/lang/String;FFI)I"))
    private int recte$guiworld$drawAfterCursor(FontRenderer font, String shown, float x, float y, int color) {
        return recte$guiworld$draw(font, shown, x, y, color, cursorPosition);
    }

    /** Returns where the text ends, as the font renderer does: past its shadow, one pixel right of the glyphs. */
    @Unique
    private int recte$guiworld$draw(FontRenderer font, String shown, float x, float y, int color, int from) {
        TextFade fade = recte$guiworld$fade;
        if (!fade.isAnimating()) {
            return font.drawStringWithShadow(shown, x, y, color);
        }
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        float pen = x;
        for (int i = 0; i < shown.length(); i++) {
            int index = from + i;
            String character = shown.substring(i, i + 1);
            font.drawStringWithShadow(character, pen, y + (float) fade.offset(index), fade.fade(color, index));
            pen += font.getStringWidth(character);
        }
        GlStateManager.disableBlend();
        return (int) (x + 1) + font.getStringWidth(shown);
    }
}
