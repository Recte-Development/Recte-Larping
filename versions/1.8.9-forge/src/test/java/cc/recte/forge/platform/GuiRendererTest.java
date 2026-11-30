package cc.recte.forge.platform;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class GuiRendererTest {
    private static final float EPSILON = 1e-6f;

    @Test
    void statusIconsComeFromTheIconRowsOfTheInventorySheet() {
        assertArrayEquals(new float[] {0, 198 / 256f, 18 / 256f, 216 / 256f}, GuiRenderer.statusIconUv(0), EPSILON);
        // The second icon of the second row.
        assertArrayEquals(new float[] {18 / 256f, 216 / 256f, 36 / 256f, 234 / 256f}, GuiRenderer.statusIconUv(9),
                EPSILON);
    }
}
