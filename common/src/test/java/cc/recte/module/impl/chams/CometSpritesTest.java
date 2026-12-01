package cc.recte.module.impl.chams;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CometSpritesTest {
    @Test
    void glowFallsOffLikeTheReferenceSprite() {
        assertEquals(1, CometSprites.glow(0), 1e-9);
        assertEquals(0.58, CometSprites.glow(0.25), 0.01);
        assertEquals(0.17, CometSprites.glow(0.5), 0.01);
        assertTrue(CometSprites.glow(0.875) < 0.02);
        assertEquals(0, CometSprites.glow(1));
    }

    @Test
    void discIsSolidWithASoftEdge() {
        assertEquals(1, CometSprites.disc(0.7, 32));
        assertEquals(0.5, CometSprites.disc(0.81, 32), 1e-9);
        assertEquals(0, CometSprites.disc(0.9, 32));
    }

    @Test
    void theTrailTexelIsOpaqueWhite() {
        int[] pixels = CometSprites.pixels();
        int x = (int) (CometSprites.SOLID_U * CometSprites.WIDTH);
        int y = (int) (CometSprites.SOLID_V * CometSprites.HEIGHT);

        assertEquals(0xFFFFFFFF, pixels[y * CometSprites.WIDTH + x]);
        assertEquals(CometSprites.WIDTH * CometSprites.HEIGHT, pixels.length);
    }
}
