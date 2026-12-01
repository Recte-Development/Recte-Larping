package cc.recte.module.impl.cosmetic;

/**
 * What Sword Skins reads from the game outside the hand renderer, and where it hands over its textures. Each version
 * provides one through {@link cc.recte.platform.Services}. Called on the client thread; the player's state only while
 * {@link #inWorld} holds.
 */
public interface KnifeGame {
    int MAIN_HAND = 0;
    int OFF_HAND = 1;
    int NO_HAND = -1;

    /** A world and the local player exist. */
    boolean inWorld();

    /** The game is paused, and its clock with it. */
    boolean paused();

    /** The hotbar slot, 0 to 8. */
    int selectedSlot();

    /** What the local player holds in {@link #MAIN_HAND} or {@link #OFF_HAND}. */
    HeldItem held(int hand);

    /** The hand whose swing animation is playing, or {@link #NO_HAND}. */
    int swingingHand();

    boolean usingItem();

    /**
     * Registers row-major ARGB pixels as the texture {@code recte:<name>}, nearest filtered and repeating, replacing
     * the texture of that name if there was one. Called while drawing a hand, on the render thread.
     */
    void upload(String name, int width, int height, int[] argb);
}
