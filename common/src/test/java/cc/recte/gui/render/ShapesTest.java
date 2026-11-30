package cc.recte.gui.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ShapesTest {
    /** Alpha after drawing the layers from {@code first} outward over nothing, as source-over blending does. */
    private static double stacked(double[] layers, int first) {
        double transparency = 1.0;
        for (int i = first; i < layers.length; i++) {
            transparency *= 1.0 - layers[i];
        }
        return 1.0 - transparency;
    }

    @Test
    void layeredAlphasAddUpToTheWantedCoverageInEveryBand() {
        double[] coverage = {0.45, 0.3, 0.12, 0.02};
        double[] layers = Shapes.layerAlphas(coverage);

        for (int band = 0; band < coverage.length; band++) {
            assertEquals(coverage[band], stacked(layers, band), 1e-12);
        }
    }

    @Test
    void coverageGrowingOutwardIsCappedRatherThanNegative() {
        double[] layers = Shapes.layerAlphas(new double[]{0.1, 0.3});

        assertEquals(0.0, layers[0], 0.0);
        assertEquals(0.3, layers[1], 1e-12);
    }
}
