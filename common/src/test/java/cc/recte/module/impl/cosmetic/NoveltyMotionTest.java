package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;

import static cc.recte.module.impl.cosmetic.KnifePoseTest.point;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/** The watch's raise, the Ledger's spin and latch, and the silicone case's spring. */
class NoveltyMotionTest {
    @Test
    void theWatchRisesOverTheFirstAndLastFifthOfItsInspect() {
        assertEquals(0, NoveltyPose.easeInOut(0));
        assertEquals(0.5f, NoveltyPose.easeInOut(0.11f), 1e-6f);
        assertEquals(1, NoveltyPose.easeInOut(0.5f));
        assertEquals(0, NoveltyPose.easeInOut(1));
        assertEquals(0, NoveltyPose.easeInOut(Float.NaN));
    }

    @Test
    void anInterruptedWatchInspectLowersOverAFewFrames() {
        WatchInspect inspect = new WatchInspect();
        inspect.update(frame(KnifeAnimator.INSPECT, 0.5f, false), 1);
        assertEquals(1, inspect.raised);

        inspect.update(frame(KnifeAnimator.ATTACK, 0.1f, true), 1.0);
        assertEquals(1, inspect.raised, 1e-6f);
        inspect.update(frame(KnifeAnimator.ATTACK, 0.2f, false), 1.07);
        assertEquals(0.5f, inspect.raised, 1e-5f);
        inspect.update(frame(KnifeAnimator.ATTACK, 0.3f, false), 1.2);
        assertEquals(0, inspect.raised);
    }

    @Test
    void theGuardPoseBringsTheDialToTheEye() {
        NoveltyPose pose = new NoveltyPose().block(1, 0, 0);

        // At this phase the wobble and lift have not started.
        pose.guard(1, 0.22f, 1);

        assertArrayEquals(new float[] {0.09f, -0.18f, -0.5f}, point(pose.weapon, 0, -0.375f, 0.21f), 1e-5f);
    }

    @Test
    void noRaiseLeavesTheBlockPoseAlone() {
        NoveltyPose pose = new NoveltyPose().block(-1, 0.3f, 0.2f);
        float[] before = point(pose.weapon, 0.1f, 0.2f, 0.3f);

        pose.guard(-1, 0.5f, 0);

        assertArrayEquals(before, point(pose.weapon, 0.1f, 0.2f, 0.3f), 0);
    }

    @Test
    void theLedgerSpinsOnceAroundPerSwing() {
        SwivelSpin spin = new SwivelSpin();
        spin.update(true, 1, 0);
        assertEquals(0, spin.angle(0.1), "the first update after a reset only looks");

        spin.update(false, 0, 1);
        spin.update(true, 0, 1);
        assertEquals(360 * (1 - 0.125), spin.angle(1.25), 1e-3);
        spin.update(true, 1, 1.1);
        assertEquals(0, spin.angle(1.6), "a held swing spins once");
    }

    @Test
    void aSecondSwingLateInATurnAddsAnotherTurn() {
        SwivelSpin spin = new SwivelSpin();
        spin.update(false, 0, 0);
        spin.update(true, 0, 0);
        spin.update(true, 2, 0.1);
        spin.update(true, 0, 0.1);
        assertEquals(360 * (1 - 0.8 * 0.8 * 0.8), spin.angle(0.1), 1e-3, "early: ignored");

        spin.update(true, 3, 0.3);
        spin.update(true, 0, 0.3);
        float started = 360 * (1 - 0.4f * 0.4f * 0.4f);
        assertEquals(started, spin.angle(0.3), 1e-3);
        assertNotEquals(0, spin.angle(0.75));
        assertEquals(0, spin.angle(0.81));
    }

    @Test
    void theLatchFollowsVanillasRaiseOnceThenStaysUp() {
        SwivelSpin spin = new SwivelSpin();
        Object token = new Object();

        assertEquals(0.8f, spin.latch(token, 0.8f, false));
        assertEquals(0.3f, spin.latch(token, 0.3f, false));
        assertEquals(0.3f, spin.latch(token, 0.9f, false), "never lowers again");
        assertEquals(0, spin.latch(token, 0.005f, false));
        assertEquals(0, spin.latch(token, 1, false));
        assertEquals(0.6f, spin.latch(token, 0.6f, true), "while switching, vanilla's lowering shows");
        assertEquals(1, spin.latch(new Object(), 1, false));
    }

    @Test
    void aSwingKicksTheSiliconeCaseAndItRingsOut() {
        SiliconeBend spring = new SiliconeBend();
        Object token = new Object();
        assertEquals(0, spring.update(token, false, 0, 0));
        assertEquals(0, spring.update(token, true, 0, 0.05), "kicked: moving, not displaced yet");

        float swung = spring.update(token, true, 1, 0.1);
        assertEquals(34 / 19.0 * Math.exp(-0.3) * Math.sin(0.95), swung, 1e-5);
        assertEquals(0, spring.update(token, false, 0, 1.3), "rung out after 1.2 seconds");
    }

    @Test
    void aStillCaseOnlySwaysWhileWalking() {
        assertArrayEquals(new float[] {0, 0}, SiliconeBend.sway(0, 1.3f, 0), 0);
        float[] walking = SiliconeBend.sway(0, 1.3f, 0.625f);
        assertArrayEquals(new float[] {0.62f * (float) Math.sin(0.6f), 0.27f * (float) Math.sin(1.5f)}, walking,
                1e-6f);
    }

    @Test
    void theCaseBendsAboveItsBaseAlongAnArc() {
        float[] base = {0.1f, 0.05f, 0};
        float[] baseNormal = {0, 1, 0};
        SiliconeBend.bend(base, baseNormal, 2, 1, 0);
        assertArrayEquals(new float[] {0.1f, 0.05f, 0}, base, 0);

        float bendLength = 0.5f;
        float kappa = bendLength / 0.455f;
        float[] tip = {0, 0.55f, 0};
        float[] tipNormal = {0, 1, 0};
        SiliconeBend.bend(tip, tipNormal, kappa, 1, 0);

        float radius = 1 / kappa;
        assertArrayEquals(new float[] {radius * (1 - (float) Math.cos(bendLength)),
                0.095f + radius * (float) Math.sin(bendLength), 0}, tip, 1e-6f);
        assertArrayEquals(new float[] {(float) Math.sin(bendLength), (float) Math.cos(bendLength), 0}, tipNormal,
                1e-6f);
    }

    private static KnifeAnimator.Frame frame(int stage, float progress, boolean interrupted) {
        KnifeAnimator.Frame frame = new KnifeAnimator.Frame();
        frame.stage = stage;
        frame.progress = progress;
        frame.interrupted = interrupted;
        return frame;
    }
}
