package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoinRingTest {
    private static final List<CryptoCoin> ALL = Arrays.asList(CryptoCoin.values());
    private static final Object LEVEL = new Object();
    /** Open air with a floor at y = 0. */
    private static final CoinRing.Blocks FLOOR = (fromX, fromY, fromZ, toX, toY, toZ, liquids, hit) -> {
        if (toY >= 0) {
            return false;
        }
        double t = fromY / (fromY - toY);
        hit[0] = fromX + (toX - fromX) * t;
        hit[1] = 0;
        hit[2] = fromZ + (toZ - fromZ) * t;
        return true;
    };

    private final CoinRing ring = new CoinRing();

    private boolean frame(double seconds, int count, List<CryptoCoin> kinds) {
        return ring.update(seconds, LEVEL, 0, 1.62, 0, false, 0, false, FLOOR, count, 1.3, 1.2, 1.0, true, true,
                kinds);
    }

    @Test
    void theIncludedKindsFillTheSlotsInTurn() {
        frame(10, 7, Arrays.asList(CryptoCoin.BITCOIN, CryptoCoin.MONERO));

        assertEquals(7, ring.coinCount());
        for (int i = 0; i < 7; i++) {
            assertEquals(i % 2 == 0 ? CryptoCoin.BITCOIN : CryptoCoin.MONERO, ring.coin(i).kind);
        }
    }

    @Test
    void theFirstFrameShowsEveryCoinAtFullSizeOnTheCircle() {
        assertTrue(frame(10, 5, ALL));

        assertEquals(5, ring.coinCount());
        CoinRing.Coin first = ring.coin(0);
        assertEquals(1.3f * 0.6f, first.scale, 1e-6f);
        assertEquals(1.2, first.x, 1e-9);
        assertEquals(0, first.z, 1e-9);
        assertEquals(1.62 - 0.35, first.y, 1e-9);
        CoinRing.Coin second = ring.coin(1);
        assertEquals(Math.cos(Math.PI * 2 / 5) * 1.2, second.x, 1e-9);
        assertEquals(Math.sin(Math.PI * 2 / 5) * 1.2, second.z, 1e-9);
    }

    @Test
    void nothingShowsWithNoKindIncluded() {
        assertFalse(frame(10, 5, Collections.<CryptoCoin>emptyList()));
        assertEquals(0, ring.coinCount());
    }

    @Test
    void addedCoinsGrowInOverAboutHalfASecond() {
        frame(10, 2, ALL);
        frame(10.05, 3, ALL);
        float growing = ring.coin(2).scale;
        assertTrue(growing > 0 && growing < 0.78f * 0.5f, "after 0.05 s: " + growing);

        for (int step = 2; step <= 20; step++) {
            frame(10 + step * 0.05, 3, ALL);
        }
        assertEquals(0.78f, ring.coin(2).scale, 0.01f);
    }

    @Test
    void aCoinInsideAWallIsPulledBackToItsSurface() {
        CoinRing.Blocks wall = (fromX, fromY, fromZ, toX, toY, toZ, liquids, hit) -> {
            if (liquids || toX < 1) {
                return false;
            }
            double t = (1 - fromX) / (toX - fromX);
            hit[0] = 1;
            hit[1] = fromY + (toY - fromY) * t;
            hit[2] = fromZ + (toZ - fromZ) * t;
            return true;
        };
        ring.update(10, LEVEL, 0, 1.62, 0, false, 0, false, wall, 1, 1.3, 1.2, 1.0, false, true, ALL);

        CoinRing.Coin coin = ring.coin(0);
        double along = Math.hypot(1.2, 0.35);
        assertEquals(1 - 0.3 * 0.78 * 1.2 / along, coin.x, 1e-6);
    }

    @Test
    void theShadowFadesWithHeightAboveTheGround() {
        frame(10, 1, ALL);

        CoinRing.Coin coin = ring.coin(0);
        assertEquals(0.012, coin.shadowY, 1e-9);
        double fall = 1 - (1.27 - 0.012) / 4.5;
        assertEquals(fall * fall * 0.4, coin.shadowAlpha, 1e-6);
    }

    @Test
    void aSwingAddsAFullTurnEasedOut() {
        frame(10, 1, ALL);
        float before = ring.coin(0).spin;
        ring.update(10.1, LEVEL, 0, 1.62, 0, true, 1, false, FLOOR, 1, 1.3, 1.2, 1.0, false, true, ALL);
        float during = ring.coin(0).spin;
        double expected = (before + 0.1 * 1.6 + (1 - Math.pow(1 - 0.1 / 0.65, 3)) * Math.PI * 2) % (Math.PI * 2);
        assertEquals(expected, during, 1e-5);

        for (int step = 2; step <= 8; step++) {
            ring.update(10 + step * 0.1, LEVEL, 0, 1.62, 0, true, step, false, FLOOR, 1, 1.3, 1.2, 1.0, false,
                    true, ALL);
        }
        assertEquals((before + 0.8 * 1.6) % (Math.PI * 2), ring.coin(0).spin, 1e-5);
    }

    @Test
    void sparksAreCappedForTheWholeRing() {
        for (int step = 0; step < 400; step++) {
            frame(10 + step * 0.1, 12, ALL);
        }
        assertEquals(CoinRing.MAX_SPARKS, ring.sparkCount());
    }

    @Test
    void firstPersonHidesTheRingUnlessAsked() {
        assertFalse(ring.update(10, LEVEL, 0, 1.62, 0, false, 0, true, FLOOR, 5, 1.3, 1.2, 1.0, true, false, ALL));
        assertTrue(ring.update(10.05, LEVEL, 0, 1.62, 0, false, 0, true, FLOOR, 5, 1.3, 1.2, 1.0, true, true, ALL));
    }
}
