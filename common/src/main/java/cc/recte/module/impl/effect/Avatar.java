package cc.recte.module.impl.effect;

/** Another player as the version saw them: where they stand, and the skin a version needs to draw their parts. */
public final class Avatar {
    public static final int HAT = 1;
    public static final int JACKET = 1 << 1;
    public static final int LEFT_SLEEVE = 1 << 2;
    public static final int RIGHT_SLEEVE = 1 << 3;
    public static final int LEFT_PANTS = 1 << 4;
    public static final int RIGHT_PANTS = 1 << 5;

    public double x, y, z;
    /** Degrees, Minecraft convention. */
    public float bodyYaw;
    /** Both halves of the player's UUID mixed, for per-player randomness. */
    public long uuidBits;
    /** The skin texture, in the version's own type; common code only passes it back. */
    public Object skin;
    public boolean slim;
    /** The outer skin layers shown, as a mask of the constants above. */
    public int layers;
}
