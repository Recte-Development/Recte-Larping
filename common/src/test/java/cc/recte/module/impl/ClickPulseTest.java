package cc.recte.module.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClickPulseTest {
    @Test
    void ringsGrowFromThreeGuiPixelsToTheSizeEasingOut() {
        assertEquals(6, ClickPulse.ringRadius(0, 2, 14));
        // Ease-out cubic: 87.5% of the way at half time, 3 + 11 * 0.875 = 12.625 GUI pixels.
        assertEquals(25, ClickPulse.ringRadius(0.5, 2, 14));
        assertEquals(28, ClickPulse.ringRadius(1, 2, 14));
        assertEquals(120, ClickPulse.ringRadius(1, 3, 40));
    }

    @ParameterizedTest(name = "radius {0}, thickness {1}")
    @CsvSource({
            "40, 2, 2",
            "40, 8, 8",
            "5, 8, 4",
            "4, 8, 4",
            "3, 8, 2",
            "6, 6, 6"
    })
    void ringsKeepWholeTwoPixelRingsThatFitInsideTheRadius(int radius, int thickness, int width) {
        assertEquals(width, ClickPulse.ringWidth(radius, thickness));
    }

    @Test
    void ringsFadeWithTheSquareOfTheRemainingTime() {
        assertEquals(255, ClickPulse.ringAlpha(255, 0));
        assertEquals(64, ClickPulse.ringAlpha(255, 0.5));
        assertEquals(32, ClickPulse.ringAlpha(128, 0.5));
        assertEquals(0, ClickPulse.ringAlpha(255, 1));
    }
}
