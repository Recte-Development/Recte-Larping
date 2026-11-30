package cc.recte.module.impl.overlay;

import cc.recte.platform.FontRole;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModuleListTest {
    private static final long FRAME = 1_000_000_000L / 60;
    private static final long START = 1_000_000_000L;
    private static final List<String> NONE = Collections.emptyList();

    @Test
    void cardColumnsHoldAsManyRowsAsTheScreenHeightAllows() {
        assertEquals(15, ModuleList.cardRowsPerColumn(270, 0.7f));
        assertEquals(3, ModuleList.cardRowsPerColumn(100, 0.7f));
        assertEquals(1, ModuleList.cardRowsPerColumn(40, 0.7f));
        assertEquals(3, ModuleList.cardRowsPerColumn(270, 2f), "a bigger list wraps sooner");
    }

    @Test
    void cardRowsOpenOverAFewFramesAndCloseAfterTheModuleTurnsOff() {
        ModuleList list = new ModuleList();
        long now = START;

        assertEquals(38, textAlpha(card(list, Collections.singletonList("HUD"), now), "HUD"));
        for (int frame = 0; frame < 40; frame++) {
            now += FRAME;
            card(list, Collections.singletonList("HUD"), now);
        }
        assertEquals(255, textAlpha(card(list, Collections.singletonList("HUD"), now += FRAME), "HUD"));

        for (int frame = 1; frame < 18; frame++) {
            card(list, NONE, now += FRAME);
        }
        RecordingRenderer closing = card(list, NONE, now += FRAME);
        assertTrue(textAlpha(closing, "HUD") > 0);
        assertEquals(1, closing.texts("0").size());

        assertTrue(card(list, NONE, now + FRAME).texts("HUD").isEmpty());
    }

    @Test
    void cardRowsAreSortedIgnoringCase() {
        ModuleList list = new ModuleList();

        RecordingRenderer renderer = card(list, Arrays.asList("beta", "Alpha", "gamma"), START);

        float alpha = screenY(renderer.texts("Alpha").get(0));
        float beta = screenY(renderer.texts("beta").get(0));
        float gamma = screenY(renderer.texts("gamma").get(0));
        assertTrue(alpha < beta && beta < gamma);
    }

    @Test
    void rowsOnTheRightHalfStepFromTheRightEdgeWidestFirst() {
        RecordingRenderer renderer = new RecordingRenderer();

        new ModuleList().drawRows(canvas(renderer), Arrays.asList("HUD", "Click Pulse"));

        List<RecordingRenderer.Call> pills = renderer.calls("rect");
        List<RecordingRenderer.Call> bars = renderer.calls("verticalGradient");
        assertEquals(2, pills.size());
        assertTrue(pills.get(0).width > pills.get(1).width);
        assertTrue(pills.get(0).y < pills.get(1).y);
        float right = pills.get(0).x + pills.get(0).width;
        assertEquals(right, pills.get(1).x + pills.get(1).width, 1e-4);
        for (RecordingRenderer.Call bar : bars) {
            assertEquals(right, bar.x + bar.width, 1e-4);
        }
    }

    private static RecordingRenderer card(ModuleList list, List<String> enabled, long nanos) {
        RecordingRenderer renderer = new RecordingRenderer();
        list.drawCard(canvas(renderer), enabled, nanos);
        return renderer;
    }

    private static HudCanvas canvas(RecordingRenderer renderer) {
        return new HudCanvas(renderer, RecordingRenderer.FONTS, new HudLayout(), 480, 270, 0, FontRole.MEDIUM, false, false,
                false);
    }

    private static int textAlpha(RecordingRenderer renderer, String text) {
        return renderer.texts(text).get(0).argb >>> 24;
    }

    private static float screenY(RecordingRenderer.Call call) {
        return call.y * call.scale;
    }
}
