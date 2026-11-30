package cc.recte.module.impl.anim;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class YartTest {
    private final FakeEmoteHost host = new FakeEmoteHost();

    private static Smoke.Session session() throws IOException {
        return new Smoke.Session(new Smoke.Model(EmoteProp.YART, EmoteCatalog.bundled("yart_hit")), 0, 0, 0);
    }

    /** A session whose draw was held until tick 50: 30 extra ticks, so the exhale holds 13 longer. */
    private static Smoke.Session drawnFor30() throws IOException {
        Smoke.Session session = session();
        session.startDrawing();
        assertTrue(session.extendDraw(50));
        session.endDraw(50);
        assertEquals(30, session.extraDraw());
        assertEquals(13, session.exhaleHold());
        return session;
    }

    @ParameterizedTest(name = "tick {0} shows frame {1}")
    @CsvSource({"10, 10", "20, 20", "35, 20", "50, 20", "58, 28", "68, 38", "70, 38", "81, 38", "85, 42", "93, 50"})
    void aLongDrawHoldsTheInhaleThenTheExhale(int tick, float frame) throws IOException {
        assertEquals(frame, drawnFor30().pose(tick), 1e-6f);
    }

    @Test
    void theDrawIsCappedAt60Ticks() throws IOException {
        Smoke.Session session = session();
        session.startDrawing();
        assertTrue(session.extendDraw(79));
        assertFalse(session.extendDraw(80));
        assertEquals(20f, session.pose(200), 0f);
    }

    @ParameterizedTest(name = "tick {0} blows {1}")
    @CsvSource({"32, 0", "33, 0.55", "34, 0.775", "35, 1", "40, 0.75", "46, 0.45", "47, 0"})
    void theExhaleSwellsAndFades(int tick, float strength) throws IOException {
        assertEquals(strength, session().exhale(tick), 1e-5f);
    }

    @ParameterizedTest(name = "tick {0} blows {1}")
    @CsvSource({"63, 0.55", "76, 0.775", "89, 0.45", "90, 0"})
    void aLongDrawStretchesTheExhale(int tick, float strength) throws IOException {
        assertEquals(strength, drawnFor30().exhale(tick), 1e-5f);
    }

    @ParameterizedTest(name = "tick {0} coughs out {1}")
    @CsvSource({"33, 0.6", "34, 0.775", "35, 0", "40, 0.75", "41, 0.7"})
    void collapsedLungsCoughTheSmokeOutInBursts(int tick, float strength) throws IOException {
        Smoke.Session session = session();
        session.collapse();
        assertEquals(strength, session.exhale(tick), 1e-5f);
    }

    @ParameterizedTest(name = "tick {0} coughs {1}")
    @CsvSource({"0, 0", "1, 0.74622", "2, 0.51972", "7, 0", "8, 0.93170", "50, 0.65118", "100, 0.24152", "120, 0"})
    void coughsComeInBurstsThatDieDown(float time, float cough) {
        assertEquals(cough, Lungs.coughCurve(time), 1e-4f);
    }

    @ParameterizedTest(name = "frame {0} glows {1}")
    @CsvSource({"0, 0", "5, 0", "7, 0.19281", "9, 0.44270", "20, 1", "30, 0.52903", "55, 0.16935", "60, 0"})
    void theEmberGlowsWhileDrawing(float frame, float glow) {
        assertEquals(glow, YartProps.glow(EmoteProp.YART, frame), 1e-4f);
    }

    @ParameterizedTest(name = "frame {0} lights {1}")
    @CsvSource({"0, 0", "4, 0.06481", "10, 0.25", "20, 1", "30, 0.25", "52, 0.162", "60, 0"})
    void theVapeLightsUpWhileFiring(float frame, float glow) {
        assertEquals(glow, YartProps.glow(EmoteProp.VAPE, frame), 1e-4f);
    }

    @Test
    void theHashMatchesTheShaderFormula() {
        assertEquals(0.18292f, Smoke.hash(0, 1), 1e-4f);
        assertEquals(0.06781f, Smoke.hash(5, 8), 1e-4f);
        assertEquals(0.93278f, Smoke.hash(12, 41), 1e-4f);
    }

    @Test
    void aPlainHitFillsTheLungsBy17AndDrainsAfter() {
        YartPlayer player = new YartPlayer();
        Lungs lungs = new Lungs();
        assertNull(player.start(EmoteProp.YART, host, false, false));
        int inhaled = 0;
        while (player.isActive()) {
            boolean inhaling = player.tick(host, false, false);
            inhaled += inhaling ? 1 : 0;
            lungs.step(inhaling, player.isActive(), true);
        }
        assertEquals(17, inhaled);
        // The tick the hit ends on already drains half a breath.
        assertEquals(16.5f / Lungs.CAPACITY, lungs.fullness(), 1e-6f);
        lungs.step(false, false, true);
        assertEquals(16f / Lungs.CAPACITY, lungs.fullness(), 1e-6f);
    }

    @Test
    void cappedHitsWarnOnceAndCollapseTheThirdTime() {
        YartPlayer player = new YartPlayer();
        Lungs lungs = new Lungs();
        int warnings = 0;
        int collapses = 0;
        for (int hit = 0; hit < 3 && collapses == 0; hit++) {
            assertNull(player.start(EmoteProp.YART, host, true, false));
            while (player.prop() != null) {
                boolean inhaling = player.tick(host, true, false);
                Lungs.Change change = lungs.step(inhaling, player.isActive(), true);
                warnings += change == Lungs.Change.WARN ? 1 : 0;
                if (change == Lungs.Change.COLLAPSE) {
                    collapses++;
                    player.collapse();
                }
            }
        }
        assertEquals(1, warnings);
        assertEquals(1, collapses);
        assertTrue(lungs.isCollapsed());
    }

    @Test
    void aCollapseRefusesHitsFor300TicksThenRecovers() {
        Lungs lungs = new Lungs();
        for (int i = 0; i < 199; i++) {
            assertEquals(Lungs.Change.NONE == lungs.step(true, true, true), i != 149);
        }
        assertEquals(Lungs.Change.COLLAPSE, lungs.step(true, true, true));
        for (int i = 0; i < 4; i++) {
            lungs.step(false, false, true);
        }
        assertEquals(0.6f * 0.59326f, lungs.overlay(0.5f), 1e-4f);
        for (int i = 4; i < 299; i++) {
            assertEquals(Lungs.Change.NONE, lungs.step(false, false, true));
        }
        assertEquals(Lungs.Change.RECOVERED, lungs.step(false, false, true));
        assertEquals(0f, lungs.fullness(), 0f);
    }

    @Test
    void hitsAreRefusedWhileTheyCannotShow() {
        YartPlayer player = new YartPlayer();
        assertEquals("an emote is playing", player.start(EmoteProp.VAPE, host, false, true));
        host.usingMainHand = true;
        assertEquals("using the main-hand item", player.start(EmoteProp.VAPE, host, false, false));
        host.usingMainHand = false;
        host.alive = false;
        assertEquals("no living player", player.start(EmoteProp.VAPE, host, false, false));
    }

    @Test
    void walkingOnDoesNotStopTheHitButAnEmoteDoes() {
        YartPlayer player = new YartPlayer();
        player.start(EmoteProp.YART, host, false, false);
        host.movement = true;
        host.x = 3;
        player.tick(host, false, false);
        assertTrue(player.isActive());
        player.tick(host, false, true);
        assertFalse(player.isActive());
        assertTrue(player.weight(0f) > 0f);
    }

    @Test
    void puffsComeOutWithTheExhaleAndStayWhereTheyWereBlown() throws IOException {
        Smoke.Session session = session();
        for (int tick = 0; tick <= 64; tick++) {
            session.record(tick, 0.1 * tick, 0, 0, 0f, 1f, false, 0.1, 0, 0);
        }
        assertTrue(session.puffs(25f, Integer.MAX_VALUE, false).isEmpty());
        assertFalse(session.puffs(40f, Integer.MAX_VALUE, false).isEmpty());
        assertTrue(session.puffs(200f, Integer.MAX_VALUE, false).isEmpty());
    }
}
