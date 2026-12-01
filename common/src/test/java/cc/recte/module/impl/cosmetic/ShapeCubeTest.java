package cc.recte.module.impl.cosmetic;

import cc.recte.module.impl.cosmetic.ShapeCube.Face;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Collections;
import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ShapeCubeTest {
    /**
     * Vanilla's box layout for a cube at (1, 2, 3) sized 4 x 5 x 6 with texture origin (10, 20) and a grow of 0.5:
     * its corners span x 0.5..5.5, y 1.5..7.5, z 2.5..9.5, the texture columns are 10, 16, 20, 24, 26, 30 and the
     * rows 20, 26, 31.
     */
    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = ';', value = {
            "DOWN; 5.5 1.5 9.5, 0.5 1.5 9.5, 0.5 1.5 2.5, 5.5 1.5 2.5; 20 20, 16 20, 16 26, 20 26; 0 -1 0",
            "UP; 5.5 7.5 2.5, 0.5 7.5 2.5, 0.5 7.5 9.5, 5.5 7.5 9.5; 24 26, 20 26, 20 20, 24 20; 0 1 0",
            "WEST; 0.5 1.5 2.5, 0.5 1.5 9.5, 0.5 7.5 9.5, 0.5 7.5 2.5; 16 26, 10 26, 10 31, 16 31; -1 0 0",
            "NORTH; 5.5 1.5 2.5, 0.5 1.5 2.5, 0.5 7.5 2.5, 5.5 7.5 2.5; 20 26, 16 26, 16 31, 20 31; 0 0 -1",
            "EAST; 5.5 1.5 9.5, 5.5 1.5 2.5, 5.5 7.5 2.5, 5.5 7.5 9.5; 26 26, 20 26, 20 31, 26 31; 1 0 0",
            "SOUTH; 0.5 1.5 9.5, 5.5 1.5 9.5, 5.5 7.5 9.5, 0.5 7.5 9.5; 30 26, 26 26, 26 31, 30 31; 0 0 1",
    })
    void facesFollowVanillasBoxLayout(Face face, String corners, String texels, String normal) {
        ShapeCube cube = new ShapeCube(10, 20, 1, 2, 3, 4, 5, 6, 0.5f, EnumSet.of(face), 64, 32);
        float[] mesh = ShapeCube.mesh(Collections.singletonList(cube));
        assertEquals(4 * ShapeCube.VERTEX_SIZE, mesh.length);
        String[] positions = corners.split(", ");
        String[] uvs = texels.split(", ");
        for (int i = 0; i < 4; i++) {
            float[] vertex = new float[ShapeCube.VERTEX_SIZE];
            System.arraycopy(mesh, i * ShapeCube.VERTEX_SIZE, vertex, 0, ShapeCube.VERTEX_SIZE);
            float[] uv = floats(uvs[i]);
            float[] expected = concat(floats(positions[i]), new float[] {uv[0] / 64, uv[1] / 32}, floats(normal));
            assertArrayEquals(expected, vertex, 1e-6f, face + " corner " + i);
        }
    }

    private static float[] floats(String values) {
        String[] parts = values.trim().split(" ");
        float[] out = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            out[i] = Float.parseFloat(parts[i]);
        }
        return out;
    }

    private static float[] concat(float[] a, float[] b, float[] c) {
        float[] out = new float[a.length + b.length + c.length];
        System.arraycopy(a, 0, out, 0, a.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        System.arraycopy(c, 0, out, a.length + b.length, c.length);
        return out;
    }
}
