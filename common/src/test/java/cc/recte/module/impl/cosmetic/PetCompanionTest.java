package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PetCompanionTest {
    private static final double SCALE = 1.3;
    private final PetCompanion pet = new PetCompanion();
    private final PetCompanion.Scene scene = new PetCompanion.Scene();

    PetCompanionTest() {
        scene.level = new Object();
        scene.player = new Object();
        scene.eyeY = 1.62;
        scene.lookZ = 1;
        scene.targetZ = 6;
        scene.targetY = 1.62;
        scene.blocks = (fromX, fromY, fromZ, toX, toY, toZ, liquids, hit) -> false;
    }

    private boolean frame(double seconds) {
        return pet.update(seconds, scene, PetStyle.DRAGON, false, SCALE, PetCompanion.Position.SHOULDER, true, true,
                0xFFEAEAEA);
    }

    @Test
    void appearsAtTheShoulderAnchorOnTheFirstFrame() {
        assertTrue(frame(10));

        assertEquals(-0.72 * SCALE, pet.centerX(), 1e-9);
        assertEquals(1.62 + 0.28 * SCALE, pet.centerY(), 1e-9);
        assertEquals(-0.35, pet.centerZ(), 1e-9);
    }

    @Test
    void springsAfterYouAndSettlesThere() {
        frame(10);
        scene.eyeX = 2;
        frame(10.05);
        assertTrue(pet.centerX() > -0.72 * SCALE && pet.centerX() < 2 - 0.72 * SCALE, "on its way");

        for (int step = 2; step <= 100; step++) {
            frame(10 + step * 0.05);
        }
        assertEquals(2 - 0.72 * SCALE, pet.centerX(), 1e-3);
    }

    @Test
    void jumpsStraightToYouFromTwentyBlocksAway() {
        frame(10);
        scene.eyeX = 25;
        frame(10.05);

        assertEquals(25 - 0.72 * SCALE, pet.centerX(), 1e-3);
    }

    @Test
    void keepsOutOfTheWallBetweenYouAndItsAnchor() {
        scene.blocks = (fromX, fromY, fromZ, toX, toY, toZ, liquids, hit) -> {
            if (liquids || toX > -0.5) {
                return false;
            }
            double t = (-0.5 - fromX) / (toX - fromX);
            hit[0] = -0.5;
            hit[1] = fromY + (toY - fromY) * t;
            hit[2] = fromZ + (toZ - fromZ) * t;
            return true;
        };
        frame(10);

        assertTrue(pet.centerX() > -0.5, "pulled back toward you: " + pet.centerX());
    }

    @Test
    void hidesInFirstPersonUnlessAskedButKeepsMoving() {
        scene.firstPerson = true;
        assertFalse(pet.update(10, scene, PetStyle.GHOST, false, SCALE, PetCompanion.Position.ORBIT, true, false,
                0xFFEAEAEA));
        assertTrue(pet.update(10.05, scene, PetStyle.GHOST, false, SCALE, PetCompanion.Position.ORBIT, true, true,
                0xFFEAEAEA));
    }

    @Test
    void dropsAboutFifteenSparksASecondWhileStill() {
        for (int step = 0; step <= 10; step++) {
            frame(10 + step * 0.05);
        }
        assertEquals(7, pet.sparkCount(), 1);
    }
}
