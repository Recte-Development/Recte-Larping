package cc.recte.module.impl.cosmetic;

import cc.recte.module.impl.cosmetic.ShapeCube.Face;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ChestShapeTest {
    @ParameterizedTest(name = "size {0}")
    @CsvSource({
            "0.50, 3.6602, 1.0249, 0.28382, 2, 0.80700, 1.6140, 0.05236, 0.12000, 0.12000, 26",
            "0.75, 4.3929, 1.3780, 0.31907, 3, 0.70437, 2.1131, 0.07854, 0.12000, 0.12000, 26",
            "1.00, 5.0000, 1.7000, 0.34692, 3, 0.85682, 2.5705, 0.10472, 0.12000, 0.12000, 27",
            "1.50, 6.0008, 2.2856, 0.39074, 4, 0.77662, 3.1065, 0.10472, 0.08035, 0.12000, 28",
            "2.00, 6.8302, 2.8197, 0.42555, 4, 0.86160, 3.4464, 0.10472, 0.03590, 0.12000, 29",
            "2.50, 7.5517, 3.3185, 0.45498, 4, 0.94296, 3.7718, 0.10472, 0.00293, 0.01513, 30",
    })
    void sizesMatchTheReferenceProfile(float size, float slope, float protrusion, float tilt, int depth,
                                       float depthScale, float drawnDepth, float splay, float lift, float droop,
                                       int undersideRow) {
        ChestShape shape = new ChestShape(size);
        assertEquals(slope, shape.slope, 1e-4f);
        assertEquals(protrusion, shape.protrusion, 1e-4f);
        assertEquals(tilt, shape.tilt, 1e-5f);
        assertEquals(depth, shape.depth);
        assertEquals(depthScale, shape.depthScale, 1e-5f);
        assertEquals(drawnDepth, shape.depth * shape.depthScale, 1e-4f);
        assertEquals(splay, shape.splay, 1e-5f);
        assertEquals(lift, shape.lift, 1e-5f);
        assertEquals(droop, shape.droop, 1e-5f);
        ShapeCube underside = shape.breasts(ChestShape.Carrier.SKIN).get(0).cubes.get(1);
        assertEquals(undersideRow, underside.v + shape.depth);
    }

    /** Texel rectangles {u0, v0, u1, v1} of the reference's faces at size 1: front, west, east and underside. */
    @Test
    void facesContinueTheBodyTexture() {
        ChestShape shape = new ChestShape(1f);
        List<ChestShape.Breast> pair = shape.breasts(ChestShape.Carrier.SKIN);
        assertEquals(2, pair.size());
        assertFaces(pair.get(0), 64, new float[][] {{20, 22, 24, 27}, {17, 22, 20, 27}, {24, 22, 27, 27},
                {20, 24, 24, 27}});
        assertFaces(pair.get(1), 64, new float[][] {{24, 22, 28, 27}, {21, 22, 24, 27}, {28, 22, 31, 27},
                {24, 24, 28, 27}});
        assertFaces(shape.breasts(ChestShape.Carrier.JACKET).get(0), 64, new float[][] {{20, 38, 24, 43},
                {17, 38, 20, 43}, {24, 38, 27, 43}, {20, 40, 24, 43}});
        List<ChestShape.Breast> plate = shape.breasts(ChestShape.Carrier.CHESTPLATE);
        assertEquals(1, plate.size());
        assertFaces(plate.get(0), 32, new float[][] {{20, 22, 28, 27}, {17, 22, 20, 27}, {28, 22, 31, 27},
                {20, 24, 28, 27}});
    }

    @Test
    void breastsTurnOutwardAndThePlateFacesForward() {
        ChestShape shape = new ChestShape(1f);
        List<ChestShape.Breast> pair = shape.breasts(ChestShape.Carrier.SKIN);
        assertEquals(shape.splay, pair.get(0).yaw);
        assertEquals(-shape.splay, pair.get(1).yaw);
        assertEquals(0f, shape.breasts(ChestShape.Carrier.CHESTPLATE).get(0).yaw);
        // Grown with its carrier, like the jacket over the body.
        ShapeCube jacketFront = shape.breasts(ChestShape.Carrier.JACKET).get(0).cubes.get(0);
        assertEquals(0.25f, jacketFront.grow);
        assertEquals(5f, jacketFront.height);
        assertEquals(3f, jacketFront.depth);
    }

    @Test
    void theUndersidesFrontEdgeTakesTheLowerTexelRow() {
        ShapeCube underside = new ChestShape(1f).breasts(ChestShape.Carrier.SKIN).get(0).cubes.get(1);
        float[] mesh = ShapeCube.mesh(Collections.singletonList(underside));
        // Its first corner lies on the front edge, at z 0.
        assertArrayEquals(new float[] {0f, 5f, 0f, 24f / 64, 27f / 64}, new float[] {mesh[0], mesh[1], mesh[2],
                mesh[3], mesh[4]}, 1e-6f);
    }

    @Test
    void bounceAndSwayPitchWithinLiftAndDroop() {
        ChestShape shape = new ChestShape(1f);
        float[] motion = new float[JigglePhysics.MOTION_SIZE];
        assertEquals(-shape.tilt, shape.pitch(motion));

        motion[JigglePhysics.CHEST_BOUNCE] = 0.4f;
        motion[JigglePhysics.CHEST_SWAY] = 0.1f;
        assertEquals(-shape.tilt - 0.04f, shape.pitch(motion), 1e-6f);

        motion[JigglePhysics.CHEST_SWAY] = 0.8f;
        assertEquals(-shape.tilt - shape.lift, shape.pitch(motion));
        motion[JigglePhysics.CHEST_BOUNCE] = -1.1f;
        motion[JigglePhysics.CHEST_SWAY] = -0.8f;
        assertEquals(-shape.tilt + shape.droop, shape.pitch(motion));
        assertEquals(1.1f, ChestShape.offsetY(motion));
    }

    private static void assertFaces(ChestShape.Breast breast, int textureHeight, float[][] expected) {
        Face[] faces = {Face.NORTH, Face.WEST, Face.EAST, Face.UP};
        float[] mesh = ShapeCube.mesh(breast.cubes);
        assertEquals(4 * 4 * ShapeCube.VERTEX_SIZE, mesh.length);
        // The mesh holds the front cube's west, north and east faces, then the underside.
        int[] order = {1, 0, 2, 3};
        for (int i = 0; i < faces.length; i++) {
            assertArrayEquals(expected[i], rectangle(mesh, order[i], textureHeight), 1e-4f, faces[i].name());
        }
    }

    private static float[] rectangle(float[] mesh, int face, int textureHeight) {
        float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (int corner = 0; corner < 4; corner++) {
            int at = (face * 4 + corner) * ShapeCube.VERTEX_SIZE;
            float u = mesh[at + 3] * 64;
            float v = mesh[at + 4] * textureHeight;
            bounds[0] = Math.min(bounds[0], u);
            bounds[1] = Math.min(bounds[1], v);
            bounds[2] = Math.max(bounds[2], u);
            bounds[3] = Math.max(bounds[3], v);
        }
        return bounds;
    }
}
