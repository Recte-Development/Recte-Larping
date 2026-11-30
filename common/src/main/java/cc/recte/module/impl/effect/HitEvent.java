package cc.recte.module.impl.effect;

/** The local player hit a living entity this tick. Box coordinates are the target's bounds when it was hit. */
public final class HitEvent {
    public final int entityId;
    public final boolean player;
    public final double minX, minY, minZ;
    public final double maxX, maxY, maxZ;

    public HitEvent(int entityId, boolean player, double minX, double minY, double minZ,
                    double maxX, double maxY, double maxZ) {
        this.entityId = entityId;
        this.player = player;
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
    }

    public double centerX() {
        return (minX + maxX) * 0.5;
    }

    public double centerY() {
        return (minY + maxY) * 0.5;
    }

    public double centerZ() {
        return (minZ + maxZ) * 0.5;
    }

    public double width() {
        return maxX - minX;
    }

    public double height() {
        return maxY - minY;
    }
}
