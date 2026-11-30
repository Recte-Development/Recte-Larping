package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HatsFrameTest {
    private static final float[] VIEWER = {0, -1, -3};

    @Test
    void theCrownMatchesTheReferenceGenerator() {
        List<float[]> crown = new ArrayList<float[]>();
        CrownHat.emit((x, y, z, u, v, argb) -> crown.add(new float[] {x, -0.5f - y, z}), 1, 1, 1, VIEWER);

        assertEquals(3088, CrownHat.quadCount());
        assertEquals(3088 * 4, crown.size());
        assertEquals(0.3265f, CrownHat.rise(), 1e-4f);
        // Hat-local positions (y up) from a separate run of the reference's generator: the band, the velvet cap,
        // the cap's side, a point wall, a pearl, a bezel and the last gem vertex.
        float[][] expected = {
                {0, -0.086f, -0.291f}, {0.026509f, -0.092f, -0.307f}, {0, 0.164127f, -0.09116f},
                {0.280562f, 0.087082f, 0}, {-0.302689f, 0.118574f, 0.229845f}, {-0.308019f, 0.208865f, -0.175074f},
                {0.30899f, 0.058662f, 0.02679f}, {0.009178f, -0.063833f, 0.30899f}, {-0.277613f, 0, -0.316805f}};
        int[] indices = {0, 2, 3457, 4000, 6500, 9000, 10000, 11000, 12351};
        for (int i = 0; i < indices.length; i++) {
            float[] actual = crown.get(indices[i]);
            for (int axis = 0; axis < 3; axis++) {
                assertEquals(expected[i][axis], actual[axis], 1e-5f, "vertex " + indices[i]);
            }
        }
    }

    @Test
    void theHaloTorusStartsAtTheRaisedFront() {
        List<float[]> torus = new ArrayList<float[]>();
        HaloHat.torus((x, y, z, u, v, argb) -> torus.add(new float[] {x, y, z, argb}), 1, 1, 1);

        assertEquals(96 * 10 * 4, torus.size());
        float[] first = torus.get(0);
        assertEquals(0, first[0], 1e-6f);
        assertEquals(-0.5f - 0.1918217f, first[1], 1e-6f);
        assertEquals(-0.2615f, first[2], 1e-6f);
    }

    @Test
    void theConeAloneIsBlendedWithAnAdditiveOutline() {
        HatsFrame cone = new HatsFrame(new HatsFrame.ConeSettings(0.6f, 0.3f, 0.04f, 0xA5CBA9FF, 0xA57855BC, true),
                0, 0, 1, null, 1, 0, 1);

        assertFalse(cone.has(CosmeticBlend.SOLID));
        assertTrue(cone.has(CosmeticBlend.TRANSLUCENT));
        assertTrue(cone.has(CosmeticBlend.ADDITIVE));
        assertFalse(cone.hasTextured());
        assertEquals(256 * 4, count(cone, CosmeticBlend.TRANSLUCENT));
        assertEquals(2 * 64 * 4, count(cone, CosmeticBlend.ADDITIVE));
    }

    @Test
    void anOpaqueCrownIsSolidAndATranslucentOneIsBlended() {
        HatsFrame opaque = new HatsFrame(null, 1, 0, 1, null, 1, 0, 1);
        HatsFrame faded = new HatsFrame(null, 1, 0, 0.5f, null, 1, 0, 1);

        assertEquals(3088 * 4, count(opaque, CosmeticBlend.SOLID));
        assertFalse(opaque.has(CosmeticBlend.TRANSLUCENT));
        assertEquals(3088 * 4, count(faded, CosmeticBlend.TRANSLUCENT));
        assertFalse(faded.has(CosmeticBlend.SOLID));
    }

    private static int count(HatsFrame frame, CosmeticBlend blend) {
        int[] vertices = new int[1];
        frame.emit(blend, (x, y, z, u, v, argb) -> vertices[0]++, VIEWER);
        return vertices[0];
    }
}
