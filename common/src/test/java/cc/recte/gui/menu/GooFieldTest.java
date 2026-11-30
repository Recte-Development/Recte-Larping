package cc.recte.gui.menu;

import cc.recte.font.FontAtlas;
import cc.recte.platform.FontRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GooFieldTest {
    private static final int SIDE = 9;

    private static float[] mask(float... coveredCenter) {
        float[] coverage = new float[SIDE * SIDE];
        for (int i = 0; i < coveredCenter.length; i += 3) {
            coverage[(int) coveredCenter[i + 1] * SIDE + (int) coveredCenter[i]] = coveredCenter[i + 2];
        }
        return coverage;
    }

    private static float at(float[] distances, int x, int y) {
        return distances[y * SIDE + x];
    }

    @Test
    void measuresExactDistancesOutsideAndInsideAFilledBlock() {
        float[] coverage = new float[SIDE * SIDE];
        for (int y = 3; y <= 5; y++) {
            for (int x = 3; x <= 5; x++) {
                coverage[y * SIDE + x] = 1f;
            }
        }
        float[] distances = GooField.signedDistances(coverage, SIDE, SIDE);

        assertEquals(-2f, at(distances, 4, 4), 1e-6f);
        assertEquals(-1f, at(distances, 3, 4), 1e-6f);
        assertEquals(1f, at(distances, 2, 4), 1e-6f);
        assertEquals(3f, at(distances, 0, 4), 1e-6f);
        assertEquals((float) Math.sqrt(8), at(distances, 1, 1), 1e-6f);
    }

    @Test
    void aPartlyCoveredTexelSitsHalfATexelMinusItsCoverageFromTheEdge() {
        float[] distances = GooField.signedDistances(mask(4, 4, 0.25f), SIDE, SIDE);

        assertEquals(0.25f, at(distances, 4, 4), 1e-6f);
        assertEquals((float) Math.sqrt(1 + 0.0625), at(distances, 5, 4), 1e-6f);
    }

    @Test
    void aMostlyCoveredTexelIsJustInside() {
        float[] distances = GooField.signedDistances(mask(4, 4, 0.75f), SIDE, SIDE);

        assertEquals(-0.25f, at(distances, 4, 4), 1e-6f);
    }

    @ParameterizedTest(name = "{0} units -> {1}")
    @CsvSource({
            "-2, FF000000",
            "-9, FF000000",
            "14, FFFFFF00",
            "30, FFFFFF00",
            "6, FF800000",
    })
    void encodesSixteenBitsOverRedAndGreen(float units, String argb) {
        assertEquals((int) Long.parseLong(argb, 16), GooField.encode(units));
    }

    @Test
    void encodingRoundTripsWithinOneStep() {
        for (float units = -2f; units <= 14f; units += 0.37f) {
            int argb = GooField.encode(units);
            float decoded = -2f + ((argb >>> 16 & 0xFF) * 256 + (argb >>> 8 & 0xFF)) / 65535f * 16f;
            assertEquals(units, decoded, 16f / 65535f);
        }
    }

    @Test
    void aLabelFieldIsNegativeInItsLettersAndFullyPadded() {
        FontAtlas atlas = FontAtlas.of(FontRole.MENU_PRIMARY);
        float unit = FontRole.MENU_PRIMARY.size() / 8f;
        GooField field = GooField.of(atlas, "I", unit);

        float texelsPerPixel = GooField.TEXELS_PER_UNIT / unit;
        assertEquals((int) Math.ceil((atlas.width("I") + 20f * unit) * texelsPerPixel), field.width());
        assertEquals((int) Math.ceil((atlas.lineHeight() + 20f * unit) * texelsPerPixel), field.height());
        // The stem's middle: half an advance in, half way down the line, past the 10 units of padding.
        int stemX = Math.round((10f * unit + atlas.width("I") / 2f) * texelsPerPixel);
        int stemY = Math.round((10f * unit + atlas.lineHeight() / 2f) * texelsPerPixel);
        assertTrue(field.distance(stemX, stemY) < 0f);
        // A corner of the padding is at least the padding away from any letter.
        assertTrue(field.distance(0, 0) >= 10f * GooField.TEXELS_PER_UNIT);
    }

    @Test
    void theGlowIsSolidInsideAndGoneBeyondTwoAndAHalfUnits() {
        float[] coverage = new float[40 * 3];
        coverage[40 + 1] = 1f;
        GooField field = new GooField(40, 3, GooField.signedDistances(coverage, 40, 3));
        int[] glow = field.glow();

        assertEquals(0xFF, glow[40 + 1] >>> 24);
        assertTrue((glow[40 + 6] >>> 24) > 0);
        assertEquals(0, glow[40 + 15] >>> 24);
        assertEquals(0xFFFFFF, glow[40 + 6] & 0xFFFFFF);
    }
}
