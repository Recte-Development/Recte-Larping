package cc.recte.module.impl;

import cc.recte.module.impl.guiworld.CameraFrame;
import cc.recte.module.impl.guiworld.Homography;
import cc.recte.module.impl.guiworld.Pose;
import cc.recte.module.impl.guiworld.WorldView;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Ui3dTest {
    private static final int FIRST = 0;
    private static final int BACK = 1;
    private static final int FRONT = 2;
    private static final double[] INVENTORY = {152, 52, 328, 218};

    /** With Transition at 0 the transition takes a millisecond; this waits it out. */
    private static Ui3d settled() {
        Ui3d ui = new Ui3d();
        SettingValues.set(ui, "Transition", 0);
        return ui;
    }

    private static void waitOut() throws InterruptedException {
        Thread.sleep(5);
    }

    @Test
    void appliesToTheInventoryOrEveryContainer() {
        Ui3d ui = new Ui3d();
        assertTrue(ui.appliesTo(true, true));
        assertFalse(ui.appliesTo(true, false));
        assertFalse(ui.appliesTo(false, true));

        SettingValues.set(ui, "Screens", "All Containers");
        assertTrue(ui.appliesTo(true, false));
    }

    @Test
    void takesTheViewToThirdPersonAndGivesItBack() throws InterruptedException {
        Ui3d ui = settled();

        assertEquals(BACK, ui.updateCamera(true, true, FIRST));
        assertTrue(ui.isEngaged());
        assertEquals(Ui3d.KEEP, ui.updateCamera(true, true, BACK));

        ui.updateCamera(true, false, BACK);
        waitOut();
        assertEquals(FIRST, ui.updateCamera(true, false, BACK));
        assertFalse(ui.isEngaged());
    }

    @Test
    void thePerspectiveKeyLeavesTheViewToThePlayer() {
        Ui3d ui = settled();
        ui.updateCamera(true, true, FIRST);

        assertEquals(Ui3d.KEEP, ui.updateCamera(true, true, FRONT));
        assertFalse(ui.isEngaged());
        assertEquals(0.0, ui.progress(false), 1.0E-9);
    }

    @Test
    void aViewThatBecomesUnavailableIsHandedBackAtOnce() {
        Ui3d ui = settled();
        ui.updateCamera(true, true, FRONT);

        assertEquals(FRONT, ui.updateCamera(false, true, BACK));
        assertFalse(ui.isEngaged());
    }

    @Test
    void turningTheModuleOffHandsTheViewBack() {
        Ui3d ui = settled();
        ui.setEnabled(true);
        ui.updateCamera(true, true, FIRST);
        assertEquals(Ui3d.KEEP, Ui3d.releaseInactive(BACK));

        ui.setEnabled(false);
        assertEquals(FIRST, Ui3d.releaseInactive(BACK));
        assertEquals(Ui3d.KEEP, Ui3d.releaseInactive(BACK));
    }

    @Test
    void theMenuTurnsOntoItsSideOfTheScreen() throws InterruptedException {
        Ui3d ui = settled();
        assertNull(ui.warp(true, null, INVENTORY, 480, 270));
        ui.updateCamera(true, true, FIRST);
        ui.progress(true);
        waitOut();

        Homography right = ui.warp(true, null, INVENTORY, 480, 270);
        double[] bounds = right.bounds(INVENTORY[0], INVENTORY[1], INVENTORY[2], INVENTORY[3]);
        assertEquals(0.76 * 270, bounds[3] - bounds[1], 1.0E-6);
        assertEquals(135, (bounds[1] + bounds[3]) / 2, 1.0E-6);
        assertEquals(0.71 * 480, (bounds[0] + bounds[2]) / 2, 1.0E-6);
        // Turned toward the middle: the edge nearer the middle is the farther one, so it is drawn shorter.
        double[] nearMiddle = right.bounds(INVENTORY[0], INVENTORY[1], INVENTORY[0] + 1, INVENTORY[3]);
        double[] farSide = right.bounds(INVENTORY[2] - 1, INVENTORY[1], INVENTORY[2], INVENTORY[3]);
        assertTrue(nearMiddle[3] - nearMiddle[1] < farSide[3] - farSide[1]);

        SettingValues.set(ui, "Side", "Left");
        Homography left = ui.warp(true, null, INVENTORY, 480, 270);
        double[] leftBounds = left.bounds(INVENTORY[0], INVENTORY[1], INVENTORY[2], INVENTORY[3]);
        assertEquals(0.29 * 480, (leftBounds[0] + leftBounds[2]) / 2, 1.0E-6);
    }

    @Test
    void aWideMenuIsKeptOnItsHalfOfTheScreen() throws InterruptedException {
        Ui3d ui = settled();
        ui.updateCamera(true, true, FIRST);
        ui.progress(true);
        waitOut();
        double[] wide = {0, 100, 480, 170};

        double[] bounds = ui.warp(true, wide, INVENTORY, 480, 270).bounds(0, 100, 480, 170);
        assertEquals(480 * 0.5 - 8, bounds[2] - bounds[0], 1.0E-6);
        assertTrue(bounds[2] <= 480 - 8 + 1.0E-6);
    }

    @Test
    void theBackdropFadesUnlessKept() throws InterruptedException {
        Ui3d ui = settled();
        ui.updateCamera(true, true, FIRST);
        ui.progress(true);
        waitOut();
        assertEquals(0f, ui.backdropOpacity(true), 1.0E-6f);
        assertEquals(0x80101010, Ui3d.backdropTop(0.666f));

        SettingValues.set(ui, "Dim Background", true);
        assertEquals(1f, ui.backdropOpacity(true), 1.0E-6f);
    }

    @Test
    void theHudHidesOnlyWithShowHudOff() {
        Ui3d ui = settled();
        ui.updateCamera(true, true, FIRST);
        assertFalse(ui.hidesHud(true));

        SettingValues.set(ui, "Show HUD", false);
        assertTrue(ui.hidesHud(true));
        assertFalse(ui.hidesHud(false));
    }

    @Test
    void thePlayerTurnsAsPlayerFacingSays() throws InterruptedException {
        Ui3d ui = settled();
        ui.updateCamera(true, true, FIRST);
        ui.progress(true);
        waitOut();
        double[] eye = {0, 65.62, 0};
        double[] camera = {0.5, 65.62, -1.1};
        assertNull(ui.lookTarget(true, 30, eye, camera));

        SettingValues.set(ui, "Player Facing", "Custom");
        SettingValues.set(ui, "Player Turn", 90);
        assertArrayEquals(new float[]{120, Float.NaN, 1}, ui.lookTarget(true, 30, eye, camera), 1.0E-5f);

        SettingValues.set(ui, "Player Facing", "Camera");
        float[] target = ui.lookTarget(true, 30, eye, camera);
        assertEquals((float) Math.toDegrees(Math.atan2(-0.5, -1.1)), target[0], 1.0E-4f);
        assertEquals(0f, target[1], 1.0E-4f);
    }

    @Test
    void turnsTakeTheShortWayRound() {
        float[] target = {-170, 10, 0.5f};

        assertEquals(175f, Ui3d.turnToward(160, target), 1.0E-4f);
        assertEquals(5f, Ui3d.tiltToward(0, target), 1.0E-4f);
        assertEquals(-170f, Ui3d.wrapDegrees(190), 1.0E-4f);
        assertEquals(0f, Ui3d.tiltToward(0, new float[]{0, Float.NaN, 1}), 1.0E-6f);
    }

    @Test
    void theCameraEasesToTheShoulderAndStopsShortOfWalls() throws InterruptedException {
        Ui3d ui = settled();
        ui.updateCamera(true, true, FIRST);
        ui.progress(true);
        waitOut();
        double[] feet = {0, 64, 0};

        Pose open = ui.cameraPose(true, new double[]{0, 65.62, 0}, 0, 0, feet, 1.62, 1.8, 1, 0, Walls.NONE);
        double[] behind = Pose.forward(0, 3);
        double back = 1.1;
        assertEquals(0 - behind[0] * back - 0.5, open.x, 1.0E-6);
        assertEquals(64 + 1.08 + 0.1 - behind[1] * back, open.y, 1.0E-6);
        assertEquals(0 - behind[2] * back, open.z, 1.0E-6);
        assertEquals(3.0, open.pitch, 1.0E-6);

        Pose walled = ui.cameraPose(true, new double[]{0, 65.62, 0}, 0, 0, feet, 1.62, 1.8, 1, 0, new Walls(0.5));
        double length = Math.sqrt(sq(behind[0] * back + 0.5) + sq(behind[1] * back) + sq(behind[2] * back));
        double pivotY = 64 + 1.08 + 0.1;
        double reach = Math.sqrt(sq(walled.x) + sq(walled.y - pivotY) + sq(walled.z));
        assertEquals(0.3, reach, 1.0E-6);
        assertTrue(length > 0.5);
    }

    @Test
    void thePlayerIsLeftOutWhileTheCameraIsInsideItsHead() throws InterruptedException {
        Ui3d ui = new Ui3d();
        double[] feet = {0, 64, 0};
        ui.updateCamera(true, true, FIRST);

        Pose leaving = ui.cameraPose(true, new double[]{0, 65.62, 0}, 0, 0, feet, 1.62, 1.8, 1, 0, Walls.NONE);
        assertTrue(leaving.distanceTo(0, 65.62, 0) < 0.1);
        assertTrue(ui.hidesPlayer());

        SettingValues.set(ui, "Transition", 0);
        ui.updateCamera(true, false, BACK);
        ui.updateCamera(true, true, BACK);
        waitOut();
        ui.cameraPose(true, new double[]{0, 65.62, 0}, 0, 0, feet, 1.62, 1.8, 1, 0, Walls.NONE);
        assertFalse(ui.hidesPlayer());
    }

    private static double sq(double value) {
        return value * value;
    }

    /** A world whose clips all hit at the same distance. */
    private static final class Walls implements WorldView {
        static final Walls NONE = new Walls(Double.POSITIVE_INFINITY);
        private final double hit;

        Walls(double hit) {
            this.hit = hit;
        }

        @Override
        public double clip(double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
            return hit;
        }

        @Override
        public boolean isReady() {
            return true;
        }

        @Override
        public Object level() {
            return this;
        }

        @Override
        public boolean isWorldFocused() {
            return true;
        }

        @Override
        public boolean isHudHidden() {
            return false;
        }

        @Override
        public CameraFrame camera() {
            return null;
        }

        @Override
        public double crosshairDistance() {
            return Double.POSITIVE_INFINITY;
        }

        @Override
        public int guiWidth() {
            return 480;
        }

        @Override
        public int guiHeight() {
            return 270;
        }

        @Override
        public int guiScale() {
            return 4;
        }
    }
}
