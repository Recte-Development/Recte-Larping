package cc.recte.module.impl;

import cc.recte.module.impl.player.ChatHandEditor;
import cc.recte.module.impl.player.FirstPersonHands;
import cc.recte.module.impl.player.Transform;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static cc.recte.module.impl.SettingValues.number;
import static cc.recte.module.impl.SettingValues.set;
import static cc.recte.module.impl.player.Points.apply;
import static cc.recte.module.impl.player.Points.mirror;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class ViewModelTest {
    @Test
    void offsetsEachHandWithItsOwnSettings() {
        ViewModel viewModel = new ViewModel();
        set(viewModel, "Main X", 0.5);
        set(viewModel, "Main Y", -0.25);
        set(viewModel, "Off Z", -1);

        assertArrayEquals(new float[] {0.5f, -0.25f, 0}, apply(viewModel.offset(new Transform(), false, false), 0, 0, 0),
                1e-6f);
        assertArrayEquals(new float[] {0, 0, -1}, apply(viewModel.offset(new Transform(), true, false), 0, 0, 0), 1e-6f);
    }

    @Test
    void mirrorsTheLeftArmAcrossTheScreenCentre() {
        ViewModel viewModel = new ViewModel();
        set(viewModel, "Main X", 0.4);
        set(viewModel, "Main Y", 0.1);
        set(viewModel, "Main Z", -0.3);
        set(viewModel, "Main Pitch", 20);
        set(viewModel, "Main Yaw", 35);
        set(viewModel, "Main Roll", -50);
        set(viewModel, "Main Scale", 1.5);

        float[] point = {0.2f, -0.7f, 0.3f};
        for (int poseIndex = 0; poseIndex < 3; poseIndex++) {
            Transform right = pose(viewModel, poseIndex, false);
            Transform left = pose(viewModel, poseIndex, true);
            assertArrayEquals(mirror(apply(right, -point[0], point[1], point[2])),
                    apply(left, point[0], point[1], point[2]), 1e-5f);
        }
    }

    private static Transform pose(ViewModel viewModel, int index, boolean leftArm) {
        switch (index) {
            case 0:
                return viewModel.offset(new Transform(), false, leftArm);
            case 1:
                return viewModel.itemPose(new Transform(), false, leftArm);
            default:
                return viewModel.armPose(new Transform(), leftArm);
        }
    }

    @Test
    void turnsAndResizesTheBareArmAboutItsHand() {
        ViewModel viewModel = new ViewModel();
        set(viewModel, "Main Scale", 2);
        set(viewModel, "Main Pitch", 30);

        Transform pose = viewModel.armPose(new Transform(), false);

        assertArrayEquals(new float[] {-0.375f, 0.75f, 0}, apply(pose, -0.375f, 0.75f, 0), 1e-6f);
        float[] shoulder = apply(pose, -0.375f, 0, 0);
        assertEquals(1.5f, distance(shoulder, new float[] {-0.375f, 0.75f, 0}), 1e-5f);
    }

    private static float distance(float[] a, float[] b) {
        float dx = a[0] - b[0];
        float dy = a[1] - b[1];
        float dz = a[2] - b[2];
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    @ParameterizedTest(name = "speed {0}: {1} ticks -> {2}")
    @CsvSource({
            "1, 6, 6",
            "2, 6, 3",
            "0.25, 6, 24",
            "1.5, 7, 5",
            "3, 6, 2",
            "3, 4, 2",
    })
    void scalesTheSwingDurationAndKeepsTwoTicks(double speed, int vanillaTicks, int expected) {
        ViewModel viewModel = new ViewModel();
        set(viewModel, "Swing Speed", speed);

        assertEquals(expected, viewModel.swingDuration(vanillaTicks));
    }

    @Test
    void handHooksKeepVanillaWhileDisabled() {
        ViewModel viewModel = new ViewModel();
        set(viewModel, "Swing Speed", 2);

        assertNull(FirstPersonHands.handOffset(false, false));
        assertNull(FirstPersonHands.itemPose(false, false, 0));
        assertNull(FirstPersonHands.armPose(false));
        assertEquals(6, FirstPersonHands.swingDuration(6));

        viewModel.setEnabled(true);

        assertNotNull(FirstPersonHands.handOffset(false, false));
        assertEquals(3, FirstPersonHands.swingDuration(6));
    }

    @Test
    void editsItsHandsInChatOnlyWhileEnabledWithChatOpen() {
        ViewModel viewModel = new ViewModel();
        ViewModel.setChatOpen(true);
        assertNull(ViewModel.chatEditor());

        viewModel.setEnabled(true);
        ChatHandEditor editor = ViewModel.chatEditor();
        editor.bounds().beginFrame(1, 1, 256, 256);
        editor.bounds().add(false, false, 0.25f, -0.25f, -1);
        editor.bounds().add(false, false, 0.75f, -0.75f, -1);
        editor.mouseClicked(192, 192, 0);
        editor.mouseDragged(256, 192, 0);
        assertEquals(0.5, number(viewModel, "Main X"), 1e-9);

        ViewModel.setChatOpen(false);
        assertNull(ViewModel.chatEditor());
        ViewModel.setChatOpen(true);
        assertFalse(editor.isDragging());
        viewModel.setEnabled(false);
        assertNull(ViewModel.chatEditor());
    }
}
