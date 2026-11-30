package cc.recte.fabric.platform;

import cc.recte.font.AtlasFonts;
import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import net.minecraft.client.Minecraft;

/** Atlas metrics, except for {@link FontRole#MINECRAFT}, which the game's own font measures. */
final class FabricFonts implements Fonts {
    private final Fonts atlas = new AtlasFonts();

    @Override
    public float width(FontRole font, String text) {
        return font.isVanilla() ? Minecraft.getInstance().font.width(text) : atlas.width(font, text);
    }

    @Override
    public float lineHeight(FontRole font) {
        return font.isVanilla() ? Minecraft.getInstance().font.lineHeight : atlas.lineHeight(font);
    }
}
