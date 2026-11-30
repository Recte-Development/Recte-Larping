package cc.recte.module.impl.overlay;

import cc.recte.platform.FontRole;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WatermarkTest {
    // RecordingRenderer's font makes every character 13 units wide at the watermark's 13-unit text size.
    private static final List<Watermark.Segment> SEGMENTS = Arrays.asList(Watermark.Segment.user("Recte", null),
            Watermark.Segment.frameRate(60), Watermark.Segment.clock(LocalTime.of(9, 5)));

    @Test
    void withoutSegmentsTheWatermarkIsJustTheLogoTile() {
        assertEquals(42, Watermark.width(canvas(new RecordingRenderer()), Collections.<Watermark.Segment>emptyList()));
    }

    @Test
    void segmentsSitInAPillBesideTheLogoTile() {
        // Logo tile, gap and padding, then the face and "Recte" (22 + 65), the bars and "60 fps" (17 + 78), "09:05"
        // (65), 14 apart.
        assertEquals(42 + 6 + 12 + 87 + 14 + 95 + 14 + 65 + 12, Watermark.width(canvas(new RecordingRenderer()), SEGMENTS));
    }

    @Test
    void theWatermarkHangsInTheTopLeftCornerAtItsScale() {
        RecordingRenderer renderer = new RecordingRenderer();

        Watermark.draw(canvas(renderer), false, null, SEGMENTS);

        // 347 units at 0.55 are 191 GUI pixels; 1.5% of the free width and 2% of the free height put it at (4, 5).
        RecordingRenderer.Call logo = renderer.calls("texture").get(0);
        assertEquals(4 + 5 * 0.55f, logo.x, 1e-4);
        assertEquals(5 + 5 * 0.55f, logo.y, 1e-4);
        assertEquals(32 * 0.55f, logo.width, 1e-4);
    }

    @Test
    void theLogoTileSitsOnTheChosenSide() {
        RecordingRenderer left = new RecordingRenderer();
        RecordingRenderer right = new RecordingRenderer();

        Watermark.draw(canvas(left), false, null, SEGMENTS);
        Watermark.draw(canvas(right), true, null, SEGMENTS);

        assertTrue(left.calls("texture").get(0).x < screenX(left.texts("Recte").get(0)));
        assertTrue(right.calls("texture").get(0).x > screenX(right.texts("Recte").get(0)));
    }

    @Test
    void theClockShowsZeroPaddedHoursAndMinutesAroundItsColon() {
        RecordingRenderer renderer = new RecordingRenderer();

        Watermark.draw(canvas(renderer), false, null, SEGMENTS);

        float hours = screenX(renderer.texts("09").get(0));
        float colon = screenX(renderer.texts(":").get(0));
        float minutes = screenX(renderer.texts("05").get(0));
        assertEquals(26 * 0.55f, colon - hours, 1e-3);
        assertEquals(39 * 0.55f, minutes - hours, 1e-3);
    }

    private static HudCanvas canvas(RecordingRenderer renderer) {
        return new HudCanvas(renderer, RecordingRenderer.FONTS, new HudLayout(), 480, 270, 0, FontRole.MEDIUM, false, false,
                false);
    }

    private static float screenX(RecordingRenderer.Call call) {
        return call.x * call.scale;
    }
}
