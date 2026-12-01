package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KnifeAnimatorTest {
    private static final double FRAME = 0.05;

    private final KnifeAnimator animator = new KnifeAnimator();
    private final Object token = new Object();
    private double time;

    @Test
    void aNewStackPlaysTheEquipClipThenIdles() {
        KnifeAnimator.Frame frame = update(KnifeModel.BUTTERFLY, 0);
        assertEquals(KnifeAnimator.EQUIP, frame.stage);
        assertEquals(0, frame.progress);

        frame = advance(KnifeModel.BUTTERFLY, 0.45);
        assertEquals(KnifeAnimator.EQUIP, frame.stage);
        assertEquals(0.45 / (23 / 30.0), frame.progress, 1e-5);

        assertEquals(KnifeAnimator.IDLE, advance(KnifeModel.BUTTERFLY, 0.4).stage);
    }

    @ParameterizedTest(name = "{0} at speed {1}")
    @CsvSource({
            "BAYONET, 2, 3.6470588",
            "BAYONET, 1, 7.2941176",
            "STILETTO, 0.5, 7.8666667",
            "KARAMBIT, 2, 2.4166667",
            "LUXURY_WATCH, 1, 5.2",
            // Speeds outside 0.5 to 2 are clamped.
            "BUTTERFLY, 5, 2.05",
            "BUTTERFLY, 0.1, 8.2"})
    void inspectLastsTheClipLengthOverRateAndSpeed(KnifeModel model, double speed, double seconds) {
        idleAfterEquip(model);

        assertTrue(animator.startInspect(time, speed));
        KnifeAnimator.Frame frame = advance(model, seconds / 2);
        assertEquals(KnifeAnimator.INSPECT, frame.stage);
        assertEquals(0.5, frame.progress, 1e-4);
        assertEquals(KnifeAnimator.INSPECT, advance(model, seconds / 2 - 0.01).stage);
        assertEquals(KnifeAnimator.IDLE, advance(model, 0.02).stage, "the last inspect frame is the idle pose");
    }

    @Test
    void anUnreadableSpeedPlaysAtTheShowcaseTempo() {
        idleAfterEquip(KnifeModel.STILETTO);

        animator.startInspect(time, Double.NaN);

        assertEquals(0.5, advance(KnifeModel.STILETTO, 118 / 30.0 / 4).progress, 1e-4);
    }

    @Test
    void inspectWaitsForTheEquipClipAndForAnAttackToEnd() {
        update(KnifeModel.STILETTO, 0);
        assertFalse(animator.startInspect(time, 2));

        idleAfterEquip(KnifeModel.STILETTO);
        update(KnifeModel.STILETTO, 0.4f);
        assertFalse(animator.startInspect(time, 2));
    }

    @Test
    void anAttackCutsTheInspectShortAndSaysSo() {
        idleAfterEquip(KnifeModel.BAYONET);
        animator.startInspect(time, 2);
        update(KnifeModel.BAYONET, 0);

        KnifeAnimator.Frame frame = update(KnifeModel.BAYONET, 0.25f);

        assertEquals(KnifeAnimator.ATTACK, frame.stage);
        assertEquals(0.25f, frame.progress);
        assertTrue(frame.interrupted);
        assertEquals(KnifeAnimator.IDLE, update(KnifeModel.BAYONET, 0).stage);
    }

    @Test
    void aHoldOrAGapBetweenFramesDropsTheInspect() {
        idleAfterEquip(KnifeModel.BAYONET);
        animator.startInspect(time, 2);
        update(KnifeModel.BAYONET, 0);
        animator.beginHold();
        KnifeAnimator.Frame frame = update(KnifeModel.BAYONET, 0);
        assertEquals(KnifeAnimator.IDLE, frame.stage);
        assertTrue(frame.interrupted);

        animator.startInspect(time, 2);
        update(KnifeModel.BAYONET, 0);
        time += 0.6;
        assertEquals(KnifeAnimator.IDLE, animator.update(token, KnifeModel.BAYONET, time, 0, false).stage);
    }

    @Test
    void breathesOnlyWhileIdleWithIdleMotionOn() {
        idleAfterEquip(KnifeModel.BAYONET);
        double now = time + FRAME;

        assertEquals(0.003f * (float) Math.sin(now * 1.8),
                animator.update(token, KnifeModel.BAYONET, now, 0, true).bob, 1e-7f);
        assertEquals(0, animator.update(token, KnifeModel.BAYONET, now, 0, false).bob);
        assertEquals(0, animator.update(token, KnifeModel.BAYONET, now, 0.5f, true).bob);
    }

    @Test
    void anotherStackReplaysTheEquipClip() {
        idleAfterEquip(KnifeModel.BAYONET);

        assertEquals(KnifeAnimator.EQUIP, animator.update(new Object(), KnifeModel.BAYONET, time, 0, false).stage);
    }

    private void idleAfterEquip(KnifeModel model) {
        update(model, 0);
        advance(model, model.equipSeconds + FRAME);
        assertEquals(KnifeAnimator.IDLE, update(model, 0).stage);
    }

    /** Frames every 50 ms, the last exactly the given seconds on; returns that last frame. */
    private KnifeAnimator.Frame advance(KnifeModel model, double seconds) {
        double end = time + seconds;
        while (end - time > FRAME) {
            update(model, 0);
        }
        time = end;
        return animator.update(token, model, time, 0, false);
    }

    private KnifeAnimator.Frame update(KnifeModel model, float attack) {
        time += FRAME;
        return animator.update(token, model, time, attack, false);
    }
}
