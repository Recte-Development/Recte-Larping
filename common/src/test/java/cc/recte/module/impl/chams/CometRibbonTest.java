package cc.recte.module.impl.chams;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CometRibbonTest {
    private final CometRibbon ribbon = new CometRibbon();
    private final SpriteBuffer quads = new SpriteBuffer();

    @Test
    void fadesTheOldestFifthOfTheTrailInFromNothing() {
        for (int i = 0; i <= 10; i++) {
            ribbon.add(i, 0, 0, 1, 0xFF00FF00);
        }

        ribbon.fadeTail();

        assertEquals(0, ribbon.width(0));
        assertEquals(0, ribbon.color(0) >>> 24);
        double u = 1 / 1.8;
        assertEquals(u * u * (3 - 2 * u), ribbon.width(1), 1e-9, "1 block into a 1.8 block fade");
        assertEquals(1, ribbon.width(2), "past the fade");
        assertEquals(0xFF00FF00, ribbon.color(2));
    }

    @Test
    void facesTheCamera() {
        ribbon.add(0, 0, 0, 2, 0xFFFFFFFF);
        ribbon.add(1, 0, 0, 2, 0xFFFFFFFF);
        ribbon.faceCamera(0.5, 0, 10);

        ribbon.emit(quads, 1, 0, 0, 0, 0, 0);

        float[] v = quads.vertices();
        assertEquals(4, quads.vertexCount());
        assertEquals(0, v[2], 1e-6f, "the strip lies across the line of sight");
        assertEquals(1.25f, Math.abs(v[1]), 1e-6f, "half the width at 1.25 times");
        assertEquals(-v[1], v[16], 1e-6f, "the far side");
    }

    @Test
    void mitersBendsAndSkipsPointsOnTopOfEachOther() {
        ribbon.add(0, 0, 0, 2, 0xFFFFFFFF);
        ribbon.add(1, 0, 0, 2, 0xFFFFFFFF);
        ribbon.add(1, 0, 0, 2, 0xFFFFFFFF);
        ribbon.add(1, 1, 0, 2, 0xFFFFFFFF);
        ribbon.faceCamera(0, 0, 10);

        ribbon.emit(quads, 2, 0, 0, 0, 0, 0);

        assertEquals(8, quads.vertexCount(), "two segments; the repeated point adds none");
    }

    @Test
    void layersGetFainterOrWhiter() {
        assertEquals((int) (0.07 * 255), CometRibbon.layerColor(0xFF102030, 0) >>> 24);
        assertEquals((int) (0.3 * 255), CometRibbon.layerColor(0xFF102030, 1) >>> 24);
        int core = CometRibbon.layerColor(0x80102030, 2);
        assertEquals(0x80, core >>> 24);
        assertEquals((int) (0x10 * 0.52 + 0xFF * 0.48), core >> 16 & 0xFF);
    }
}
