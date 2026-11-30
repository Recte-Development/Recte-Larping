package cc.recte.module.impl.guiworld;

/**
 * What the 3D UI and 3D Click UI modules read from the game each frame. Every version implements it in its own
 * guiworld package and lists it under {@code META-INF/services}; everything runs on the client thread.
 */
public interface WorldView {
    /** A player is in a level and the camera has been set up at least once. */
    boolean isReady();

    /** The current level, compared by identity to notice a change of world; null without one. */
    Object level();

    /** No screen or overlay is open and the mouse is grabbed, so the crosshair aims into the world. */
    boolean isWorldFocused();

    /** The F1 option hides the HUD. */
    boolean isHudHidden();

    /** The camera the last world frame was drawn with, or null before the first one. */
    CameraFrame camera();

    /**
     * Distance from the start to where the segment first meets a block's visual shape, ignoring fluids, or
     * {@link Double#POSITIVE_INFINITY} when the segment is clear.
     */
    double clip(double fromX, double fromY, double fromZ, double toX, double toY, double toZ);

    /** Distance from the camera to the block or entity under the crosshair, or infinity when it aims at nothing. */
    double crosshairDistance();

    /** The window's size in GUI pixels. */
    int guiWidth();

    int guiHeight();

    /** Framebuffer pixels per GUI pixel. */
    int guiScale();
}
