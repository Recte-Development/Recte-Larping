package cc.recte.module.impl.cosmetic;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static cc.recte.module.impl.cosmetic.KnifePoseTest.point;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class PoseBlendTest {
    private static final float[] UP = {0, 1, 0, 0, 0, 0, 1};

    @Test
    void anInterruptedClipCrossFadesIntoTheNewPoseOverEightyMilliseconds() throws IOException {
        KnifeMesh knife = knifeRaisedWhileEquipping();
        PoseBlend blend = new PoseBlend();

        assertArrayEquals(new float[] {0, 1, 0}, weapon(blend.poses(knife, KnifeModel.BAYONET,
                frame(KnifeAnimator.EQUIP, 0.5f, false), 1, 1, 0)), 1e-6f);
        assertArrayEquals(new float[] {0, 1, 0}, weapon(blend.poses(knife, KnifeModel.BAYONET,
                frame(KnifeAnimator.IDLE, 0, true), 1, 1, 0.04)), 1e-6f);
        // Halfway through the fade, eased: 1 - (1 - 0.5)^2 of the way to the rest pose.
        assertArrayEquals(new float[] {0, 0.25f, 0}, weapon(blend.poses(knife, KnifeModel.BAYONET,
                frame(KnifeAnimator.IDLE, 0, false), 1, 1, 0.08)), 1e-5f);
        assertArrayEquals(new float[] {0, 0, 0}, weapon(blend.poses(knife, KnifeModel.BAYONET,
                frame(KnifeAnimator.IDLE, 0, false), 1, 1, 0.13)), 1e-6f);
    }

    @Test
    void aChangedScaleOrALongGapStartsOverWithoutAFade() throws IOException {
        KnifeMesh knife = knifeRaisedWhileEquipping();
        PoseBlend blend = new PoseBlend();
        blend.poses(knife, KnifeModel.BAYONET, frame(KnifeAnimator.EQUIP, 0.5f, false), 1, 1, 0);

        assertArrayEquals(new float[] {0, 0, 0}, weapon(blend.poses(knife, KnifeModel.BAYONET,
                frame(KnifeAnimator.IDLE, 0, true), 1, 1.2f, 0.04)), 1e-6f);
        blend.poses(knife, KnifeModel.BAYONET, frame(KnifeAnimator.EQUIP, 0.5f, false), 1, 1.2f, 0.05);
        assertArrayEquals(new float[] {0, 0, 0}, weapon(blend.poses(knife, KnifeModel.BAYONET,
                frame(KnifeAnimator.IDLE, 0, true), 1, 1.2f, 0.6)), 1e-6f);
    }

    @Test
    void theArmFollowsTheKnifeThroughAFade() throws IOException {
        KnifeMesh knife = knifeRaisedWhileEquipping();
        PoseBlend blend = new PoseBlend();
        // The Karambit has no grip depth, so its palm sits at the knife's origin.
        blend.poses(knife, KnifeModel.KARAMBIT, frame(KnifeAnimator.EQUIP, 0.5f, false), 1, 1, 0);
        blend.poses(knife, KnifeModel.KARAMBIT, frame(KnifeAnimator.IDLE, 0, true), 1, 1, 0.04);

        Affine[] poses = blend.poses(knife, KnifeModel.KARAMBIT, frame(KnifeAnimator.IDLE, 0, false), 1, 1, 0.08);

        assertArrayEquals(new float[] {0, 0.25f, 0}, point(poses[PoseBlend.ARM], 0, 0, 0), 1e-5f);
    }

    /** A knife whose root equip clip lifts it one unit and whose arm stays on it. */
    private static KnifeMesh knifeRaisedWhileEquipping() throws IOException {
        JsonObject header = Knm1.header(3, 0.6f, "body", "blade");
        header.getAsJsonObject("root").add("equip", Knm1.track(UP, UP, UP));
        header.getAsJsonObject("arm").add("equip", Knm1.track(UP, UP, UP));
        return KnifeMesh.parse(Knm1.file(header));
    }

    private static KnifeAnimator.Frame frame(int stage, float progress, boolean interrupted) {
        KnifeAnimator.Frame frame = new KnifeAnimator.Frame();
        frame.stage = stage;
        frame.progress = progress;
        frame.interrupted = interrupted;
        return frame;
    }

    private static float[] weapon(Affine[] poses) {
        return point(poses[PoseBlend.WEAPON], 0, 0, 0);
    }
}
