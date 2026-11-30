package cc.recte.font;

import cc.recte.platform.FontRole;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.font.LineMetrics;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A font rasterized by AWT into {@link Page}s. Every version draws GUI text from these, since 1.8.9 and 1.12.2
 * cannot render TrueType fonts, and measures it with AWT's metrics, so text lays out alike everywhere. Sizes are
 * GUI pixels. Printable ASCII and Latin-1 are rasterized up front, other characters on first use. Safe to use from
 * several threads.
 */
public final class FontAtlas {
    /** Texels per GUI pixel, so text stays sharp up to GUI scale 4. */
    public static final int OVERSAMPLE = 4;
    /**
     * Transparent texels around each glyph, inside its quad. Two keep linear filtering at a quad's edge clear of
     * neighboring glyphs on the base level and on the first mipmap level.
     */
    private static final int PADDING = 2;
    private static final FontRenderContext RENDER_CONTEXT = new FontRenderContext(null, true, true);
    private static final ConcurrentMap<FontRole, FontAtlas> BY_ROLE = new ConcurrentHashMap<FontRole, FontAtlas>();

    private final Font font;
    private final int ascentTexels;
    private final float lineHeight;
    private final Glyph missing;
    private final ConcurrentMap<Integer, Glyph> glyphs = new ConcurrentHashMap<Integer, Glyph>();
    private final List<Page> pages = new CopyOnWriteArrayList<Page>();
    // Free space in the last page: glyphs fill shelves left to right, shelves stack downward. Guarded by this.
    private int shelfX;
    private int shelfY;
    private int shelfHeight;

    /** Rasterizes {@code font}, whatever its own size, at {@code size} GUI pixels. */
    public FontAtlas(Font font, float size) {
        this.font = font.deriveFont(size * OVERSAMPLE);
        LineMetrics metrics = this.font.getLineMetrics("", RENDER_CONTEXT);
        // Whole texels, so glyph rows stay on the texel grid of the line top and of the lines below it.
        ascentTexels = Math.round(metrics.getAscent());
        lineHeight = Math.round(metrics.getHeight()) / (float) OVERSAMPLE;
        pages.add(new Page());
        missing = rasterize(this.font.createGlyphVector(RENDER_CONTEXT, new int[] {this.font.getMissingGlyphCode()}));
        for (int c = ' '; c <= '~'; c++) {
            add(c);
        }
        for (int c = 0xA0; c <= 0xFF; c++) {
            add(c);
        }
    }

    /**
     * The atlas for a GUI font, loaded from {@code /assets/recte/fonts/<file>.ttf} on the classpath on first use
     * and kept. Throws {@link IllegalArgumentException} naming the path if the font is not there.
     */
    public static FontAtlas of(FontRole role) {
        return BY_ROLE.computeIfAbsent(role, FontAtlas::load);
    }

    private static FontAtlas load(FontRole role) {
        String path = "/assets/recte/fonts/" + role.file() + ".ttf";
        try (InputStream in = FontAtlas.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalArgumentException("Font not found on the classpath: " + path);
            }
            return new FontAtlas(Font.createFont(Font.TRUETYPE_FONT, in), role.size());
        } catch (IOException | FontFormatException e) {
            throw new IllegalStateException("Cannot read font " + path, e);
        }
    }

    /** Sum of the advances of the text's code points, without kerning, as text drawn glyph by glyph lays out. */
    public float width(String text) {
        float width = 0;
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            width += glyph(codePoint).advance();
            i += Character.charCount(codePoint);
        }
        return width;
    }

    /** Distance from a line's top to the next line's top, in GUI pixels. */
    public float lineHeight() {
        return lineHeight;
    }

    /** Distance from a line's top to its baseline, in GUI pixels. */
    public float ascent() {
        return ascentTexels / (float) OVERSAMPLE;
    }

    /**
     * Rasterizes the glyph on first use. Code points the font cannot display, and every supplementary code point,
     * get the font's missing glyph.
     */
    public Glyph glyph(int codePoint) {
        if (!Character.isBmpCodePoint(codePoint)) {
            return missing;
        }
        Glyph glyph = glyphs.get(codePoint);
        return glyph != null ? glyph : add(codePoint);
    }

    public int pageCount() {
        return pages.size();
    }

    public Page page(int index) {
        return pages.get(index);
    }

    private synchronized Glyph add(int codePoint) {
        Glyph glyph = glyphs.get(codePoint);
        if (glyph == null) {
            glyph = font.canDisplay(codePoint)
                    ? rasterize(font.createGlyphVector(RENDER_CONTEXT, Character.toChars(codePoint)))
                    : missing;
            glyphs.put(codePoint, glyph);
        }
        return glyph;
    }

    /**
     * Fills the vector's one glyph into the next free space, opening a new shelf or page when it does not fit.
     * The outline is filled as a shape instead of drawn as text because for glyphs over 100 px (GUI sizes over 25)
     * AWT's text pipeline paints outside the pixel bounds it reports, by up to 8 px on Java 8; a filled outline
     * stays inside its own bounds.
     */
    private Glyph rasterize(GlyphVector vector) {
        float advance = vector.getGlyphMetrics(0).getAdvanceX() / OVERSAMPLE;
        Shape outline = vector.getGlyphOutline(0);
        Rectangle bounds = outline.getBounds();
        if (bounds.isEmpty()) {
            return new Glyph(0, 0, 0, 0, 0, 0, 0, 0, 0, advance);
        }
        int width = bounds.width + 2 * PADDING;
        int height = bounds.height + 2 * PADDING;
        if (width > Page.SIZE || height > Page.SIZE) {
            throw new IllegalArgumentException("Font size " + font.getSize2D() / OVERSAMPLE + " makes a glyph of "
                    + width + "x" + height + " texels, larger than a page");
        }
        if (shelfX + width > Page.SIZE) {
            shelfX = 0;
            shelfY += shelfHeight;
            shelfHeight = 0;
        }
        if (shelfY + height > Page.SIZE) {
            pages.add(new Page());
            shelfX = 0;
            shelfY = 0;
            shelfHeight = 0;
        }
        int pageIndex = pages.size() - 1;
        int x = shelfX;
        int y = shelfY;
        shelfX += width;
        shelfHeight = Math.max(shelfHeight, height);

        BufferedImage coverage = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D graphics = coverage.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setColor(Color.WHITE);
        graphics.translate(PADDING - bounds.x, PADDING - bounds.y);
        graphics.fill(outline);
        graphics.dispose();
        pages.get(pageIndex).put(x, y, width, height, ((DataBufferByte) coverage.getRaster().getDataBuffer()).getData());

        float pageSize = Page.SIZE;
        return new Glyph(pageIndex, x / pageSize, y / pageSize, (x + width) / pageSize, (y + height) / pageSize,
                (bounds.x - PADDING) / (float) OVERSAMPLE, (ascentTexels + bounds.y - PADDING) / (float) OVERSAMPLE,
                width / (float) OVERSAMPLE, height / (float) OVERSAMPLE, advance);
    }
}
