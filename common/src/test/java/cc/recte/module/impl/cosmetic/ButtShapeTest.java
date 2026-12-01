package cc.recte.module.impl.cosmetic;

import cc.recte.module.impl.cosmetic.ShapeCube.Face;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ButtShapeTest {
    /**
     * The reference's texel rectangles per box, {u0, v0, u1, v1} in half pixels from the side's patch origin, the
     * same for both cheeks of every profile. The front face is drawn by the first two boxes only.
     */
    private static final int[][][] RECTANGLES = {
            {{0, 2, 8, 6}, {0, 2, 8, 6}, {5, 2, 8, 6}, {0, 2, 3, 6}, {0, 2, 8, 5}, {0, 5, 8, 8}},
            {{2, 0, 6, 8}, {2, 0, 6, 8}, {5, 0, 8, 8}, {0, 0, 3, 8}, {2, 0, 6, 3}, {2, 5, 6, 8}},
            {{1, 1, 7, 7}, null, {5, 1, 8, 7}, {0, 1, 3, 7}, {1, 1, 7, 4}, {1, 5, 7, 8}},
            {{2, 2, 6, 6}, null, {6, 2, 8, 6}, {0, 2, 2, 6}, {2, 2, 6, 4}, {2, 6, 6, 8}},
    };
    private static final Face[] FACES = {Face.SOUTH, Face.NORTH, Face.WEST, Face.EAST, Face.DOWN, Face.UP};

    @Test
    void everyFaceSamplesItsSidesPatch() {
        for (ButtShape.Profile profile : ButtShape.Profile.values()) {
            for (boolean right : new boolean[] {true, false}) {
                String cheek = profile + (right ? " right" : " left");
                int u = right ? profile.rightU : profile.leftU;
                int v = right ? profile.rightV : profile.leftV;
                List<ShapeCube> cubes = ButtShape.cheek(profile, right);
                assertEquals(22, cubes.size(), cheek);
                int next = 0;
                for (int row = 0; row < RECTANGLES.length; row++) {
                    for (int face = 0; face < FACES.length; face++) {
                        if (RECTANGLES[row][face] == null) {
                            continue;
                        }
                        ShapeCube cube = cubes.get(next++);
                        assertEquals(Collections.singleton(FACES[face]), cube.faces, cheek + " row " + row);
                        assertEquals(profile.grow, cube.grow);
                        float[] expected = new float[4];
                        for (int i = 0; i < 4; i++) {
                            expected[i] = RECTANGLES[row][face][i] + (i % 2 == 0 ? u : v);
                        }
                        assertArrayEquals(expected, rectangle(cube), 1e-4f, cheek + " row " + row + " " + FACES[face]);
                    }
                }
            }
        }
    }

    @Test
    void theRightCheekMirrorsTheLeftInX() {
        List<ShapeCube> right = ButtShape.cheek(ButtShape.Profile.SKIN, true);
        List<ShapeCube> left = ButtShape.cheek(ButtShape.Profile.SKIN, false);
        for (int i = 0; i < right.size(); i++) {
            assertEquals(-left.get(i).x - left.get(i).width, right.get(i).x);
            assertEquals(left.get(i).y, right.get(i).y);
            assertEquals(left.get(i).z, right.get(i).z);
        }
        // Row 0 spans y 2..6 of the rows' 0..8, which centre on the pivot.
        assertEquals(-2f, left.get(0).y);
        assertEquals(1f, left.get(0).x);
    }

    @ParameterizedTest(name = "size {0}, chest item {1}: {2} degrees")
    @CsvSource({
            "1.0, false, 15.794",
            "2.5, false, 38.756",
            "1.0, true, 14.342",
            "2.5, true, 47.586",
            "0.5, false, 8.497",
    })
    void theCapeClearsTheButtAsInTheReference(float size, boolean chestItem, float degrees) {
        float[] motion = new float[JigglePhysics.MOTION_SIZE];
        // 1.21.11 hangs the cape 0.85 pixels higher and 1.1 further back over a chest item.
        float hingeY = chestItem ? -0.85f : 0f;
        float hingeZ = chestItem ? 3.1f : 2f;
        assertEquals(degrees, ButtShape.capeClearance(size, chestItem, false, motion, 0f, 0f, hingeY, hingeZ), 2e-3f);
    }

    @Test
    void theCapeClearanceTurnsWithTheLegsAndGrowsWithLeggings() {
        float[] motion = new float[JigglePhysics.MOTION_SIZE];
        motion[JigglePhysics.LEG_FOLLOW] = 0.25f;
        // At walk position 0 and full speed the legs swing 1.4 radians each way.
        assertEquals(15.658f, ButtShape.capeClearance(1f, false, false, motion, 0f, 1f, 0f, 2f), 2e-3f);
        assertEquals(17.523f, ButtShape.capeClearance(1f, false, true, motion, 0f, 1f, 0f, 2f), 2e-3f);
    }

    @Test
    void theCheeksBounceAndSwayWithBackwardTravelCapped() {
        float[] motion = new float[JigglePhysics.MOTION_SIZE];
        motion[JigglePhysics.BUTT_BOUNCE] = 0.5f;
        motion[JigglePhysics.BUTT_SWAY] = -1f;
        motion[JigglePhysics.LEG_FOLLOW] = 0.25f;
        assertEquals(-0.5f, ButtShape.offsetY(motion));
        assertEquals(0.45f, ButtShape.offsetZ(motion, 1f));
        motion[JigglePhysics.BUTT_SWAY] = 0.3f;
        assertEquals(-0.3f, ButtShape.offsetZ(motion, 1f));
        assertEquals(0.1f, ButtShape.pitch(motion, 0.4f), 1e-7f);
        assertEquals(1.25f, ButtShape.scale(2.5f));
    }

    private static float[] rectangle(ShapeCube cube) {
        float[] mesh = ShapeCube.mesh(Collections.singletonList(cube));
        float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (int corner = 0; corner < 4; corner++) {
            float u = mesh[corner * ShapeCube.VERTEX_SIZE + 3] * cube.textureWidth;
            float v = mesh[corner * ShapeCube.VERTEX_SIZE + 4] * cube.textureHeight;
            bounds[0] = Math.min(bounds[0], u);
            bounds[1] = Math.min(bounds[1], v);
            bounds[2] = Math.max(bounds[2], u);
            bounds[3] = Math.max(bounds[3], v);
        }
        return bounds;
    }
}
