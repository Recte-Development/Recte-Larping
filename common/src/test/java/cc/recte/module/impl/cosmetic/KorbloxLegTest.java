package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class KorbloxLegTest {
    @Test
    void buildsTheReferenceMesh() {
        KorbloxLeg.Mesh mesh = KorbloxLeg.mesh();

        // Sample vertices of the reference mesh: hip knob pole, ring 0, ring 1, ring 3, ring 6 and a tip facet.
        assertVertex(mesh, 0, new float[] {0.3f, -0.95f, 0.05f}, new float[] {0, -1, 0}, 0.00781f, 0.00781f, 0);
        assertVertex(mesh, 94, new float[] {0.64f, 0.9f, 0}, new float[] {0.99034f, 0.13865f, 0}, 0.00781f, 0.25391f,
                0.1f);
        assertVertex(mesh, 109, new float[] {0.57951f, 1.4f, -0.06836f}, new float[] {0.99210f, 0.11133f, 0.05787f},
                0.00781f, 0.34856f, 0.21538f);
        assertVertex(mesh, 123, new float[] {0.48946f, 2.73f, -0.16335f}, new float[] {0.97358f, 0.08941f, 0.21012f},
                0.00781f, 0.60033f, 0.52231f);
        assertVertex(mesh, 144, new float[] {0.24018f, 4.39f, -0.02234f}, new float[] {0.86724f, 0.33467f, 0.36864f},
                0.00781f, 0.91457f, 0.90538f);
        assertVertex(mesh, 153, new float[] {0.08f, 4.8f, 0}, new float[] {0.47803f, 0.13952f, 0.86719f}, 0.04818f,
                0.99219f, 1);
    }

    @Test
    void lengthStretchesTheSpikeAboutItsTopAndTheLeftLegMirrors() {
        float[] out = new float[6];
        KorbloxLeg.transform(153, KorbloxLeg.FOOT_LENGTH, 1, false, out);
        assertEquals(12, out[1], 1e-4f);

        KorbloxLeg.transform(94, 1, 1, true, out);
        assertArrayEquals(new float[] {-0.64f, 0.9f, 0, -0.99034f, 0.13865f, 0}, out, 1e-5f);

        // Thickness scales the knobs about the hip pivot.
        KorbloxLeg.transform(0, 2.8f, 1.5f, false, out);
        assertEquals(-1.425f, out[1], 1e-5f);
    }

    @Test
    void colorsFadeFromHipToTipAndOnlyThePointGlows() {
        int hip = 0xFF1C1B18;
        int tip = 0xFF64AFB4;

        assertEquals(hip, KorbloxLeg.baseColor(hip, tip, 0.05f));
        assertEquals(0xFF3E6061, KorbloxLeg.baseColor(hip, tip, 0.52231f));
        assertEquals(tip, KorbloxLeg.baseColor(hip, tip, 1));
        assertEquals(0xFF000000, KorbloxLeg.glowColor(tip, 0.3f, 0.36769f));
        assertEquals(0xFF427477, KorbloxLeg.glowColor(tip, 0.3f, 1));
        assertEquals(0xFFDCFFFF, KorbloxLeg.glowColor(tip, 1, 1));
    }

    @Test
    void generatesTheReferenceTexture() {
        int[] pixels = KorbloxLeg.texture();

        int albedo = 0;
        int glow = 0;
        for (int row = 0; row < 64; row++) {
            for (int col = 0; col < 32; col++) {
                albedo += pixels[row * 64 + col] & 0xFF;
                glow += pixels[row * 64 + col + 32] & 0xFF;
            }
        }
        assertEquals(448744, albedo);
        assertEquals(36027, glow);
        assertEquals(197, pixels[0] & 0xFF);
        assertEquals(230, pixels[63 * 64 + 32 + 12] & 0xFF);
    }

    @Test
    void emitsEveryFaceAsAQuadInBlocks() {
        List<float[]> vertices = new ArrayList<float[]>();
        KorbloxLeg.emit((x, y, z, u, v, argb, nx, ny, nz) -> vertices.add(new float[] {x, y, z, u}), 1, 1, false, true,
                0xFF1C1B18, 0xFF64AFB4, 0.3f);

        assertEquals(116 * 4, vertices.size());
        float[] first = vertices.get(0);
        assertEquals(0.3f / 16, first[0], 1e-6f);
        assertEquals(-0.95f / 16, first[1], 1e-6f);
        assertEquals(0.00781f + 0.5f, first[3], 1e-5f);
    }

    private static void assertVertex(KorbloxLeg.Mesh mesh, int i, float[] position, float[] normal, float u, float v,
                                     float gradient) {
        for (int axis = 0; axis < 3; axis++) {
            assertEquals(position[axis], mesh.positions[i * 3 + axis], 1e-5f, "position of " + i);
            assertEquals(normal[axis], mesh.normals[i * 3 + axis], 1e-5f, "normal of " + i);
        }
        assertEquals(u, mesh.uvs[i * 2], 1e-5f, "u of " + i);
        assertEquals(v, mesh.uvs[i * 2 + 1], 1e-5f, "v of " + i);
        assertEquals(gradient, mesh.gradient[i], 1e-5f, "gradient of " + i);
    }
}
