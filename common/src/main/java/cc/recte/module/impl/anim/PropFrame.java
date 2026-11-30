package cc.recte.module.impl.anim;

/** What the versions tell common prop code about the frame before it builds a {@link PropScene}. */
public final class PropFrame {
    public double cameraX;
    public double cameraY;
    public double cameraZ;
    /** The camera's right and up directions, for sprites that face it. */
    public float rightX;
    public float rightY;
    public float rightZ;
    public float upX;
    public float upY;
    public float upZ;
    public float partialTicks;
    /** The local player's interpolated position and model scale. */
    public double feetX;
    public double feetY;
    public double feetZ;
    public float avatarScale = 1f;
    /** The local player's interpolated head yaw in degrees, and whether it crouches. */
    public float headYaw;
    public boolean crouching;
    /** Whether the frame is seen through the local player's eyes. */
    public boolean firstPerson;
    /** The world being drawn, compared by identity, and its game time in ticks with the partial tick added. */
    public Object world;
    public double gameTime;
    public LightSampler light;

    /** The world's light at a point. */
    public interface LightSampler {
        /** 0 to 15: the brighter of block light and sky light less the current sky darkening. */
        int at(double x, double y, double z);
    }
}
