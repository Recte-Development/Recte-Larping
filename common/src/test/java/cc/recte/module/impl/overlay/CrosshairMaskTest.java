package cc.recte.module.impl.overlay;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrosshairMaskTest {
    private static final int BLUE = 0xFF009BFF;

    @Test
    void uploadsTheShapeOnceAndRebuildsItWhenTheGeometryChanges() {
        CrosshairMask mask = new CrosshairMask();
        RecordingTextures textures = new RecordingTextures();

        mask.draw(new RecordingRenderer(), textures, cross(7, false), 100, 60, 0, BLUE, 2, 1);
        mask.draw(new RecordingRenderer(), textures, cross(7, false), 100, 60, 0.5, BLUE, 2, 1);
        assertEquals(1, textures.created.size());
        // Both layers in one texture: the fill above the outline ring.
        assertEquals(34, textures.created.get(0).width);
        assertEquals(68, textures.created.get(0).height);

        mask.draw(new RecordingRenderer(), textures, cross(8, false), 100, 60, 0, BLUE, 2, 1);
        assertEquals(2, textures.created.size());
        assertEquals(1, textures.released.size());
        assertSame(textures.created.get(0), textures.released.get(0));

        mask.release(textures);
        assertSame(textures.created.get(1), textures.released.get(1));
    }

    @Test
    void drawsTheOutlineInBlackBeforeTheFillWithTheColorsAlpha() {
        RecordingRenderer renderer = new RecordingRenderer();

        new CrosshairMask().draw(renderer, new RecordingTextures(), cross(7, true), 100, 60, 0, 0x80009BFF, 2, 1);

        List<RecordingRenderer.Call> layers = renderer.calls("texture");
        assertEquals(2, layers.size());
        assertEquals("0.0 0.5 1.0 1.0", layers.get(0).text);
        assertEquals(0x80000000, layers.get(0).argb);
        assertEquals("0.0 0.0 1.0 0.5", layers.get(1).text);
        assertEquals(0x80009BFF, layers.get(1).argb);
    }

    @Test
    void snapsTheCenterToTheScreenPixelGridAndTurnsAroundIt() {
        RecordingRenderer renderer = new RecordingRenderer();

        new CrosshairMask().draw(renderer, new RecordingTextures(), cross(7, false), 100.3f, 50.6f, 0.25, BLUE, 2, 1);

        RecordingRenderer.Call center = renderer.calls("translate").get(0);
        assertEquals(100.5f, center.x);
        assertEquals(50.5f, center.y);
        assertEquals(0.25f, renderer.calls("rotate").get(0).x);
        // Drawn in screen pixels, half the mask to each side of the center.
        RecordingRenderer.Call fill = renderer.calls("texture").get(0);
        assertEquals(-17f, fill.x);
        assertEquals(34f, fill.width);
        assertEquals(0.5f, fill.scale);
    }

    @Test
    void anUprightCrosshairIsNotTurnedAndATransparentOneUploadsNothing() {
        RecordingRenderer renderer = new RecordingRenderer();
        RecordingTextures textures = new RecordingTextures();

        new CrosshairMask().draw(renderer, textures, cross(7, false), 100, 60, 0, BLUE, 2, 1);
        assertTrue(renderer.calls("rotate").isEmpty());

        RecordingTextures untouched = new RecordingTextures();
        new CrosshairMask().draw(new RecordingRenderer(), untouched, cross(7, false), 100, 60, 0, 0x00FFFFFF, 2, 1);
        assertTrue(untouched.created.isEmpty());
    }

    private static CrosshairShape.Geometry cross(int size, boolean outline) {
        return new CrosshairShape.Geometry(CrosshairStyle.CROSS, size, 1, outline, 2, null);
    }
}
