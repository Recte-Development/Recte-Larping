package cc.recte.module.impl.guiworld;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PoseTest {
    private static final double EPSILON = 1.0E-6;

    @Test
    void yawZeroLooksSouthAndYawNinetyWest() {
        assertArrayEquals(new double[]{0, 0, 1}, Pose.forward(0, 0), EPSILON);
        assertArrayEquals(new double[]{-1, 0, 0}, Pose.forward(90, 0), EPSILON);
        assertArrayEquals(new double[]{0, -1, 0}, Pose.forward(0, 90), EPSILON);
    }

    @Test
    void rightUpAndForwardAreOrthonormal() {
        Pose pose = new Pose(0, 0, 0, 37, -22);
        double[] forward = pose.forward();
        double[] right = pose.right();
        double[] up = pose.up();

        assertEquals(0, dot(forward, right), EPSILON);
        assertEquals(0, dot(forward, up), EPSILON);
        assertEquals(0, dot(right, up), EPSILON);
        assertEquals(1, dot(up, up), EPSILON);
        // Facing south, right is west and up is up.
        assertArrayEquals(new double[]{-1, 0, 0}, new Pose(0, 0, 0, 0, 0).right(), EPSILON);
        assertArrayEquals(new double[]{0, 1, 0}, new Pose(0, 0, 0, 0, 0).up(), EPSILON);
    }

    @Test
    void aheadLimitsThePitch() {
        Pose pose = Pose.ahead(0, 64, 0, 0, 89, 2);

        assertEquals(Pose.MAX_PITCH, pose.pitch, EPSILON);
        assertArrayEquals(new double[]{0, 64 - 2 * Math.sin(Math.toRadians(70)), 2 * Math.cos(Math.toRadians(70))},
                new double[]{pose.x, pose.y, pose.z}, EPSILON);
    }

    @Test
    void facingAwayPointsFromTheViewer() {
        Pose pose = Pose.facingAway(3, 0, 0, 0, 0, 0);

        assertEquals(-90, pose.yaw, EPSILON);
        assertTrue(pose.facesViewerAt(0, 0, 0));
        assertFalse(pose.facesViewerAt(6, 0, 0));
        assertEquals(3, pose.distanceTo(0, 0, 0), EPSILON);
    }

    @Test
    void holdingPutsTheHeldPointOnTheRay() {
        double[] ray = Pose.forward(30, 10);
        Pose pose = Pose.holding(1, 2, 3, ray, 4, 0.5, -0.25);
        double[] held = pose.point(0.5, -0.25);

        assertArrayEquals(new double[]{1 + ray[0] * 4, 2 + ray[1] * 4, 3 + ray[2] * 4}, held, 1.0E-4);
        assertTrue(pose.facesViewerAt(1, 2, 3));
    }

    @Test
    void aPanelStraightAheadIsCenteredAndUpright() {
        CameraFrame camera = TestCameras.looking(0, 64, 0, 0, 0, 70, 70, 16.0 / 9.0);
        Pose pose = Pose.ahead(0, 64, 0, 0, 0, 2);
        Homography projection = pose.projection(0.01, 240, 135, camera.originX, camera.originY, camera.originZ,
                camera.viewProjection(), 480, 270);

        assertArrayEquals(new double[]{240, 135}, projection.forward(240, 135), EPSILON);
        double[] right = projection.forward(340, 135);
        double[] below = projection.forward(240, 185);
        assertTrue(right[0] > 240, "x " + right[0]);
        assertEquals(135, right[1], EPSILON);
        assertTrue(below[1] > 135, "y " + below[1]);
        // One block high at two blocks away fills tan-based share of the view: 1 / (2 tan 35 deg) of the height.
        double[] top = projection.forward(240, 85);
        double[] bottom = projection.forward(240, 185);
        assertEquals(270 / (2 * 2 * Math.tan(Math.toRadians(35))), bottom[1] - top[1], 1.0E-3);
    }

    @Test
    void theInverseFindsWhereTheCenterOfTheScreenPointsOnAnOffsetPanel() {
        CameraFrame camera = TestCameras.looking(0, 64, 0, 0, 0, 70, 70, 16.0 / 9.0);
        // The panel's center is a quarter block to the viewer's left of the view line.
        Pose pose = new Pose(0.25, 64, 2, 0, 0);
        Homography projection = pose.projection(0.01, 240, 135, camera.originX, camera.originY, camera.originZ,
                camera.viewProjection(), 480, 270);

        double[] pointed = projection.inverse(240, 135);
        assertArrayEquals(new double[]{240 + 25, 135}, pointed, 1.0E-4);
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }
}
