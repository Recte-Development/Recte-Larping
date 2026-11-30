package cc.recte.module.impl.camera;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZoomControllerTest {
    private static final long MILLI = 1_000_000L;

    @Test
    void holdModeZoomsWhileTheKeyIsDown() {
        ZoomController zoom = new ZoomController();
        zoom.update(true, true, 4, false);
        assertTrue(zoom.isActive());

        zoom.update(false, true, 4, false);
        assertFalse(zoom.isActive());
    }

    @Test
    void toggleModeFlipsOnEachPress() {
        ZoomController zoom = new ZoomController();
        zoom.update(true, false, 4, false);
        zoom.update(false, false, 4, false);
        assertTrue(zoom.isActive());

        zoom.update(true, false, 4, false);
        assertFalse(zoom.isActive());
        zoom.update(true, false, 4, false);
        assertFalse(zoom.isActive());
    }

    @Test
    void aKeyHeldThroughAResetZoomsOnlyAfterItIsReleased() {
        ZoomController zoom = new ZoomController();
        zoom.update(true, true, 4, false);
        zoom.reset(true);

        zoom.update(true, true, 4, false);
        assertFalse(zoom.isActive());
        zoom.update(false, true, 4, false);
        zoom.update(true, true, 4, false);
        assertTrue(zoom.isActive());
    }

    @Test
    void resettingDropsAToggledZoom() {
        ZoomController zoom = new ZoomController();
        zoom.update(true, false, 4, false);
        zoom.reset(true);
        zoom.update(false, false, 4, false);

        assertFalse(zoom.isActive());
    }

    @Test
    void eachWheelNotchMagnifiesByAFifthMoreWhileZoomed() {
        ZoomController zoom = new ZoomController();
        assertFalse(zoom.applyScroll(1));

        zoom.update(true, true, 4, false);
        assertTrue(zoom.applyScroll(1));
        assertEquals(4.8, zoom.zoom(), 1e-9);
        assertTrue(zoom.applyScroll(-2));
        assertEquals(4.8 / 1.44, zoom.zoom(), 1e-9);
    }

    @Test
    void theWheelStaysWithinOneToSixteenAndIgnoresBadValues() {
        ZoomController zoom = new ZoomController();
        zoom.update(true, true, 4, false);

        zoom.applyScroll(100);
        assertEquals(16, zoom.zoom());
        zoom.applyScroll(-100);
        assertEquals(16 * Math.pow(1.2, -8), zoom.zoom(), 1e-9);
        assertFalse(zoom.applyScroll(0));
        assertFalse(zoom.applyScroll(Double.NaN));
        assertFalse(zoom.applyScroll(Double.POSITIVE_INFINITY));
    }

    @Test
    void endingAZoomForgetsTheWheelUnlessRemembered() {
        ZoomController zoom = new ZoomController();
        zoom.update(true, true, 4, false);
        zoom.applyScroll(1);
        zoom.update(false, true, 4, false);
        assertEquals(4, zoom.zoom());

        zoom.update(true, true, 4, true);
        zoom.applyScroll(1);
        zoom.update(false, true, 4, true);
        assertEquals(4.8, zoom.zoom(), 1e-9);
    }

    @Test
    void aNewMagnificationReplacesTheWheelAdjustment() {
        ZoomController zoom = new ZoomController();
        zoom.update(true, true, 4, true);
        zoom.applyScroll(3);

        zoom.update(true, true, 6, true);

        assertEquals(6, zoom.zoom());
    }

    @Test
    void withoutSmoothingTheScaleJumpsToTheMagnification() {
        ZoomController zoom = new ZoomController();
        zoom.update(true, true, 4, false);

        assertEquals(0.25, zoom.advanceScale(10 * MILLI, 0.15, false));
        assertEquals(0.25, zoom.scale());
        zoom.update(false, true, 4, false);
        assertEquals(1, zoom.advanceScale(20 * MILLI, 0, true));
    }

    @Test
    void smoothingCoversNinetyNinePercentInTheTransitionTime() {
        ZoomController zoom = new ZoomController();
        zoom.update(true, true, 4, false);
        long now = 1000 * MILLI;
        assertEquals(1, zoom.advanceScale(now, 0.15, true));

        for (int frame = 0; frame < 15; frame++) {
            now += 10 * MILLI;
            zoom.advanceScale(now, 0.15, true);
        }

        assertEquals(0.25 + 0.75 * 0.01, zoom.scale(), 1e-9);
    }

    @Test
    void aLongFrameAdvancesTheEaseByAtMostFiftyMilliseconds() {
        ZoomController zoom = new ZoomController();
        zoom.update(true, true, 4, false);
        zoom.advanceScale(MILLI, 0.5, true);

        zoom.advanceScale(MILLI + 2000 * MILLI, 0.5, true);

        double eased = -Math.expm1(-Math.log(100) * 0.05 / 0.5);
        assertEquals(1 + (0.25 - 1) * eased, zoom.scale(), 1e-9);
    }

    @Test
    void theEaseSnapsOnceWithinATenThousandth() {
        ZoomController zoom = new ZoomController();
        zoom.update(true, true, 2, false);
        long now = MILLI;
        zoom.advanceScale(now, 0.01, true);
        for (int frame = 0; frame < 3; frame++) {
            now += 50 * MILLI;
            zoom.advanceScale(now, 0.01, true);
        }

        assertEquals(0.5, zoom.scale());
    }

    @Test
    void unusableMagnificationsBecomeFour() {
        assertEquals(4, ZoomController.clampZoom(Double.NaN));
        assertEquals(1, ZoomController.clampZoom(0.5));
        assertEquals(16, ZoomController.clampZoom(40));
    }

    @Test
    void theFieldOfViewNarrowsByTheTangentOfItsHalfAngle() {
        assertEquals(70f, ZoomController.scaleFov(70f, 1));
        double expected = Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(35)) * 0.25));
        assertEquals(expected, ZoomController.scaleFov(70f, 0.25), 1e-4);
        assertEquals(ZoomController.scaleFov(70f, 1 / 16.0), ZoomController.scaleFov(70f, 0.001));
    }

    @Test
    void theFieldOfViewKeepsValuesItCannotScale() {
        assertEquals(0f, ZoomController.scaleFov(0f, 0.25));
        assertTrue(Float.isNaN(ZoomController.scaleFov(Float.NaN, 0.25)));
        assertEquals(90f, ZoomController.scaleFov(90f, Double.NaN));
        assertEquals(1f, ZoomController.scaleFov(1f, 0.0625));
    }
}
