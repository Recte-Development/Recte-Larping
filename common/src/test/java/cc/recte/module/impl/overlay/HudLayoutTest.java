package cc.recte.module.impl.overlay;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HudLayoutTest {
    @Test
    void elementsStartAtTheirAnchorAndScale() {
        HudLayout.Bounds watermark = new HudLayout().place(HudElement.WATERMARK, 347, 42, 480, 270);

        // 347 by 42 units at 0.55 are 191 by 23 pixels; 1.5% of the 289 left over and 2% of the 247 below.
        assertEquals(4, watermark.x);
        assertEquals(5, watermark.y);
        assertEquals(191, watermark.width);
        assertEquals(23, watermark.height);
        assertEquals(0.55f, watermark.scale);
    }

    @Test
    void theCrosshairCentersOnTheScreensMiddlePixel() {
        HudLayout.Bounds crosshair = new HudLayout().place(HudElement.CROSSHAIR, 84, 84, 481, 271);

        assertEquals(240 - 42, crosshair.x);
        assertEquals(135 - 42, crosshair.y);
    }

    @Test
    void elementsWiderThanTheScreenShrinkToFit() {
        HudLayout.Bounds wide = new HudLayout().place(HudElement.SPEED, 600, 100, 480, 270);

        assertEquals(0.8f, wide.scale, 1e-6);
        assertEquals(480, wide.width);
        assertEquals(0, wide.x);
    }

    @Test
    void aMovedElementKeepsItsSideOfTheScreenThroughAResize() {
        HudLayout layout = new HudLayout();
        HudLayout.Bounds speed = layout.place(HudElement.SPEED, 172, 72, 480, 270);

        layout.put(HudElement.SPEED, 480 - 172, 99, 1, speed, 480, 270);

        HudLayout.Bounds resized = layout.place(HudElement.SPEED, 172, 72, 960, 540);
        assertEquals(960 - 172, resized.x);
        assertEquals(Math.round(99 / 198.0 * (540 - 72)), resized.y);
    }

    @Test
    void savedTextHoldsMovedAndResizedElementsAndKeepsUnknownOnes() {
        HudLayout layout = HudLayout.parse("future=0.5,0.5,1");
        layout.put(HudElement.SPEED, 480 - 172, 0, 1, layout.place(HudElement.SPEED, 172, 72, 480, 270), 480, 270);
        layout.setScale(HudElement.WATERMARK, 0.8);

        String text = layout.encode();

        assertEquals("future=0.5,0.5,1;speed=1,0,1;watermark=0.8", text);
        assertEquals(text, HudLayout.parse(text).encode());
        assertEquals(0.8, HudLayout.parse(text).scale(HudElement.WATERMARK));
        assertEquals(HudElement.WATERMARK.defaultX(), HudLayout.parse(text).fractionX(HudElement.WATERMARK));
    }

    @Test
    void malformedEntriesAreSkipped() {
        HudLayout layout = HudLayout.parse("speed=2,0,1;watermark=x;info;keybinds=0.1;inventory=0.5,0.5;keystrokes=0.5");

        assertEquals("keystrokes=0.5", layout.encode());
    }

    @Test
    void scalesAreKeptBetweenAFifthAndFour() {
        HudLayout layout = new HudLayout();

        layout.setScale(HudElement.INFO, 9);
        assertEquals(HudLayout.MAX_SCALE, layout.scale(HudElement.INFO));
        layout.setScale(HudElement.INFO, 0);
        assertEquals(HudLayout.MIN_SCALE, layout.scale(HudElement.INFO));
        layout.reset(HudElement.INFO);
        assertEquals(0.7, layout.scale(HudElement.INFO));
    }

    @Test
    void dragsSnapToEdgesAndTheMiddleAndStayThereUntilPulledAway() {
        assertSnap(0, 0, HudLayout.snap(3, 100, 480, -1, true, false));
        assertSnap(190, 240, HudLayout.snap(193, 100, 480, -1, true, false));
        assertSnap(380, 480, HudLayout.snap(377, 100, 480, -1, true, false));
        assertSnap(6, -1, HudLayout.snap(6, 100, 480, -1, true, false));
        assertSnap(0, 0, HudLayout.snap(6, 100, 480, 0, true, false));
        assertSnap(8, -1, HudLayout.snap(8, 100, 480, 0, true, false));
    }

    @Test
    void withoutGuidesDragsFollowTheGridFromTheMiddleOrMoveFreely() {
        assertSnap(16, -1, HudLayout.snap(13, 100, 480, -1, false, true));
        assertSnap(13, -1, HudLayout.snap(13, 100, 480, -1, false, false));
        assertSnap(380, -1, HudLayout.snap(500, 100, 480, -1, false, false));
        assertSnap(0, -1, HudLayout.snap(-20, 100, 480, -1, false, true));
    }

    private static void assertSnap(int position, int guide, HudLayout.Snap snap) {
        assertEquals(position, snap.position, "position");
        assertEquals(guide, snap.guide, "guide");
    }
}
