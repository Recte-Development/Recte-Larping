package cc.recte.module.impl;

import cc.recte.module.impl.player.FirstPersonHands;
import cc.recte.module.impl.player.Transform;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.Setting;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static cc.recte.module.impl.SettingValues.set;
import static cc.recte.module.impl.player.Points.apply;
import static cc.recte.module.impl.player.Points.mirror;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SwingAnimationTest {
    private static final float[][] POINTS = {{0, 0, 0}, {0.3f, -0.2f, 0.5f}, {-0.4f, 0.6f, -0.1f}};

    @ParameterizedTest(name = "progress {0}")
    @ValueSource(floats = {0, 0.1f, 0.35f, 0.5f, 0.8f, 1})
    void module8MatchesVanillasSwingWithoutTheEquipDip(float progress) {
        SwingAnimation swing = linearSwing("Module 8");
        for (int side = -1; side <= 1; side += 2) {
            assertMatrixEquals(vanillaSwing(side, progress), swing.swing(new Transform(), side < 0, progress));
        }
    }

    /** ItemInHandRenderer.applyItemArmTransform at equip progress 0, then swingArm. */
    private static Transform vanillaSwing(int side, float progress) {
        float rootSine = (float) Math.sin(Math.sqrt(progress) * Math.PI);
        return new Transform()
                .translate(side * 0.56f, -0.52f, -0.72f)
                .translate(side * -0.4f * rootSine, 0.2f * (float) Math.sin(Math.sqrt(progress) * 2 * Math.PI),
                        -0.2f * (float) Math.sin(progress * Math.PI))
                .rotateY(side * (45 - 20 * (float) Math.sin(progress * progress * Math.PI)))
                .rotateZ(side * rootSine * -20)
                .rotateX(rootSine * -80)
                .rotateY(side * -45);
    }

    @Test
    void everyPresetMirrorsForTheLeftArm() {
        SwingAnimation swing = new SwingAnimation();
        set(swing, "Down Strength", 0.4);
        for (String preset : presets(swing)) {
            set(swing, "Swing", preset);
            for (float progress : new float[] {0, 0.3f, 0.7f, 1}) {
                Transform right = swing.swing(new Transform(), false, progress);
                Transform left = swing.swing(new Transform(), true, progress);
                for (float[] point : POINTS) {
                    assertArrayEquals(mirror(apply(right, -point[0], point[1], point[2])),
                            apply(left, point[0], point[1], point[2]), 1e-5f, preset + " at " + progress);
                }
            }
        }
    }

    private static Iterable<String> presets(SwingAnimation swing) {
        for (Setting<?> setting : swing.settings()) {
            if (setting.name().equals("Swing")) {
                return ((ModeSetting) setting).options();
            }
        }
        throw new IllegalStateException("No Swing setting");
    }

    @Test
    void smoothMotionBlendsTowardCubicEasing() {
        SwingAnimation swing = new SwingAnimation();
        set(swing, "Swing", "Mode 5");
        set(swing, "Smooth Amount", 1.0);

        // A cubic ease-in at a quarter of the swing has covered a sixteenth of it.
        assertMatrixEquals(new Transform().translate(0.56f, -0.52f, -0.72f).rotateX(-360 / 16f),
                swing.swing(new Transform(), false, 0.25f));
    }

    @Test
    void triangleTurnsAThirdPerSwingWithoutSnappingBackWhenOneStarts() {
        SwingAnimation swing = linearSwing("Triangle");

        assertMatrixEquals(triangle(0, 0), swing.swing(new Transform(), false, 0));
        assertMatrixEquals(triangle(0.5f, 60), swing.swing(new Transform(), false, 0.5f));
        assertMatrixEquals(triangle(0, 120), swing.swing(new Transform(), false, 0));
        assertMatrixEquals(triangle(0.04f, 124.8f), swing.swing(new Transform(), false, 0.04f));
        assertMatrixEquals(triangle(0, 240), swing.swing(new Transform(), false, 0));

        set(swing, "Swing", "Module 1");
        set(swing, "Swing", "Triangle");
        assertMatrixEquals(triangle(0, 0), swing.swing(new Transform(), false, 0));
    }

    private static Transform triangle(float progress, float angle) {
        float sine = (float) Math.sin(progress * Math.PI);
        return new Transform().translate(0.56f, -0.52f, -0.72f)
                .translate(0, 0.02f * sine, -0.25f * 0.35f * sine)
                .rotateY(45).rotateX(-angle).rotateZ(10 * sine).rotateY(-45);
    }

    @Test
    void item360IntegratesSpeedOverGameTime() {
        SwingAnimation swing = new SwingAnimation();
        set(swing, "Spin Axis", "Y");
        set(swing, "Spin Speed", 2.0);

        assertSpin(0, swing.spin(new Transform(), 100));
        assertSpin(180, swing.spin(new Transform(), 120));
        set(swing, "Spin Speed", 4.0);
        assertSpin(360, swing.spin(new Transform(), 130));
        assertSpin(360, swing.spin(new Transform(), 130));
        assertSpin(360, swing.spin(new Transform(), 10));
        assertSpin(90, swing.spin(new Transform(), 15));
    }

    private static void assertSpin(float degrees, Transform spin) {
        double radians = Math.toRadians(degrees);
        assertArrayEquals(new float[] {(float) Math.cos(radians), 0, (float) -Math.sin(radians)},
                apply(spin, 1, 0, 0), 1e-5f);
    }

    @Test
    void handHooksCombineSlowWithViewModelSpeedAndSpareTheOffhand() {
        SwingAnimation swing = new SwingAnimation();
        ViewModel viewModel = new ViewModel();
        set(swing, "Slow", true);
        set(swing, "Speed", 12.0);
        set(viewModel, "Swing Speed", 2.0);

        assertFalse(FirstPersonHands.replacesSwing(false));
        assertEquals(6, FirstPersonHands.swingDuration(6));
        assertNull(FirstPersonHands.itemPose(false, false, 0));

        swing.setEnabled(true);
        set(swing, "Item 360", true);

        assertTrue(FirstPersonHands.replacesSwing(false));
        assertFalse(FirstPersonHands.replacesSwing(true));
        assertEquals(12, FirstPersonHands.swingDuration(6));
        viewModel.setEnabled(true);
        assertEquals(6, FirstPersonHands.swingDuration(6));
        assertNotNull(FirstPersonHands.itemPose(true, false, 0));
    }

    /** The preset with progress passed through unshaped. */
    private static SwingAnimation linearSwing(String preset) {
        SwingAnimation swing = new SwingAnimation();
        set(swing, "Swing", preset);
        set(swing, "Smooth Motion", false);
        return swing;
    }

    private static void assertMatrixEquals(Transform expected, Transform actual) {
        for (int row = 0; row < 4; row++) {
            for (int column = 0; column < 4; column++) {
                assertEquals(expected.get(row, column), actual.get(row, column), 1e-5f,
                        "element " + row + ", " + column);
            }
        }
    }
}
