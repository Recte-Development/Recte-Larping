package cc.recte.module.impl.player;

import cc.recte.module.impl.SwingAnimation;
import cc.recte.module.impl.ViewModel;

/**
 * What ViewModel and SwingAnimation change about first-person hands, for the hand mixins of every version. Each
 * transform method returns a shared transform, valid until the next call, or null while vanilla's placement stands.
 * "Left arm" is the side of the screen a hand is drawn on, which swaps for left-handed players.
 */
public final class FirstPersonHands {
    private static final Transform TRANSFORM = new Transform();

    private FirstPersonHands() {
    }

    /** Applied to a hand in camera space, before vanilla places its arm or item. */
    public static Transform handOffset(boolean offhand, boolean leftArm) {
        ViewModel viewModel = ViewModel.enabled();
        return viewModel == null ? null : viewModel.offset(TRANSFORM.identity(), offhand, leftArm);
    }

    /**
     * Whether SwingAnimation positions and swings this hand's item, replacing vanilla's swing translation, arm
     * position and attack rotation with {@link #swing}.
     */
    public static boolean replacesSwing(boolean offhand) {
        return !offhand && SwingAnimation.enabled() != null;
    }

    /** The preset's transform at raw swing progress 0..1. Only while {@link #replacesSwing} holds. */
    public static Transform swing(boolean leftArm, float swingProgress) {
        return SwingAnimation.enabled().swing(TRANSFORM.identity(), leftArm, swingProgress);
    }

    /**
     * 1.8.9 freezes the swing while a sword blocks. With SwingAnimation on, a swing that is under way plays on in
     * the block pose, as block-hitting looked in 1.7.
     */
    public static boolean swingsWhileBlocking() {
        return SwingAnimation.enabled() != null;
    }

    /**
     * Applied right before a held item is drawn, in the frame 1.9 and later draw it from. Ticks is the game time in
     * ticks including the partial tick, which drives Item 360.
     */
    public static Transform itemPose(boolean offhand, boolean leftArm, float ticks) {
        ViewModel viewModel = ViewModel.enabled();
        SwingAnimation swingAnimation = SwingAnimation.enabled();
        boolean spins = swingAnimation != null && swingAnimation.spinsItems();
        if (viewModel == null && !spins) {
            return null;
        }
        TRANSFORM.identity();
        if (viewModel != null) {
            viewModel.itemPose(TRANSFORM, offhand, leftArm);
        }
        if (spins) {
            swingAnimation.spin(TRANSFORM, ticks);
        }
        return TRANSFORM;
    }

    /** Applied around the model of an empty hand's arm. */
    public static Transform armPose(boolean leftArm) {
        ViewModel viewModel = ViewModel.enabled();
        return viewModel == null ? null : viewModel.armPose(TRANSFORM.identity(), leftArm);
    }

    /** The local player's swing duration in ticks, given vanilla's: SwingAnimation's Slow, then ViewModel's speed. */
    public static int swingDuration(int ticks) {
        SwingAnimation swingAnimation = SwingAnimation.enabled();
        ViewModel viewModel = ViewModel.enabled();
        int duration = swingAnimation == null ? ticks : swingAnimation.swingDuration(ticks);
        return viewModel == null ? duration : viewModel.swingDuration(duration);
    }
}
