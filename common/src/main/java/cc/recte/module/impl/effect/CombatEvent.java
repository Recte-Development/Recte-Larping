package cc.recte.module.impl.effect;

/** Something the version saw happen to an entity since the last tick. */
public final class CombatEvent {
    public enum Kind {
        /** The local player hurt it, by hand or with something the player caused. */
        HURT_BY_PLAYER,
        /** Something else hurt it. Versions that cannot tell who hurt an entity never send this. */
        HURT_BY_OTHER,
        DIED,
        /** A totem of undying saved it. */
        TOTEM
    }

    public final Kind kind;
    public final int entityId;

    public CombatEvent(Kind kind, int entityId) {
        this.kind = kind;
        this.entityId = entityId;
    }
}
