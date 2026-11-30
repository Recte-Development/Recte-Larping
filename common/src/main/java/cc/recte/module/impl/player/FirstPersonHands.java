package cc.recte.module.impl.player;

import cc.recte.module.impl.ViewModel;

/**
 * What ViewModel changes about first-person hands, for the hand mixins of every version. Each transform method
 * returns a shared transform, valid until the next call, or null while vanilla's placement stands. "Left arm" is the
 * side of the screen a hand is drawn on, which swaps for left-handed players.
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

    /** Applied right before a held item is drawn, in the space 1.9 and later draw it from. */
    public static Transform itemPose(boolean offhand, boolean leftArm) {
        ViewModel viewModel = ViewModel.enabled();
        return viewModel == null ? null : viewModel.itemPose(TRANSFORM.identity(), offhand, leftArm);
    }

    /** Applied around the model of an empty hand's arm. */
    public static Transform armPose(boolean leftArm) {
        ViewModel viewModel = ViewModel.enabled();
        return viewModel == null ? null : viewModel.armPose(TRANSFORM.identity(), leftArm);
    }

    /** The local player's swing duration in ticks, given vanilla's. */
    public static int swingDuration(int ticks) {
        ViewModel viewModel = ViewModel.enabled();
        return viewModel == null ? ticks : viewModel.swingDuration(ticks);
    }
}
