package cc.recte.module.impl;

import cc.recte.module.impl.anim.FakeEmoteHost;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static cc.recte.module.impl.SettingValues.set;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IdleEmoteTest {
    private final FakeEmoteHost host = new FakeEmoteHost();
    private final Emotes emotes = new Emotes();
    private final IdleEmote idle = new IdleEmote(emotes, new Yart(emotes));

    @BeforeEach
    void enableIdleEmoteWithTheShortestDelay() {
        idle.setEnabled(true);
        set(idle, "Delay", 1.0);
    }

    private void tick(int times) {
        for (int i = 0; i < times; i++) {
            emotes.tick(host);
            idle.tick(host);
        }
    }

    @Test
    void startsAfterTheDelaySpentStandingStill() {
        tick(19);
        assertFalse(emotes.isEmoting());

        tick(1);

        assertTrue(emotes.isPlayingIdle());
    }

    @Test
    void movingRestartsTheWait() {
        tick(15);
        host.horizontalSpeedSquared = 0.01;
        tick(1);
        host.horizontalSpeedSquared = 0;
        tick(15);

        assertFalse(emotes.isEmoting());
    }

    @Test
    void keepsLoopingWhileYouStandAndStopsWhenYouMove() {
        tick(20);
        tick(200);
        assertTrue(emotes.isPlayingIdle());

        host.movement = true;
        tick(1);

        assertFalse(emotes.isPlayingIdle());
    }

    @Test
    void waitsForAWheelEmoteToFinish() {
        emotes.setEnabled(true);
        emotes.tick(host);
        set(emotes, "Third Person", false);
        emotes.play(3);
        tick(40);

        assertTrue(emotes.isPlaying());
        assertFalse(emotes.isPlayingIdle());
        emotes.setEnabled(false);
    }

    @Test
    void turningItOffEndsItsEmoteAtOnceUnlessEmotesTicksTheBlendOut() {
        tick(20);
        idle.setEnabled(false);
        assertFalse(emotes.isEmoting());

        emotes.setEnabled(true);
        idle.setEnabled(true);
        tick(20);
        idle.setEnabled(false);
        assertTrue(emotes.isEmoting());
        assertFalse(emotes.isPlaying());
        emotes.setEnabled(false);
    }

    @Test
    void turningEmotesOffKeepsTheIdleEmote() {
        emotes.setEnabled(true);
        tick(20);

        emotes.setEnabled(false);
        tick(5);

        assertTrue(emotes.isPlayingIdle());
    }
}
