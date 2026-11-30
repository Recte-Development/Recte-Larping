package cc.recte.forge.platform;

import cc.recte.font.AtlasFonts;
import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import net.minecraft.client.Minecraft;

/** Recte's fonts from their atlases, and {@link FontRole#MINECRAFT} from the game's font renderer. */
final class ForgeFonts implements Fonts {
    private final Fonts atlases = new AtlasFonts();
    private final Minecraft minecraft;

    ForgeFonts(Minecraft minecraft) {
        this.minecraft = minecraft;
    }

    @Override
    public float width(FontRole font, String text) {
        return font.isVanilla() ? minecraft.fontRendererObj.getStringWidth(text) : atlases.width(font, text);
    }

    @Override
    public float lineHeight(FontRole font) {
        return font.isVanilla() ? minecraft.fontRendererObj.FONT_HEIGHT : atlases.lineHeight(font);
    }
}
