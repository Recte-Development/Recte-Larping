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
        CrownHat.emit((x, y, z, u, v, argb) -> crown.add(new float[] {x, -0.5f - y, z}), 1, 1, 1, VIEWER, true);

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
        HatsFrame cone = new HatsFrame(0, 1)
                .cone(new HatsFrame.ConeSettings(0.6f, 0.3f, 0.04f, 0xA5CBA9FF, 0xA57855BC, true));

        assertFalse(cone.has(CosmeticBlend.SOLID));
        assertTrue(cone.has(CosmeticBlend.TRANSLUCENT));
        assertTrue(cone.has(CosmeticBlend.ADDITIVE));
        assertTrue(cone.textured().isEmpty());
        assertEquals(256 * 4, count(cone, CosmeticBlend.TRANSLUCENT));
        assertEquals(2 * 64 * 4, count(cone, CosmeticBlend.ADDITIVE));
    }

    @Test
    void anOpaqueCrownIsSolidAndATranslucentOneIsBlended() {
        HatsFrame opaque = new HatsFrame(0, 1).crown(1, false);
        HatsFrame faded = new HatsFrame(0, 1).crown(1, false).accessoryOpacity(0.5f);

        assertEquals(3088 * 4, count(opaque, CosmeticBlend.SOLID));
        assertFalse(opaque.has(CosmeticBlend.TRANSLUCENT));
        assertEquals(3088 * 4, count(faded, CosmeticBlend.TRANSLUCENT));
        assertFalse(faded.has(CosmeticBlend.SOLID));
    }

    @Test
    void coinsTakeThePlaceOfTheFourCardinalGems() {
        HatsFrame withCoins = new HatsFrame(0, 1).crown(1, true);

        assertEquals((3088 - 4 * 36) * 4, count(withCoins, CosmeticBlend.SOLID));
        assertEquals(4, withCoins.textured().size());
        int[] vertices = new int[1];
        withCoins.textured().get(0).emit((x, y, z, u, v, argb) -> vertices[0]++);
        assertEquals(1536 / 3 * 4, vertices[0]);
    }

    @Test
    void anOpaqueKippahIsSolidAndItsHemFollowsTheOutline() {
        HatsFrame outlined = new HatsFrame(0, 1).kippah(0.22f, 0.08f, 0.005f, 0xFF172B50, 0xFFFFE2A3, true);
        HatsFrame plain = new HatsFrame(0, 1).kippah(0.22f, 0.08f, 0.005f, 0xFF172B50, 0xFFFFE2A3, false);
        HatsFrame sheer = new HatsFrame(0, 1).kippah(0.22f, 0.08f, 0.005f, 0x80172B50, 0x80FFE2A3, true);

        assertEquals(780 * 4, count(outlined, CosmeticBlend.SOLID));
        assertEquals((780 - 96) * 4, count(plain, CosmeticBlend.SOLID));
        assertFalse(sheer.has(CosmeticBlend.SOLID));
        assertEquals(780 * 4, count(sheer, CosmeticBlend.TRANSLUCENT));
    }

    @Test
    void theKippahSitsOnTheBackOfTheHead() {
        KippahHat.Geometry geometry = KippahHat.geometry(0.22f, 0.08f, 0.005f);

        assertEquals(0, geometry.positions[0], 1e-6f);
        assertEquals(0.1165f, geometry.positions[1], 1e-6f);
        assertEquals(0.085f, geometry.positions[2], 1e-6f);
        assertEquals(1.044f * 1.02f, geometry.lights[0], 1e-5f);
    }

    @Test
    void aHeadbandDrawsItsClothSolidAndItsFlamesBlended() {
        HeadbandTails tails = new HeadbandTails();
        tails.update(1, new double[] {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0}, 0, 64, 0, 0, -1, 0, 0.42);
        HatsFrame karate = new HatsFrame(0, 1).headband(HatsFrame.Headband.karate(0xFFF2EFE6, 0xFFD2232A, true,
                tails));
        HatsFrame flame = new HatsFrame(0, 1).headband(HatsFrame.Headband.flame(0xFF161616, 0xFFFF4A12, 0xFFFFD23C,
                tails));

        assertTrue(karate.has(CosmeticBlend.SOLID));
        assertFalse(karate.has(CosmeticBlend.TRANSLUCENT));
        assertTrue(count(flame, CosmeticBlend.TRANSLUCENT) > 0);
    }

    private static int count(HatsFrame frame, CosmeticBlend blend) {
        int[] vertices = new int[1];
        frame.emit(blend, (x, y, z, u, v, argb) -> vertices[0]++, VIEWER);
        return vertices[0];
    }
}
