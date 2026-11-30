package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HatMeshTest {
    @Test
    void loadsTheShakespeareBust() throws IOException {
        HatMesh mesh = HatMesh.load("/assets/recte/cosmetics/hats/shakespeare.bin");

        assertEquals(4652, mesh.vertexCount());
        assertEquals(7704, mesh.triangleCount());
        assertEquals(0.656f, mesh.rise(), 1e-4f);
    }

    @Test
    void bakesShadeAndGlowIntoAGreyVertexColor() throws IOException {
        // Shade and glow of 128/255 each: 0.502 + 0.498 * 0.502 = 0.752 grey, 192 of 255.
        HatMesh mesh = HatMesh.parse(mesh(3, 1, 128, 128, 2), false);

        assertEquals(0xFFC0C0C0, mesh.colors[0]);
    }

    @Test
    void rejectsMalformedMeshes() {
        byte[] valid = mesh(3, 1, 255, 0, 2);

        byte[] badMagic = valid.clone();
        badMagic[0] = 'X';
        assertThrows(IOException.class, () -> HatMesh.parse(badMagic, false));
        byte[] truncated = new byte[valid.length - 1];
        System.arraycopy(valid, 0, truncated, 0, truncated.length);
        assertThrows(IOException.class, () -> HatMesh.parse(truncated, false));
        IOException outOfRange = assertThrows(IOException.class, () -> HatMesh.parse(mesh(3, 1, 255, 0, 3), false));
        assertTrue(outOfRange.getMessage().contains("vertex 3"), outOfRange.getMessage());
    }

    @Test
    void keepsTheGlowingTrianglesForTheGlowPass() throws IOException {
        HatMesh glowing = HatMesh.parse(mesh(3, 1, 255, 255, 2), true);

        assertEquals(3, glowing.glowTriangles.length);
        assertEquals(0xFFE6E6E6, glowing.glowColors[0]);
        assertThrows(IOException.class, () -> HatMesh.parse(mesh(3, 1, 255, 0, 2), true));
    }

    @Test
    void aWhiteTintKeepsTheBakedShading() {
        assertEquals(0xFFC0C0C0, HatMesh.tinted(0xC0, 0xFFFFFFFF));
        assertEquals(0xFF600000, HatMesh.tinted(0xC0, 0xFF800000));
    }

    /** A mesh of identical vertices at the origin whose last triangle index is lastIndex. */
    private static byte[] mesh(int vertices, int triangles, int shade, int glow, int lastIndex) {
        ByteBuffer buffer = ByteBuffer.allocate(12 + 22 * vertices + 6 * triangles).order(ByteOrder.LITTLE_ENDIAN);
        buffer.put(new byte[] {'H', 'R', 'N', '1'}).putInt(vertices).putInt(triangles);
        for (int i = 0; i < vertices; i++) {
            buffer.putFloat(0).putFloat(0).putFloat(0).putFloat(0.5f).putFloat(0.5f);
            buffer.put((byte) shade).put((byte) glow);
        }
        for (int i = 0; i < triangles; i++) {
            buffer.putShort((short) 0).putShort((short) 1).putShort((short) lastIndex);
        }
        return buffer.array();
    }
}
