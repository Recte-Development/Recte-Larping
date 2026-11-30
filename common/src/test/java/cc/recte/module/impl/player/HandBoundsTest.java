package cc.recte.module.impl.player;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HandBoundsTest {
    private long now;
    private final HandBounds bounds = new HandBounds(() -> now);

    @Test
    void projectsViewSpacePointsToGuiPixels() {
        // A 2:1 window with a 90 degree vertical field of view.
        bounds.beginFrame(0.5f, 1, 200, 100);
        bounds.add(false, false, -1, 0.5f, -1);
        bounds.add(false, false, 1, -0.5f, -1);

        assertRect(bounds.get(false), 50, 25, 100, 50);
    }

    @Test
    void measuresPixelsInViewUnitsAtTheAverageDepth() {
        bounds.beginFrame(1, 1, 256, 256);
        bounds.add(false, false, 0, 0, -1);
        bounds.add(false, false, 0, 0, -3);
        HandBounds.Rect rect = bounds.get(false);

        bounds.beginFrame(1, 1, 256, 256);
        bounds.add(false, false, (float) (8 * rect.unitsPerPixelX), (float) (-16 * rect.unitsPerPixelY), -2);

        assertRect(bounds.get(false), 136, 144, 1, 1);
    }

    @Test
    void ignoresPointsAtOrBehindTheCamera() {
        bounds.beginFrame(1, 1, 200, 200);
        bounds.add(false, false, 0, 0, 0);
        bounds.add(false, false, 0, 0, 0.5f);

        assertNull(bounds.get(false));
    }

    @Test
    void keepsEachHandApart() {
        bounds.beginFrame(1, 1, 200, 200);
        bounds.add(false, false, 0.5f, 0, -1);
        bounds.add(true, true, -0.5f, 0, -1);

        assertRect(bounds.get(false), 150, 100, 1, 1);
        assertFalse(bounds.get(false).leftArm);
        assertRect(bounds.get(true), 50, 100, 1, 1);
        assertTrue(bounds.get(true).leftArm);
    }

    @Test
    void startsEachFrameOver() {
        bounds.beginFrame(1, 1, 200, 200);
        bounds.add(false, false, -0.5f, 0, -1);
        bounds.beginFrame(1, 1, 200, 200);
        bounds.add(false, false, 0.5f, 0, -1);

        assertRect(bounds.get(false), 150, 100, 1, 1);
    }

    @Test
    void keepsAHandThatStopsBeingDrawnFor250Milliseconds() {
        bounds.beginFrame(1, 1, 200, 200);
        bounds.add(false, false, 0, 0, -1);
        bounds.beginFrame(1, 1, 200, 200);

        now = 250_000_000L;
        assertRect(bounds.get(false), 100, 100, 1, 1);
        now++;
        assertNull(bounds.get(false));
    }

    @Test
    void addsBoxCornersThroughTheTransform() {
        bounds.beginFrame(0.5f, 1, 200, 100);
        bounds.addBox(false, false, new Transform().translate(0, 0, -1), -1, -0.5f, 0, 1, 0.5f, 0);

        assertRect(bounds.get(false), 50, 25, 100, 50);
    }

    @Test
    void readsQuadPositionsWhateverTheVertexStride() {
        float[][] corners = {{-1, 0.5f, 0}, {1, 0.5f, 0}, {1, -0.5f, 0}, {-1, -0.5f, 0}};
        int stride = 7;
        int[] vertexData = new int[4 * stride];
        for (int vertex = 0; vertex < 4; vertex++) {
            for (int axis = 0; axis < 3; axis++) {
                vertexData[vertex * stride + axis] = Float.floatToRawIntBits(corners[vertex][axis]);
            }
            // The color, texture and normal words would put a point far off the screen if read as a position.
            for (int word = 3; word < stride; word++) {
                vertexData[vertex * stride + word] = Float.floatToRawIntBits(1000);
            }
        }
        bounds.beginFrame(0.5f, 1, 200, 100);
        bounds.addQuad(false, false, new Transform().translate(0, 0, -1), vertexData);

        assertRect(bounds.get(false), 50, 25, 100, 50);
    }

    private static void assertRect(HandBounds.Rect rect, int left, int top, int width, int height) {
        assertEquals(left + "," + top + " " + width + "x" + height,
                rect.left + "," + rect.top + " " + rect.width + "x" + rect.height);
    }
}
