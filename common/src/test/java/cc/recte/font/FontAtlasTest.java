package cc.recte.font;

import org.junit.jupiter.api.Test;

import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.font.FontRenderContext;
import java.awt.font.LineMetrics;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FontAtlasTest {
    static {
        // As in Minecraft. AWT reads it once, so it has to be set before anything in this JVM starts AWT.
        System.setProperty("java.awt.headless", "true");
    }

    // A JDK logical font, so these tests do not depend on the TTFs the mod ships.
    private static final Font DIALOG = new Font(Font.DIALOG, Font.PLAIN, 1);
    private static final FontRenderContext AWT_CONTEXT = new FontRenderContext(null, true, true);
    // Cyrillic capital Zhe: displayable, but outside the ranges rasterized up front.
    private static final int ZHE = 0x416;

    @Test
    void rasterizesUnderHeadlessAwt() {
        FontAtlas atlas = new FontAtlas(DIALOG, 9);
        assertTrue(GraphicsEnvironment.isHeadless());
        assertNotEquals(0f, atlas.glyph('A').width());
    }

    @Test
    void widthIsTheSumOfGlyphAdvances() {
        FontAtlas atlas = new FontAtlas(DIALOG, 9);
        String text = "Recte \u00dcber \u0416";
        float sum = 0;
        for (int i = 0; i < text.length(); i++) {
            sum += atlas.glyph(text.charAt(i)).advance();
        }
        assertEquals(sum, atlas.width(text));
        assertEquals(DIALOG.deriveFont(9f).getStringBounds(text, AWT_CONTEXT).getWidth(), atlas.width(text), 1e-3);
    }

    @Test
    void emptyTextHasNoWidth() {
        assertEquals(0f, new FontAtlas(DIALOG, 9).width(""));
    }

    @Test
    void lineMetricsMatchAwtWithinHalfATexel() {
        FontAtlas atlas = new FontAtlas(DIALOG, 9);
        LineMetrics metrics = DIALOG.deriveFont(9f).getLineMetrics("", AWT_CONTEXT);
        float halfTexel = 0.5f / FontAtlas.OVERSAMPLE;
        assertEquals(metrics.getHeight(), atlas.lineHeight(), halfTexel);
        assertEquals(metrics.getAscent(), atlas.ascent(), halfTexel);
        assertTrue(atlas.ascent() > 0 && atlas.lineHeight() > atlas.ascent());
    }

    @Test
    void glyphRegionsLieInsideTheirPage() {
        FontAtlas atlas = new FontAtlas(DIALOG, 9);
        List<Integer> codePoints = preRasterized();
        codePoints.add(ZHE);
        codePoints.add(0xFFFF);
        assertWellPlaced(atlas, codePoints);
    }

    @Test
    void glyphsThatDoNotFitGoOnANewPage() {
        FontAtlas atlas = new FontAtlas(DIALOG, 32);
        assertTrue(atlas.pageCount() > 1);
        assertWellPlaced(atlas, preRasterized());
    }

    @Test
    void pageVersionChangesOnlyWhenGlyphsAreAdded() {
        FontAtlas atlas = new FontAtlas(DIALOG, 9);
        Page page = atlas.page(0);
        int initial = page.version();
        atlas.glyph('A');
        assertEquals(initial, page.version());

        assertEquals(0, atlas.glyph(ZHE).page());
        int added = page.version();
        assertTrue(added > initial);
        atlas.glyph(ZHE);
        assertEquals(added, page.version());
    }

    @Test
    void unmappedAndSupplementaryCodePointsGetTheMissingGlyph() {
        FontAtlas atlas = new FontAtlas(DIALOG, 9);
        Glyph missing = atlas.glyph(0xFFFF);
        assertSame(missing, atlas.glyph(0x378));
        assertSame(missing, atlas.glyph(0xD800));
        assertSame(missing, atlas.glyph(0x1F600));
        assertNotSame(missing, atlas.glyph('A'));

        int[] notdef = {DIALOG.getMissingGlyphCode()};
        float notdefAdvance = DIALOG.deriveFont(9f).createGlyphVector(AWT_CONTEXT, notdef).getGlyphMetrics(0).getAdvanceX();
        assertEquals(notdefAdvance, missing.advance(), 1e-4);
        assertEquals(missing.advance(), atlas.width(new String(Character.toChars(0x1F600))));
    }

    @Test
    void concurrentLookupsBuildTheSameGlyphsAsOneThread() throws Exception {
        FontAtlas atlas = new FontAtlas(DIALOG, 9);
        List<Integer> codePoints = new ArrayList<Integer>();
        for (int c = 0x391; c <= 0x3C9; c++) {
            codePoints.add(c);
        }
        for (int c = 0x400; c <= 0x45F; c++) {
            codePoints.add(c);
        }
        int threads = 8;
        CyclicBarrier start = new CyclicBarrier(threads);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Map<Integer, Glyph>> seenByThread = new ArrayList<Map<Integer, Glyph>>();
        try {
            List<Future<Map<Integer, Glyph>>> lookups = new ArrayList<Future<Map<Integer, Glyph>>>();
            for (int t = 0; t < threads; t++) {
                List<Integer> order = new ArrayList<Integer>(codePoints);
                Collections.shuffle(order, new Random(t));
                lookups.add(pool.submit(() -> {
                    start.await();
                    Map<Integer, Glyph> seen = new HashMap<Integer, Glyph>();
                    for (int codePoint : order) {
                        seen.put(codePoint, atlas.glyph(codePoint));
                    }
                    return seen;
                }));
            }
            for (Future<Map<Integer, Glyph>> lookup : lookups) {
                seenByThread.add(lookup.get(30, TimeUnit.SECONDS));
            }
        } finally {
            pool.shutdownNow();
        }

        FontAtlas reference = new FontAtlas(DIALOG, 9);
        for (int codePoint : codePoints) {
            String name = name(codePoint);
            Glyph glyph = atlas.glyph(codePoint);
            for (Map<Integer, Glyph> seen : seenByThread) {
                assertSame(glyph, seen.get(codePoint), name);
            }
            Glyph expected = reference.glyph(codePoint);
            assertEquals(expected.xOffset(), glyph.xOffset(), name);
            assertEquals(expected.yOffset(), glyph.yOffset(), name);
            assertEquals(expected.width(), glyph.width(), name);
            assertEquals(expected.height(), glyph.height(), name);
            assertEquals(expected.advance(), glyph.advance(), name);
            assertArrayEquals(region(reference, expected), region(atlas, glyph), name);
        }
        List<Integer> everything = preRasterized();
        everything.addAll(codePoints);
        assertWellPlaced(atlas, everything);
    }

    /**
     * Checks that each glyph's UVs and quad describe the same rectangle inside its page, that its pixels lie
     * within it and leave its outer texels clear, that no two glyphs share texels, and that pages are all white.
     */
    private static void assertWellPlaced(FontAtlas atlas, List<Integer> codePoints) {
        List<Glyph> placed = new ArrayList<Glyph>();
        List<String> placedNames = new ArrayList<String>();
        for (int codePoint : codePoints) {
            Glyph glyph = atlas.glyph(codePoint);
            String name = name(codePoint);
            assertTrue(glyph.page() >= 0 && glyph.page() < atlas.pageCount(), name);
            assertTrue(0 <= glyph.u0() && glyph.u0() <= glyph.u1() && glyph.u1() <= 1, name);
            assertTrue(0 <= glyph.v0() && glyph.v0() <= glyph.v1() && glyph.v1() <= 1, name);
            if (glyph.width() == 0 || placed.contains(glyph)) {
                continue;
            }
            Page page = atlas.page(glyph.page());
            assertEquals(glyph.width() * FontAtlas.OVERSAMPLE, (glyph.u1() - glyph.u0()) * page.width(), name);
            assertEquals(glyph.height() * FontAtlas.OVERSAMPLE, (glyph.v1() - glyph.v0()) * page.height(), name);
            int[] texels = region(atlas, glyph);
            int columns = Math.round(glyph.width() * FontAtlas.OVERSAMPLE);
            int rows = texels.length / columns;
            boolean edgeClear = true;
            boolean covered = false;
            for (int i = 0; i < texels.length; i++) {
                int column = i % columns;
                int row = i / columns;
                boolean drawn = texels[i] >>> 24 != 0;
                if (column == 0 || row == 0 || column == columns - 1 || row == rows - 1) {
                    edgeClear &= !drawn;
                } else {
                    covered |= drawn;
                }
            }
            assertTrue(edgeClear, name + " has pixels on the edge of its region");
            assertTrue(covered, name + " has no pixels in its region");
            placed.add(glyph);
            placedNames.add(name);
        }
        for (int i = 0; i < placed.size(); i++) {
            for (int j = i + 1; j < placed.size(); j++) {
                Glyph a = placed.get(i);
                Glyph b = placed.get(j);
                boolean overlap = a.page() == b.page()
                        && a.u0() < b.u1() && b.u0() < a.u1() && a.v0() < b.v1() && b.v0() < a.v1();
                assertFalse(overlap, placedNames.get(i) + " overlaps " + placedNames.get(j));
            }
        }
        for (int i = 0; i < atlas.pageCount(); i++) {
            boolean white = true;
            for (int texel : atlas.page(i).argb()) {
                white &= (texel & 0xFFFFFF) == 0xFFFFFF;
            }
            assertTrue(white, "page " + i + " has texels that are not white");
        }
    }

    /** The glyph's texels, row by row. */
    private static int[] region(FontAtlas atlas, Glyph glyph) {
        Page page = atlas.page(glyph.page());
        int x = Math.round(glyph.u0() * page.width());
        int y = Math.round(glyph.v0() * page.height());
        int width = Math.round(glyph.u1() * page.width()) - x;
        int height = Math.round(glyph.v1() * page.height()) - y;
        int[] texels = new int[width * height];
        for (int row = 0; row < height; row++) {
            System.arraycopy(page.argb(), (y + row) * page.width() + x, texels, row * width, width);
        }
        return texels;
    }

    /** Printable ASCII and Latin-1, which every atlas rasterizes up front. */
    private static List<Integer> preRasterized() {
        List<Integer> codePoints = new ArrayList<Integer>();
        for (int c = ' '; c <= '~'; c++) {
            codePoints.add(c);
        }
        for (int c = 0xA0; c <= 0xFF; c++) {
            codePoints.add(c);
        }
        return codePoints;
    }

    private static String name(int codePoint) {
        return String.format("U+%04X", codePoint);
    }
}
