package cc.recte.module.impl.camera;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CameraFrameTest {
    private static final float WIDTH = 400;
    private static final float HEIGHT = 300;

    @Test
    void aPointStraightAheadLandsInTheCenter() {
        float[] out = new float[2];
        assertTrue(frame(0, 0, 0).project(0, 0, -10, WIDTH, HEIGHT, out));
        assertArrayEquals(new float[] {200, 150}, out, 1e-4f);
    }

    @Test
    void pointsRightAndUpMoveRightAndTowardTheTop() {
        float[] out = new float[2];
        CameraFrame frame = frame(0, 0, 0);

        frame.project(5, 0, -10, WIDTH, HEIGHT, out);
        assertArrayEquals(new float[] {300, 150}, out, 1e-4f);
        frame.project(0, 5, -10, WIDTH, HEIGHT, out);
        assertArrayEquals(new float[] {200, 75}, out, 1e-4f);
    }

    @Test
    void pointsAreTakenRelativeToTheOrigin() {
        float[] out = new float[2];
        assertTrue(frame(100, 64, -30).project(105, 64, -40, WIDTH, HEIGHT, out));
        assertArrayEquals(new float[] {300, 150}, out, 1e-4f);
    }

    @Test
    void pointsBehindTheCameraOrPastTheEdgesAreNotOnScreen() {
        float[] out = new float[2];
        CameraFrame frame = frame(0, 0, 0);

        assertFalse(frame.project(0, 0, 10, WIDTH, HEIGHT, out));
        assertFalse(frame.project(0, 0, 0, WIDTH, HEIGHT, out));
        assertFalse(frame.project(20, 0, -10, WIDTH, HEIGHT, out));
        assertFalse(frame.project(0, -11, -10, WIDTH, HEIGHT, out));
    }

    @Test
    void pointsBeyondTheFarPlaneStillProject() {
        float[] out = new float[2];
        assertTrue(frame(0, 0, 0).project(0, 0, -500, WIDTH, HEIGHT, out));
        assertArrayEquals(new float[] {200, 150}, out, 1e-3f);
    }

    @Test
    void distancesAreFromTheEye() {
        CameraFrame frame = frame(0, 0, 0);
        frame.cameraX = 1;
        frame.cameraY = 2;
        frame.cameraZ = 3;

        assertEquals(5, frame.distance(4, 6, 3), 1e-9);
    }

    /** Looking down -Z from the origin with a 90 degree square view, near 0.05 and far 50, as OpenGL builds it. */
    private static CameraFrame frame(double originX, double originY, double originZ) {
        CameraFrame frame = new CameraFrame();
        frame.originX = originX;
        frame.originY = originY;
        frame.originZ = originZ;
        float near = 0.05f;
        float far = 50;
        float[] m = frame.viewProjection;
        m[0] = 1;
        m[5] = 1;
        m[10] = (far + near) / (near - far);
        m[11] = -1;
        m[14] = 2 * far * near / (near - far);
        return frame;
    }
}
