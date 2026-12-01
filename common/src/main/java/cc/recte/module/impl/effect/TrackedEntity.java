package cc.recte.module.impl.effect;

/** An entity near the local player: where it is now and was a tick ago, and the size of its box. */
public final class TrackedEntity {
    public final int entityId;
    public final boolean living;
    /** Arrows, thrown items and other projectiles. */
    public final boolean projectile;
    public final double x, y, z;
    public final double prevX, prevY, prevZ;
    public final float width, height;

    public TrackedEntity(int entityId, boolean living, boolean projectile, double x, double y, double z,
                         double prevX, double prevY, double prevZ, float width, float height) {
        this.entityId = entityId;
        this.living = living;
        this.projectile = projectile;
        this.x = x;
        this.y = y;
        this.z = z;
        this.prevX = prevX;
        this.prevY = prevY;
        this.prevZ = prevZ;
        this.width = width;
        this.height = height;
    }
}
