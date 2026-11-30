package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CharacterRigTest {
    private static CharacterRig rig() {
        PetMesh sahur = PetMeshes.sahur();
        assertNotNull(sahur);
        return CharacterRig.of(sahur);
    }

    @Test
    void capsEveryCutWithAFan() {
        CharacterRig rig = rig();

        assertEquals(1800 + 244, rig.triangleCount());
        int[] perJoint = new int[5];
        for (int t = 0; t < 1800; t++) {
            perJoint[rig.joints[t * 3]]++;
        }
        assertTrue(perJoint[1] > 300 && perJoint[3] > 200 && perJoint[4] > 200 && perJoint[2] > 50,
                "arms and legs found: " + java.util.Arrays.toString(perJoint));
    }

    @Test
    void theRightHandSitsAtTheBatGripStandingStill() {
        CharacterRig rig = rig();
        rig.animate(0, 0);
        float s = rig.unitScale();

        float[] hand = rig.hand(true, s, s);
        assertEquals(-0.1049f, hand[0], 1e-3f);
        assertEquals(0.5932f, hand[1], 1e-3f);
        assertEquals(-0.0899f, hand[2], 1e-3f);
    }

    @Test
    void walkingSwingsTheLegsButKeepsAFootOnTheFloor() {
        CharacterRig rig = rig();
        int foot = -1;
        for (int i = 0; i < rig.joints.length && foot < 0; i++) {
            if (rig.joints[i] == 3 && rig.vertices[i * 5 + 1] < -0.25f) {
                foot = i;
            }
        }
        rig.animate(0, 0);
        float rest = rig.posed[foot * 3 + 2];
        rig.animate(0, 1);
        float walking = rig.posed[foot * 3 + 2];
        float lowest = Float.MAX_VALUE;
        for (int i = 0; i < rig.colors.length; i++) {
            if (rig.joints[i] >= 3) {
                lowest = Math.min(lowest, rig.posed[i * 3 + 1]);
            }
        }

        assertTrue(Math.abs(walking - rest) > 0.02f, "the right foot swings: " + rest + " -> " + walking);
        assertEquals(rig.minY, lowest, 1e-5f);
    }
}
