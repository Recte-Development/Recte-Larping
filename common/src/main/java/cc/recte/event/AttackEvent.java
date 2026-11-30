package cc.recte.event;

/** Posted by {@link cc.recte.Recte#onAttack} when the local player hits an entity, after module hooks ran. */
public final class AttackEvent {
    private final boolean targetIsPlayer;
    private final double x;
    private final double y;
    private final double z;

    public AttackEvent(boolean targetIsPlayer, double x, double y, double z) {
        this.targetIsPlayer = targetIsPlayer;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public boolean targetIsPlayer() {
        return targetIsPlayer;
    }

    /** The target's position, at the center of its bounding box. */
    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double z() {
        return z;
    }
}
