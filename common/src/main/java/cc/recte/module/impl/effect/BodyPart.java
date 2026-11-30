package cc.recte.module.impl.effect;

/** The six boxes of a player model, with where each box's center sits in model pixels: x across, y down from the neck. */
public enum BodyPart {
    HEAD(0f, 0f, -4f, Avatar.HAT),
    BODY(0f, 0f, 6f, Avatar.JACKET),
    RIGHT_ARM(-6f, -5.5f, 6f, Avatar.RIGHT_SLEEVE),
    LEFT_ARM(6f, 5.5f, 6f, Avatar.LEFT_SLEEVE),
    RIGHT_LEG(-1.9f, -1.9f, 18f, Avatar.RIGHT_PANTS),
    LEFT_LEG(1.9f, 1.9f, 18f, Avatar.LEFT_PANTS);

    private final float boxX;
    private final float slimBoxX;
    public final float boxY;
    /** The {@link Avatar} layer flag of this part's outer layer. */
    public final int layer;

    BodyPart(float boxX, float slimBoxX, float boxY, int layer) {
        this.boxX = boxX;
        this.slimBoxX = slimBoxX;
        this.boxY = boxY;
        this.layer = layer;
    }

    public float boxX(boolean slim) {
        return slim ? slimBoxX : boxX;
    }
}
