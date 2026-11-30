package cc.recte.module.impl.anim;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PropAssetsTest {
    @ParameterizedTest(name = "{0}")
    @CsvSource({"ak47, 1356", "diamond_pickaxe, 540", "crypto_rock, 824;136", "maybach, 2114;1440"})
    void bundledMeshesExpandToTheirTriangles(String id, String trianglesPerPart) {
        PropMesh mesh = PropModels.mesh(id);
        assertNotNull(mesh, id);
        String[] expected = trianglesPerPart.split(";");
        assertEquals(expected.length, mesh.parts().size());
        for (int part = 0; part < expected.length; part++) {
            PropMesh.Part meshPart = mesh.parts().get(part);
            assertEquals(Integer.parseInt(expected[part]), meshPart.triangles(), id + " part " + part);
            float[] vertices = meshPart.vertices();
            for (int i = 0; i < meshPart.shades().length; i++) {
                float u = vertices[i * PropMesh.Part.STRIDE + 3];
                float v = vertices[i * PropMesh.Part.STRIDE + 4];
                assertTrue(u >= 0f && u <= 1f && v >= 0f && v <= 1f, id + " uv " + u + ", " + v);
                assertTrue(meshPart.shades()[i] >= 0 && meshPart.shades()[i] <= 255);
            }
        }
    }

    @Test
    void onePartMeshesBecomeQuadsWithUnitNormals() {
        float[] quads = PropModels.quads("ak47");
        assertNotNull(quads);
        assertEquals(0, quads.length % (4 * Rifle.STRIDE));
        int quadCount = quads.length / (4 * Rifle.STRIDE);
        assertTrue(quadCount >= 1356 / 2 && quadCount <= 1356, "quads " + quadCount);
        for (int i = 0; i < quads.length; i += Rifle.STRIDE) {
            float length = quads[i + 5] * quads[i + 5] + quads[i + 6] * quads[i + 6] + quads[i + 7] * quads[i + 7];
            assertEquals(1f, length, 1e-4f);
        }
    }

    @Test
    void theCoinHasOpaqueVerticesWithinHalfABlock() {
        PropModels.Coin coin = PropModels.coin();
        assertNotNull(coin);
        assertEquals(1536, coin.colors().length);
        for (int color : coin.colors()) {
            assertEquals(255, color >>> 24);
        }
    }

    @Test
    void rejectsFilesThatAreNotPropMeshes() throws IOException {
        assertThrows(IOException.class, () -> PropMesh.read(new ByteArrayInputStream(new byte[]{1, 2, 3, 4, 5, 6, 7,
                8, 9})));
        byte[] mesh;
        try (InputStream in = PropModels.class.getResourceAsStream("/assets/recte/emotes/props/ak47/mesh.bin")) {
            assertNotNull(in);
            mesh = new byte[2837];
            int read = 0;
            while (read < mesh.length) {
                read += in.read(mesh, read, mesh.length - read);
            }
        }
        byte[] truncated = Arrays.copyOf(mesh, mesh.length - 10);
        assertThrows(IOException.class, () -> PropMesh.read(new ByteArrayInputStream(truncated)));
    }

    @Test
    void cashFansHaveSevenBillsOfEighteenQuads() {
        float[] fan = CashFan.mesh(true, 0.1f, 0.2f, 0.3f, 1.2f, 1f, 0.25f);
        assertEquals(7 * 18 * 4 * CashFan.STRIDE, fan.length);
        for (int i = 0; i < fan.length; i += CashFan.STRIDE) {
            assertTrue(fan[i + 3] >= 0f && fan[i + 3] <= 1f && fan[i + 4] >= 0f && fan[i + 4] <= 1f);
            assertTrue(fan[i + 8] > 0.6f && fan[i + 8] <= 1f, "shade " + fan[i + 8]);
        }
        float[] hidden = CashFan.mesh(false, 0f, 0f, 0f, 0f, 0f, 0f);
        assertEquals(1f / 16, hidden[0], 1e-6f);
        assertEquals(8.5f / 16, hidden[1], 1e-6f);
    }

    @Test
    void rifleShootsEveryTwoStepsOfItsLoopAndNotBeforeIt() {
        assertEquals(-1, Rifle.shot(-0.1f, 0));
        assertEquals(0, Rifle.shot(0f, 0));
        assertEquals(5, Rifle.shot(5.5f / 16, 0));
        assertEquals(4, Rifle.shot(5.5f / 16, 1));
        assertEquals(-1, Rifle.shot(12f / 16, 0));
        assertTrue(Rifle.muzzle(0.01f).length > 0);
        assertEquals(0, Rifle.muzzle(-0.5f).length);
        assertEquals(4 * 6 * Rifle.STRIDE, Rifle.shells(0f, 0f, -1f, 0f).length);
    }

    @Test
    void theRockIsStruckEvery18TicksFromTick18() {
        assertEquals(-1f, CryptoRock.sinceStrike(17.5f), 0f);
        assertEquals(0f, CryptoRock.sinceStrike(18f), 0f);
        assertEquals(5f, CryptoRock.sinceStrike(41f), 0f);
        assertTrue(CryptoRock.chips(10f).isEmpty());
        List<CryptoRock.Chip> chips = CryptoRock.chips(20f);
        assertEquals(8, chips.size());
        assertEquals(chips.get(3).x, CryptoRock.chips(20f).get(3).x, 0f);
        assertEquals(16, CryptoRock.chips(37f).size());
        assertEquals(5, CryptoRock.dust(19f).size());
        assertTrue(CryptoRock.dust(28f).isEmpty());
    }
}
