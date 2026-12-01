package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.ByteBuffer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PetMeshTest {
    @Test
    void readsTheShippedCoin() throws IOException {
        PetMesh coin = PetMesh.load(PetMesh.COIN_RESOURCE, PetMesh.COIN, PetMesh.COIN_MAX_VERTICES);

        assertEquals(1536, coin.colors.length);
        for (int color : coin.colors) {
            assertEquals(color >> 16 & 0xFF, color & 0xFF, "baked shading is grey");
        }
        float maxRadius = 0;
        for (int i = 0; i < coin.colors.length; i++) {
            float x = coin.vertices[i * 5];
            float y = coin.vertices[i * 5 + 1];
            maxRadius = Math.max(maxRadius, (float) Math.sqrt(x * x + y * y));
        }
        assertEquals(0.3f, maxRadius, 1e-4f);
    }

    @Test
    void emitsEachTriangleAsAQuadRepeatingItsLastCorner() throws IOException {
        PetMesh mesh = PetMesh.parse(mesh(PetMesh.COIN, 3, 0.1f, 0xFFFFFFFF, 0), PetMesh.COIN, 3072);
        int[] corners = {0};
        float[] last = new float[3];
        mesh.emit((x, y, z, u, v, argb) -> {
            corners[0]++;
            last[0] = x;
        }, new Affine().translate(1, 0, 0));

        assertEquals(4, corners[0]);
        assertEquals(1.1f, last[0], 1e-6f);
    }

    @Test
    void rejectsBrokenMeshes() {
        assertThrows(IOException.class, () -> PetMesh.parse(mesh(0x53414831, 3, 0.1f, 0xFFFFFFFF, 0),
                PetMesh.COIN, 3072), "wrong magic");
        assertThrows(IOException.class, () -> PetMesh.parse(mesh(PetMesh.COIN, 4, 0.1f, 0xFFFFFFFF, 0),
                PetMesh.COIN, 3072), "not whole triangles");
        assertThrows(IOException.class, () -> PetMesh.parse(mesh(PetMesh.COIN, 3, 0.6f, 0xFFFFFFFF, 0),
                PetMesh.COIN, 3072), "outside the half-block box");
        assertThrows(IOException.class, () -> PetMesh.parse(mesh(PetMesh.COIN, 3, 0.1f, 0x80FFFFFF, 0),
                PetMesh.COIN, 3072), "translucent");
        assertThrows(IOException.class, () -> PetMesh.parse(mesh(PetMesh.COIN, 3, 0.1f, 0xFFFFFFFF, 1),
                PetMesh.COIN, 3072), "trailing byte");
        assertThrows(IOException.class, () -> PetMesh.parse(mesh(PetMesh.COIN, 3, Float.NaN, 0xFFFFFFFF, 0),
                PetMesh.COIN, 3072), "not a number");
    }

    @Test
    void namesTheProblem() {
        IOException e = assertThrows(IOException.class,
                () -> PetMesh.parse(mesh(PetMesh.COIN, 6000, 0.1f, 0xFFFFFFFF, 0), PetMesh.COIN, 3072));
        assertTrue(e.getMessage().contains("6000"), e.getMessage());
    }

    /** Every vertex at (x, x, x) with uv (0.5, 0.5). */
    private static byte[] mesh(int magic, int count, float x, int color, int trailing) {
        ByteBuffer buffer = ByteBuffer.allocate(8 + count * 24 + trailing);
        buffer.putInt(magic).putInt(count);
        for (int i = 0; i < count; i++) {
            buffer.putFloat(x).putFloat(x).putFloat(x).putFloat(0.5f).putFloat(0.5f).putInt(color);
        }
        return buffer.array();
    }
}
