package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HornsAndTailsTest {
    private static final double[] IDENTITY = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0};

    @Test
    void redTexelsTakeTheHornColorAndGreysStay() {
        HornStyle frozen = HornStyle.FROZEN;

        assertEquals(0xFF2A8CFF, HornStyle.recolor(0xFFFF0000, frozen.horn, frozen.fire, frozen.core));
        assertEquals(0xFF808080, HornStyle.recolor(0xFF808080, frozen.horn, frozen.fire, frozen.core));
        assertEquals(0x00000000, HornStyle.recolor(0x00000000, frozen.horn, frozen.fire, frozen.core));
    }

    @Test
    void yellowTexelsTakeTheCoreColor() {
        HornStyle poisoned = HornStyle.POISONED;

        assertEquals(0xFFE8FF5C, HornStyle.recolor(0xFFFFFF00, poisoned.horn, poisoned.fire, poisoned.core));
    }

    @Test
    void theFireFillsUpAndGoesOutWhenTheEmitterJumps() {
        HornFire fire = new HornFire(42);
        for (int frame = 0; frame <= 60; frame++) {
            fire.update(10 + frame / 60.0, 0, 65, 0, 1, 1);
        }
        assertTrue(fire.count() > 100 && fire.count() < HornFire.MAX, "about 130 alive: " + fire.count());

        fire.update(11.02, 5, 65, 0, 1, 1);
        assertEquals(0, fire.count());
    }

    @Test
    void tailsStartHangingFromTheKnot() {
        HeadbandTails tails = new HeadbandTails();
        tails.update(1, IDENTITY, 0, 64, 0, 0, -1, 0, 0.42);

        assertTrue(tails.isReady());
        float[][] left = tails.points()[0];
        assertEquals(0.012f, left[0][0], 1e-6f);
        assertTrue(left[8][1] < left[1][1] - 0.2f, "hanging down: " + left[8][1]);
        float dx = left[8][0] - left[7][0];
        float dy = left[8][1] - left[7][1];
        float dz = left[8][2] - left[7][2];
        assertEquals(0.42 / 8, Math.sqrt(dx * dx + dy * dy + dz * dz), 1e-3);
    }

    @Test
    void tailsSwingBackWhenTheHeadMovesForward() {
        HeadbandTails tails = new HeadbandTails();
        double[] head = IDENTITY.clone();
        for (int frame = 0; frame <= 30; frame++) {
            head[11] = -frame * 0.1;
            tails.update(1 + frame / 60.0, head, 0, 64, 0, 0, -1, 0, 0.42);
        }
        float[][] left = tails.points()[0];
        assertTrue(left[8][2] > left[1][2], "the tail trails behind: " + left[8][2] + " vs " + left[1][2]);
    }
}
