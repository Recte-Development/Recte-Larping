package cc.recte.module.impl.guiworld;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CameraFrameTest {
    private static final double EPSILON = 1.0E-5;

    @Test
    void readsTheLookDirectionBackFromTheView() {
        CameraFrame camera = TestCameras.looking(10, 70, -5, 135, -20, 70, 70, 1.5);

        assertArrayEquals(new double[]{10, 70, -5}, camera.position(), EPSILON);
        assertArrayEquals(Pose.forward(135, -20), camera.forward(), EPSILON);
        assertEquals(135, camera.yaw(), 1.0E-4);
        assertEquals(-20, camera.pitch(), 1.0E-4);
    }

    @Test
    void findsTheEyeOfAViewThatAlsoTranslates() {
        // Legacy versions draw relative to the player's feet: the eye sits 1.62 above them, 4 back in third person.
        float[] rotation = TestCameras.rotation(180, 0, 1, 0);
        float[] translation = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, -1.62f, 4, 1};
        float[] view = TestCameras.multiply(rotation, translation);
        CameraFrame camera = new CameraFrame(100, 64, 100, view, TestCameras.perspective(70, 1, 0.05, 100), 70, 70);

        assertArrayEquals(new double[]{100, 65.62, 96}, camera.position(), EPSILON);
    }

    @Test
    void fovScaleUndoesAZoom() {
        assertEquals(1.0, TestCameras.looking(0, 0, 0, 0, 0, 70, 70, 1).fovScale(), EPSILON);
        assertEquals(Math.tan(Math.toRadians(15)) / Math.tan(Math.toRadians(35)),
                TestCameras.looking(0, 0, 0, 0, 0, 30, 70, 1).fovScale(), EPSILON);
        // A field of view that cannot be a real one leaves sizes alone.
        assertEquals(1.0, TestCameras.looking(0, 0, 0, 0, 0, 179.5, 70, 1).fovScale(), EPSILON);
    }
}
