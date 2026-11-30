package cc.recte.gui.anim;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnimationTest {
    private long now;
    private final Animation animation = new Animation(0.0, () -> now);

    private void advanceMillis(long millis) {
        now += millis * 1_000_000L;
    }

    @Test
    void easesFromTheStartToTheTargetOverTheDuration() {
        assertEquals(0.0, animation.animateTo(1.0, 200, Easing.LINEAR), 1e-9);
        advanceMillis(50);
        assertEquals(0.25, animation.value(), 1e-9);
        advanceMillis(150);
        assertEquals(1.0, animation.value(), 1e-9);
        assertTrue(animation.isDone());
    }

    @Test
    void anUnchangedTargetLetsTheRunningEasingContinue() {
        animation.animateTo(1.0, 200, Easing.LINEAR);
        advanceMillis(100);
        assertEquals(0.5, animation.animateTo(1.0, 200, Easing.LINEAR), 1e-9);
        advanceMillis(100);
        assertEquals(1.0, animation.animateTo(1.0, 200, Easing.LINEAR), 1e-9);
    }

    @Test
    void aNewTargetStartsFromTheValueShownAtThatMoment() {
        animation.animateTo(1.0, 100, Easing.LINEAR);
        advanceMillis(40);
        animation.animateTo(0.0, 100, Easing.LINEAR);
        assertEquals(0.4, animation.value(), 1e-9);
        assertFalse(animation.isDone());
        advanceMillis(50);
        assertEquals(0.2, animation.value(), 1e-9);
    }

    @Test
    void defaultsToCubicOut() {
        animation.animateTo(2.0, 100);
        advanceMillis(50);
        assertEquals(2.0 * 0.875, animation.value(), 1e-9);
    }

    @Test
    void snapJumpsWithoutEasing() {
        animation.animateTo(1.0, 500);
        advanceMillis(10);
        animation.snap(0.3);
        assertEquals(0.3, animation.value(), 1e-9);
        assertEquals(0.3, animation.target(), 1e-9);
        assertTrue(animation.isDone());
    }
}
