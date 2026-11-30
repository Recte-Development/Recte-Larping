package cc.recte.module.impl.guiworld;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HomographyTest {
    private static final double EPSILON = 1.0E-9;

    @Test
    void turnedMenuMatchesThePerspectiveFormula() {
        double pivotX = 100;
        double pivotY = 80;
        double targetX = 300;
        double targetY = 140;
        double scale = 2.0;
        double angle = Math.toRadians(-14);
        double focal = 3.5 * 88;
        Homography warp = Homography.turned(pivotX, pivotY, targetX, targetY, scale, angle, focal);

        for (double[] point : new double[][]{{12, 3}, {100, 80}, {188, 166}, {40, 150}}) {
            double x = (point[0] - pivotX) * scale;
            double y = (point[1] - pivotY) * scale;
            double perspective = focal / (focal + x * Math.sin(angle));
            assertArrayEquals(new double[]{targetX + x * Math.cos(angle) * perspective, targetY + y * perspective},
                    warp.forward(point[0], point[1]), EPSILON);
        }
    }

    @Test
    void thePivotLandsOnTheTargetAtDepthOne() {
        Homography warp = Homography.turned(50, 60, 10, 20, 3, 0.4, 200);

        assertArrayEquals(new double[]{10, 20}, warp.forward(50, 60), EPSILON);
        assertEquals(1.0, warp.depth(50, 60), EPSILON);
    }

    @Test
    void inverseUndoesForward() {
        Homography warp = Homography.turned(88, 83, 250, 140, 2.4, Math.toRadians(30), 300);
        for (double[] point : new double[][]{{0, 0}, {176, 166}, {88, 83}, {-20, 200}}) {
            double[] screen = warp.forward(point[0], point[1]);
            assertArrayEquals(point, warp.inverse(screen[0], screen[1]), 1.0E-6);
        }
    }

    @Test
    void identityKeepsPoints() {
        assertArrayEquals(new double[]{7, -3}, Homography.identity().forward(7, -3), EPSILON);
        assertArrayEquals(new double[]{7, -3}, Homography.identity().inverse(7, -3), EPSILON);
    }

    @Test
    void pointsBehindTheMinimumDepthAreOffscreenForTheInverse() {
        // Depth falls by 0.01 per pixel to the right: it reaches 0 at x = 100.
        Homography warp = new Homography(1, 0, 0, 0, 1, 0, -0.01, 0, 1, Homography.PANEL_MIN_DEPTH);

        assertTrue(warp.isInFront(50, 0));
        assertFalse(warp.isInFront(99, 0));
        // x = 150 has depth -0.5 and lands at 150 / -0.5 = -300.
        double[] behind = {-300.0, 0.0};
        double[] seen = warp.inverse(behind[0], behind[1]);
        assertArrayEquals(new double[]{Homography.OFFSCREEN, Homography.OFFSCREEN}, seen, EPSILON);
    }

    @Test
    void boundsStopWhereTheRectangleCrossesTheMinimumDepth() {
        Homography warp = new Homography(1, 0, 0, 0, 1, 0, -0.01, 0, 1, Homography.PANEL_MIN_DEPTH);
        // The near cut is at depth 0.02, x = 98, where points land 98 / 0.02 = 4900 pixels out.
        double[] bounds = warp.bounds(0, 0, 200, 10);

        assertEquals(0, bounds[0], EPSILON);
        assertEquals(0, bounds[1], EPSILON);
        assertEquals(4900, bounds[2], 1.0E-6);
        assertEquals(10 / 0.02, bounds[3], 1.0E-6);
    }

    @Test
    void aRectangleEntirelyBehindHasNoBounds() {
        Homography warp = new Homography(1, 0, 0, 0, 1, 0, 0, 0, -1, Homography.PANEL_MIN_DEPTH);

        assertArrayEquals(new double[]{Homography.OFFSCREEN, Homography.OFFSCREEN, Homography.OFFSCREEN,
                Homography.OFFSCREEN}, warp.bounds(0, 0, 10, 10), EPSILON);
    }
}
