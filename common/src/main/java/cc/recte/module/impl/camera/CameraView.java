package cc.recte.module.impl.camera;

/**
 * What Zoom and Waypoints read from the game beyond the platform API. Each version provides one through
 * {@link cc.recte.platform.Services}; it is called on the client thread.
 */
public interface CameraView {
    /** The loaded level, compared by identity to notice a world or dimension change; null outside a world. */
    Object level();

    /** The local player entity, compared by identity to notice a respawn; null outside a world. */
    Object player();

    /**
     * True while a zoom may engage: the player is alive, awake and not looking through a spyglass, no screen or
     * overlay is open, and the game window has focus.
     */
    boolean canZoom();

    /** The folder name of the singleplayer world being played; null on a server and outside a world. */
    String singleplayerWorld();
}
