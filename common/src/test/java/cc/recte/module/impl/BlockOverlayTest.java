package cc.recte.module.impl;

import cc.recte.module.impl.overlay.Accent;
import cc.recte.module.impl.world.SelectionShape;
import cc.recte.setting.Setting;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockOverlayTest {
    @Test
    void drawsNothingUntilTheFirstTargetHasFadedIn() {
        BlockOverlay overlay = new BlockOverlay();

        assertFalse(overlay.update(null, 0, 0, 0, 0));
        assertFalse(overlay.update(SelectionShape.box(0, 0, 0, 1, 1, 1), 5, 64, 5, 0));
        assertTrue(overlay.update(SelectionShape.box(0, 0, 0, 1, 1, 1), 5, 64, 5, 0.05));
    }

    @Test
    void fillFacesPointAwayFromTheBox() {
        BlockOverlay overlay = shown(SelectionShape.box(0, 0, 0, 1, 1, 1), 5, 64, 5);
        List<double[]> vertices = new ArrayList<double[]>();

        overlay.emitFill((x, y, z, argb) -> vertices.add(new double[]{x, y, z}));

        assertEquals(24, vertices.size());
        for (int i = 0; i < vertices.size(); i += 4) {
            double[] a = vertices.get(i);
            double[] b = vertices.get(i + 1);
            double[] c = vertices.get(i + 2);
            double[] normal = cross(minus(b, a), minus(c, a));
            double[] outward = minus(center(vertices.subList(i, i + 4)), new double[]{5.5, 64.5, 5.5});
            assertTrue(dot(normal, outward) > 0, "face " + i / 4 + " winds inward");
        }
    }

    @Test
    void fillSitsJustOutsideTheBlock() {
        BlockOverlay overlay = shown(SelectionShape.box(0, 0, 0, 1, 1, 1), 5, 64, 5);
        double[] min = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};

        overlay.emitFill((x, y, z, argb) -> {
            min[0] = Math.min(min[0], x);
            min[1] = Math.min(min[1], y);
            min[2] = Math.min(min[2], z);
        });

        assertEquals(4.998, min[0], 1e-9);
        assertEquals(63.998, min[1], 1e-9);
        assertEquals(4.998, min[2], 1e-9);
    }

    @Test
    void fillUsesTheFillOpacityOfTheColorAlpha() {
        BlockOverlay overlay = shown(SelectionShape.box(0, 0, 0, 1, 1, 1), 0, 0, 0);
        set(overlay, "Color Mode", "Custom");
        set(overlay, "Color", 0x80336699);
        List<Integer> colors = new ArrayList<Integer>();

        overlay.emitFill((x, y, z, argb) -> colors.add(argb));

        assertEquals(Math.round(0x80 * 0.15) << 24 | 0x336699, (int) colors.get(0));
    }

    @Test
    void themeModeFollowsTheInterfaceAccent() {
        BlockOverlay overlay = shown(SelectionShape.box(0, 0, 0, 1, 1, 1), 0, 0, 0);
        set(overlay, "Color", 0xFF336699);
        List<Integer> colors = new ArrayList<Integer>();

        overlay.emitFill((x, y, z, argb) -> colors.add(argb));

        assertEquals(Math.round(0xFF * 0.15) << 24 | Accent.PRIMARY & 0xFFFFFF, (int) colors.get(0));
    }

    @Test
    void fillOffWritesNothing() {
        BlockOverlay overlay = shown(SelectionShape.box(0, 0, 0, 1, 1, 1), 0, 0, 0);
        set(overlay, "Fill", false);
        List<Integer> colors = new ArrayList<Integer>();

        overlay.emitFill((x, y, z, argb) -> colors.add(argb));

        assertTrue(colors.isEmpty());
    }

    @Test
    void eachEdgeGetsACoreRibbonAndTwoHaloRibbons() {
        BlockOverlay overlay = shown(SelectionShape.box(0, 0, 0, 1, 1, 1), 0, 0, 0);
        List<double[]> vertices = new ArrayList<double[]>();

        overlay.emitEdges((x, y, z, argb) -> vertices.add(new double[]{x, y, z, argb}), 3, 4, 5);

        assertEquals(12 * 3 * 4, vertices.size());
        double[] coreStart = vertices.get(8);
        double[] coreEnd = vertices.get(11);
        assertEquals(0.015, length(minus(coreStart, coreEnd)), 1e-9);
        assertEquals(Math.round(255 * 0.85), (int) coreStart[3] >>> 24);
    }

    @Test
    void noGlowLeavesOnlyTheCoreRibbons() {
        BlockOverlay overlay = shown(SelectionShape.box(0, 0, 0, 1, 1, 1), 0, 0, 0);
        set(overlay, "Glow", 0.0);
        List<double[]> vertices = new ArrayList<double[]>();

        overlay.emitEdges((x, y, z, argb) -> vertices.add(new double[]{x, y, z}), 3, 4, 5);

        assertEquals(12 * 4, vertices.size());
    }

    @Test
    void glowSourceIsOneWideRibbonPerEdge() {
        BlockOverlay overlay = shown(SelectionShape.box(0, 0, 0, 1, 1, 1), 0, 0, 0);
        List<double[]> vertices = new ArrayList<double[]>();

        assertTrue(overlay.glows());
        overlay.emitGlow((x, y, z, argb) -> vertices.add(new double[]{x, y, z, argb}), 3, 4, 5);

        assertEquals(12 * 4, vertices.size());
        assertEquals(0.045, length(minus(vertices.get(0), vertices.get(3))), 1e-9);
        assertEquals(Math.round(255 * 0.85 * 1.5 * 0.25), (int) vertices.get(0)[3] >>> 24);
    }

    @Test
    void noGlowMeansNoBloom() {
        BlockOverlay overlay = shown(SelectionShape.box(0, 0, 0, 1, 1, 1), 0, 0, 0);

        set(overlay, "Glow", 0.0);

        assertFalse(overlay.glows());
    }

    @Test
    void inactiveFrameKeepsTheVanillaOutlineAndTheBoxFadesInAfter() {
        BlockOverlay overlay = new BlockOverlay();
        Object level = new Object();
        Object player = new Object();
        SelectionShape box = SelectionShape.box(0, 0, 0, 1, 1, 1);
        overlay.beginFrame(level, player, 0, 64, 0, true);
        overlay.update(box, 0, 0, 0, 0);
        assertTrue(overlay.update(box, 0, 0, 0, 1));

        assertFalse(overlay.beginFrame(level, player, 0, 64, 0, false));
        assertTrue(overlay.beginFrame(level, player, 0, 64, 0, true));

        assertFalse(overlay.update(box, 0, 0, 0, 1));
        assertTrue(overlay.update(box, 0, 0, 0, 1.05));
    }

    @Test
    void newLevelNewPlayerOrTeleportStartsOverButWalkingDoesNot() {
        Object level = new Object();
        Object player = new Object();

        assertTrue(stillShownAfter(level, player, level, player, 3));
        assertFalse(stillShownAfter(level, player, new Object(), player, 0));
        assertFalse(stillShownAfter(level, player, level, new Object(), 0));
        assertFalse(stillShownAfter(level, player, level, player, 9));
    }

    @Test
    void ribbonsFaceTheCamera() {
        BlockOverlay overlay = shown(SelectionShape.box(0, 0, 0, 1, 1, 1), 0, 0, 0);
        set(overlay, "Glow", 0.0);
        List<double[]> vertices = new ArrayList<double[]>();
        double[] camera = {0.5, 5, -3};

        overlay.emitEdges((x, y, z, argb) -> vertices.add(new double[]{x, y, z}), camera[0], camera[1], camera[2]);

        for (int i = 0; i < vertices.size(); i += 4) {
            double[] side = minus(vertices.get(i), vertices.get(i + 3));
            double[] edge = minus(vertices.get(i + 1), vertices.get(i));
            double[] toCamera = minus(camera, center(vertices.subList(i, i + 4)));
            assertEquals(0, dot(side, edge), 1e-9);
            assertEquals(0, dot(side, toCamera), 1e-9);
        }
    }

    /** Whether a box shown in the first frame is still drawn at once in a second frame that moved the camera. */
    private static boolean stillShownAfter(Object level, Object player, Object nextLevel, Object nextPlayer,
                                           double cameraMove) {
        BlockOverlay overlay = new BlockOverlay();
        SelectionShape box = SelectionShape.box(0, 0, 0, 1, 1, 1);
        overlay.beginFrame(level, player, 0, 64, 0, true);
        overlay.update(box, 0, 0, 0, 0);
        assertTrue(overlay.update(box, 0, 0, 0, 1));
        overlay.beginFrame(nextLevel, nextPlayer, cameraMove, 64, 0, true);
        return overlay.update(box, 0, 0, 0, 1);
    }

    private static BlockOverlay shown(SelectionShape shape, double x, double y, double z) {
        BlockOverlay overlay = new BlockOverlay();
        overlay.update(shape, x, y, z, 0);
        assertTrue(overlay.update(shape, x, y, z, 1));
        return overlay;
    }

    @SuppressWarnings("unchecked")
    private static <T> void set(BlockOverlay overlay, String name, T value) {
        for (Setting<?> setting : overlay.settings()) {
            if (setting.name().equals(name)) {
                ((Setting<T>) setting).set(value);
                return;
            }
        }
        throw new IllegalArgumentException("No setting " + name);
    }

    private static double[] minus(double[] a, double[] b) {
        return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    private static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static double length(double[] a) {
        return Math.sqrt(dot(a, a));
    }

    private static double[] center(List<double[]> points) {
        double[] sum = new double[3];
        for (double[] point : points) {
            for (int axis = 0; axis < 3; axis++) {
                sum[axis] += point[axis] / points.size();
            }
        }
        return sum;
    }
}
