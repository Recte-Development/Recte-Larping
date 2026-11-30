package cc.recte.font;

import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;

/** Metrics for platforms that draw text from {@link FontAtlas#of}. */
public final class AtlasFonts implements Fonts {
    @Override
    public float width(FontRole font, String text) {
        return FontAtlas.of(font).width(text);
    }

    @Override
    public float lineHeight(FontRole font) {
        return FontAtlas.of(font).lineHeight();
    }
}
