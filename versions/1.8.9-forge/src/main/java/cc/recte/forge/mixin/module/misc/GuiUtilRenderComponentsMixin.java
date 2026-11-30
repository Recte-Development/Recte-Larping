package cc.recte.forge.mixin.module.misc;

import cc.recte.forge.misc.LegacyChat;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiUtilRenderComponents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Custom Chat: while a chat message wraps in Inter, vanilla's wrapping measures with Inter's widths. */
@Mixin(GuiUtilRenderComponents.class)
public abstract class GuiUtilRenderComponentsMixin {
    @Redirect(method = "splitText", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/FontRenderer;getStringWidth(Ljava/lang/String;)I"))
    private static int recte$misc$width(FontRenderer font, String text) {
        return LegacyChat.wrapsInter() ? Math.round(LegacyChat.text().legacyWidth(text)) : font.getStringWidth(text);
    }

    @Redirect(method = "splitText", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/FontRenderer;trimStringToWidth(Ljava/lang/String;IZ)Ljava/lang/String;"))
    private static String recte$misc$trim(FontRenderer font, String text, int width, boolean reverse) {
        return LegacyChat.wrapsInter() && !reverse ? LegacyChat.text().trimLegacy(text, width)
                : font.trimStringToWidth(text, width, reverse);
    }
}
