package cc.recte.module.impl;

import cc.recte.module.impl.overlay.RecordingRenderer;
import cc.recte.module.impl.player.ChatHandEditor;
import cc.recte.module.impl.player.HandBounds;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static cc.recte.module.impl.SettingValues.number;
import static cc.recte.module.impl.SettingValues.set;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatHandEditorTest {
    private long now;
    private final ViewModel viewModel = new ViewModel();
    private final HandBounds bounds = new HandBounds(() -> now);
    private final ChatHandEditor editor = new ChatHandEditor(viewModel, bounds);
    private final RecordingRenderer renderer = new RecordingRenderer();

    // A 256 pixel square GUI at depth 1, where a pixel is 1/128 of a view unit.
    @BeforeEach
    void beginFrame() {
        bounds.beginFrame(1, 1, 256, 256);
    }

    /** A hand covering 64 pixels square from 160, 160, or from 32, 160 on the left of the screen. */
    private void draw(boolean offhand, boolean leftArm) {
        float side = leftArm ? -1 : 1;
        bounds.add(offhand, leftArm, side * 0.25f, -0.25f, -1);
        bounds.add(offhand, leftArm, side * 0.75f, -0.75f, -1);
    }

    private void select() {
        assertTrue(editor.mouseClicked(192, 192, 0));
        assertTrue(editor.mouseReleased(0));
    }

    @Test
    void draggingAHandMovesItWithThePointer() {
        draw(false, false);

        assertTrue(editor.mouseClicked(192, 192, 0));
        assertTrue(editor.mouseDragged(256, 160, 0));

        assertEquals(0.5, number(viewModel, "Main X"), 1e-9);
        assertEquals(0.25, number(viewModel, "Main Y"), 1e-9);
    }

    @Test
    void draggingAHandOnTheLeftOfTheScreenRightMovesItInward() {
        draw(false, true);

        editor.mouseClicked(64, 192, 0);
        editor.mouseDragged(128, 192, 0);

        assertEquals(-0.5, number(viewModel, "Main X"), 1e-9);
    }

    @Test
    void draggingTheOffhandLeavesTheMainHand() {
        draw(false, false);
        draw(true, true);

        editor.mouseClicked(64, 192, 0);
        editor.mouseDragged(32, 192, 0);

        assertEquals(0.25, number(viewModel, "Off X"), 1e-9);
        assertEquals(0, number(viewModel, "Main X"), 1e-9);
    }

    @Test
    void aDragTakesEveryClickUntilTheLeftButtonComesUp() {
        draw(false, false);
        editor.mouseClicked(192, 192, 0);

        assertTrue(editor.mouseClicked(0, 0, 0));
        assertFalse(editor.mouseReleased(1));
        assertTrue(editor.mouseReleased(0));
        assertFalse(editor.mouseDragged(256, 192, 0));
        assertFalse(editor.mouseReleased(0));
        assertEquals(0, number(viewModel, "Main X"), 1e-9);
    }

    @Test
    void rightClickResetsSizeAndPositionButNotRotation() {
        set(viewModel, "Main Scale", 1.5);
        set(viewModel, "Main X", 0.3);
        set(viewModel, "Main Y", 0.2);
        set(viewModel, "Main Z", -0.5);
        set(viewModel, "Main Pitch", 20);
        draw(false, false);

        assertTrue(editor.mouseClicked(192, 192, 1));

        assertEquals(1, number(viewModel, "Main Scale"), 1e-9);
        assertEquals(0, number(viewModel, "Main X"), 1e-9);
        assertEquals(0, number(viewModel, "Main Y"), 1e-9);
        assertEquals(0, number(viewModel, "Main Z"), 1e-9);
        assertEquals(20, number(viewModel, "Main Pitch"), 1e-9);
    }

    @Test
    void scrollingOverTheSelectedHandResizesItAWholeNotchAtATime() {
        draw(false, false);
        select();

        assertTrue(editor.mouseScrolled(192, 192, 1));
        assertEquals(1.05, number(viewModel, "Main Scale"), 1e-9);
        assertTrue(editor.mouseScrolled(192, 192, 0.5f));
        assertEquals(1.05, number(viewModel, "Main Scale"), 1e-9);
        editor.mouseScrolled(192, 192, 0.5f);
        assertEquals(1.1, number(viewModel, "Main Scale"), 1e-9);
        editor.mouseScrolled(192, 192, -2);
        assertEquals(1, number(viewModel, "Main Scale"), 1e-9);
    }

    @Test
    void leavesScrollingToTheChatAwayFromTheSelectedHand() {
        draw(false, false);

        assertFalse(editor.mouseScrolled(192, 192, 1));
        select();
        assertFalse(editor.mouseScrolled(10, 10, 1));
        assertEquals(1, number(viewModel, "Main Scale"), 1e-9);
    }

    @Test
    void clickingAwayFromTheHandsDropsTheSelection() {
        draw(false, false);
        select();

        assertFalse(editor.mouseClicked(10, 10, 0));
        assertFalse(editor.mouseScrolled(192, 192, 1));
    }

    @Test
    void leavesOtherButtonsAndUndrawnHandsToTheChat() {
        draw(false, false);
        assertFalse(editor.mouseClicked(192, 192, 2));

        now = 250_000_001L;
        assertFalse(editor.mouseClicked(192, 192, 0));
    }

    @Test
    void labelsTheHandUnderThePointerWithItsSize() {
        set(viewModel, "Main Scale", 1.25);
        draw(false, false);

        editor.paint(renderer, 192, 192, false);

        assertText("Main hand 1.25x", 160, 147, 10, 0xB0FFFFFF);
        assertEquals(1, renderer.calls("text").size());
    }

    @Test
    void explainsTheGesturesOverTheSelectedHand() {
        draw(false, false);
        select();

        editor.paint(renderer, 0, 0, false);

        assertText("Main hand 1.00x", 160, 147, 10, 0xFFFFFFFF);
        assertText("Drag to move, scroll to resize, right-click to reset", 160, 136, 9, 0x9AFFFFFF);
    }

    @Test
    void labelsAHandAtTheTopOfTheScreenBelowIt() {
        bounds.add(false, false, 0.25f, 0.9375f, -1);
        bounds.add(false, false, 0.75f, 0.75f, -1);
        editor.mouseClicked(192, 20, 0);
        editor.mouseReleased(0);

        editor.paint(renderer, 0, 0, false);

        assertText("Main hand 1.00x", 160, 35, 10, 0xFFFFFFFF);
        assertText("Drag to move, scroll to resize, right-click to reset", 160, 46, 9, 0x9AFFFFFF);
    }

    @Test
    void outlinesEveryHandAndBrightensTheOneUnderThePointer() {
        draw(false, false);
        draw(true, true);

        editor.paint(renderer, 192, 192, false);

        List<RecordingRenderer.Call> outlines = renderer.calls("roundedOutline");
        assertEquals(2, outlines.size());
        assertOutline(outlines.get(0), 160, 0xC8FFFFFF);
        assertOutline(outlines.get(1), 32, 0x60FFFFFF);
    }

    @Test
    void outlinesTheSelectedHandInTheAccent() {
        draw(false, false);
        select();

        editor.paint(renderer, 0, 0, false);

        assertOutline(renderer.calls("roundedOutline").get(0), 160, Colors.withAlpha(Theme.accent(), 0.95));
    }

    @Test
    void labelsNothingUnderThePointerOverTheChat() {
        draw(false, false);

        editor.paint(renderer, 192, 192, true);

        assertTrue(renderer.calls("text").isEmpty());
    }

    @Test
    void dropsTheHintWhileDragging() {
        draw(false, false);
        editor.mouseClicked(192, 192, 0);

        editor.paint(renderer, 192, 192, false);

        assertEquals(1, renderer.calls("text").size());
    }

    private void assertText(String text, float x, float y, float size, int argb) {
        List<RecordingRenderer.Call> calls = renderer.texts(text);
        assertEquals(1, calls.size(), text);
        RecordingRenderer.Call call = calls.get(0);
        assertEquals(x, call.x * call.scale, 1e-3);
        assertEquals(y, call.y * call.scale, 1e-3);
        assertEquals(size / 9, call.scale, 1e-6);
        assertEquals(argb, call.argb);
    }

    private static void assertOutline(RecordingRenderer.Call call, float left, int argb) {
        assertEquals(left, call.x, 0);
        assertEquals(160, call.y, 0);
        assertEquals(64, call.width, 0);
        assertEquals(64, call.height, 0);
        assertEquals(argb, call.argb);
    }
}
