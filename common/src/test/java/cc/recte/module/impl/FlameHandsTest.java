package cc.recte.module.impl;

import cc.recte.module.impl.chams.FlameSprites;
import cc.recte.module.impl.chams.SpriteBuffer;
import org.junit.jupiter.api.Test;

import static cc.recte.module.impl.SettingValues.set;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlameHandsTest {
    private static final float[] IDENTITY = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1};

    private final FlameHands flames = new FlameHands();
    private final Object world = new Object();
    private final Object player = new Object();

    @Test
    void handsSettingPicksWhichArmsBurn() {
        set(flames, "Hands", "Main Only");
        assertTrue(burn(false, true, true) > 0);
        assertEquals(0, burn(true, false, true));

        set(flames, "Hands", "Off Only");
        assertEquals(0, burn(false, true, true));
        assertTrue(burn(true, false, true) > 0);
    }

    @Test
    void onlyWhenHoldingSkipsEmptyHands() {
        set(flames, "Only When Holding", true);

        assertEquals(0, burn(false, true, false));
        assertTrue(burn(false, true, true) > 0);
    }

    @Test
    void aTeleportDropsTheFlames() {
        assertTrue(burn(false, true, true) > 0);

        flames.sync(world, player, 9, 64, 0);
        SpriteBuffer quads = new SpriteBuffer();
        flames.drawHand(false, true, true, IDENTITY, 0.25, 0, 0, 0, 0, 0, quads);

        assertEquals(0, quads.vertexCount());
    }

    @Test
    void spritesFadeFromTheirCenters() {
        int[] bloom = FlameSprites.bloom();
        int[] glow = FlameSprites.glow();
        int bloomCenter = FlameSprites.BLOOM_SIZE / 2 * FlameSprites.BLOOM_SIZE + FlameSprites.BLOOM_SIZE / 2;
        int glowCenter = FlameSprites.GLOW_SIZE / 2 * FlameSprites.GLOW_SIZE + FlameSprites.GLOW_SIZE / 2;

        assertEquals(229, bloom[bloomCenter] >>> 24, 2);
        assertEquals(255, glow[glowCenter] >>> 24);
        assertEquals(0, bloom[0] >>> 24);
        assertEquals(0, glow[0] >>> 24);
        assertEquals(0xFFFFFF, bloom[bloomCenter] & 0xFFFFFF);
    }

    /** Vertices one hand writes over a short burst of frames, after a sync at the origin. */
    private int burn(boolean leftArm, boolean mainArm, boolean holding) {
        flames.sync(world, player, 0, 64, 0);
        SpriteBuffer quads = new SpriteBuffer();
        for (double time = 0; time < 0.2; time += 0.05) {
            quads.clear();
            flames.drawHand(leftArm, mainArm, holding, IDENTITY, time, 0, 0, 0, 0, 0, quads);
        }
        return quads.vertexCount();
    }
}
