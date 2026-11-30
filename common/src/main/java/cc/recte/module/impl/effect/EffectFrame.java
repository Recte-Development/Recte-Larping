package cc.recte.module.impl.effect;

/** What the version knows about the frame being drawn. Filled by the version before {@link Effects#render}. */
public final class EffectFrame {
    /** World position that mesh coordinates are relative to: the origin of the version's world model-view. */
    public double originX, originY, originZ;
    /** The eye, in world coordinates. */
    public double cameraX, cameraY, cameraZ;
    /** Unit vectors toward the screen's right and top edges, in world space. */
    public float rightX, rightY, rightZ;
    public float upX, upY, upZ;
    public float partialTicks;
    /** Seconds on the effect clock, which stands still while the game is paused. */
    public double time;
    /** Effect-clock seconds since the previous frame, at most {@link Effects#MAX_FRAME_SECONDS}. */
    public float delta;
    /** The camera is the local player's own first-person view. */
    public boolean firstPerson;
    /** The same state {@link EffectWorld#player} returns, for interpolating with {@link #partialTicks}. */
    public PlayerState player;

    /** Squared distance from the eye. */
    public double distanceSq(double x, double y, double z) {
        double dx = x - cameraX;
        double dy = y - cameraY;
        double dz = z - cameraZ;
        return dx * dx + dy * dy + dz * dz;
    }
}
