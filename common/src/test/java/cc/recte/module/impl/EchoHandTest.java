package cc.recte.module.impl;

import cc.recte.module.impl.chams.ScreenShader;
import cc.recte.theme.Theme;
import org.junit.jupiter.api.Test;

import static cc.recte.module.impl.SettingValues.set;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EchoHandTest {
    private static final long FRAME = 16_000_000L;

    private final EchoHand echo = new EchoHand();
    private final Object world = new Object();
    private final Object player = new Object();

    @Test
    void restartsTheHistoryOnlyWhenItWouldBeStale() {
        assertTrue(frame(0, world, 0, 0));
        assertFalse(frame(FRAME, world, 1, 0));

        Object other = new Object();
        assertTrue(frame(2 * FRAME, other, 1, 0), "a new world");
        assertTrue(frame(3 * FRAME, other, 30, 0), "a teleport of more than 16 blocks");
        assertFalse(frame(4 * FRAME, other, 40, 0), "a 10 block move");
        assertTrue(frame(4 * FRAME + 300_000_000L, other, 40, 0), "the hands were not drawn for 0.3 s");

        set(echo, "Mode", "Flame");
        assertTrue(frame(5 * FRAME + 300_000_000L, other, 40, 0), "the material changed");
    }

    @Test
    void passesFrameTimeClampedToATenthOfASecond() {
        frame(0, world, 0, 0);
        frame(FRAME, world, 0, 0);
        assertEquals(0.016f, parameters(false)[11], 1e-6f);
        frame(FRAME + 200_000_000L, world, 0, 0);
        assertEquals(0.1f, parameters(false)[11], 1e-6f);
    }

    @Test
    void swayLagsBehindCameraTurnsWithinItsLimit() {
        frame(0, world, 0, 0);
        float previous = 0;
        for (int i = 1; i <= 20; i++) {
            frame(i * FRAME, world, 0, i * 90f);
            float offset = parameters(false)[8];
            assertTrue(offset > 0 && offset <= 0.075f, "offset " + offset + " after " + i + " turns");
            previous = offset;
        }
        // Turning stops: the spring settles back toward the middle.
        for (int i = 21; i <= 80; i++) {
            frame(i * FRAME, world, 0, 20 * 90f);
        }
        assertTrue(Math.abs(parameters(false)[8]) < previous / 10);
    }

    @Test
    void flameColorFollowsItsSource() {
        set(echo, "Mode", "Flame");
        assertEquals(ScreenShader.ECHO_FLAME, echo.shader());
        assertEquals(0xE6 / 255f, parameters(true)[15], 1e-6f);

        set(echo, "Flame Color", "Client");
        float[] block = parameters(true);
        assertEquals((Theme.ACCENT >> 16 & 0xFF) / 255f, block[12], 1e-6f);
        assertEquals(0xE6 / 255f, block[15], 1e-6f);
        assertEquals(1, block[6]);
    }

    @Test
    void drawsOnlyWhatTheMaterialAllows() {
        assertTrue(echo.draws(false));
        set(echo, "Echo Trail", false);
        assertFalse(echo.draws(true));

        set(echo, "Mode", "Flame");
        assertTrue(echo.draws(false));
        set(echo, "Only Items", true);
        assertFalse(echo.draws(false));
        assertTrue(echo.draws(true));
    }

    private boolean frame(long nanos, Object world, double x, float yaw) {
        return echo.beginFrame(nanos, world, player, x, 64, 0, yaw, 0);
    }

    private float[] parameters(boolean composite) {
        return echo.parameters(new float[24], 1920, 1080, composite);
    }
}
