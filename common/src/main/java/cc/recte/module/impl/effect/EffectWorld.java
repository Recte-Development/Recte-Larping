package cc.recte.module.impl.effect;

import java.util.List;

/** What effects may ask of the loaded world during a tick. Implemented by each version. */
public interface EffectWorld {
    /** The local player; the same instance every tick. */
    PlayerState player();

    /** The field of view option, in degrees. */
    float fieldOfView();

    /** True in the overworld, where the sky is the overworld sky. */
    boolean isOverworld();

    /**
     * One above the highest block in the column that blocks motion or holds a fluid; {@link Integer#MIN_VALUE}
     * if the column is not loaded.
     */
    int surfaceY(int x, int z);

    /** True if nothing above the block blocks the sky. */
    boolean canSeeSky(int x, int y, int z);

    /**
     * Passes each box of the block's collision shape, in world coordinates, to the consumer. Passes nothing for
     * blocks that hold a fluid or sit in an unloaded chunk.
     */
    void collisionBoxes(int x, int y, int z, BoxConsumer consumer);

    /** Spawns one of Minecraft's particles; velocity in blocks per tick. */
    void spawnParticle(VanillaParticle particle, double x, double y, double z, double vx, double vy, double vz);

    /** Plays a sound at a point for the local player only. */
    void playSound(EffectSound sound, double x, double y, double z, float volume, float pitch);

    /**
     * Traces a segment through block collision shapes, ignoring fluids. On a hit, writes the point and the face
     * normal to {@code hit} as x, y, z, nx, ny, nz and returns true. Segments longer than 8 blocks or reaching
     * into unloaded chunks never hit.
     */
    boolean raycast(double x0, double y0, double z0, double x1, double y1, double z1, double[] hit);

    /** What happened to entities since the last tick, oldest first. */
    List<CombatEvent> combatEvents();

    /**
     * Living entities the local player hit during this tick. Attack hooks add each hit before calling
     * {@code Recte.onAttack}, so an attack handler can find its target here.
     */
    List<HitEvent> hits();

    /**
     * Living entities and projectiles within 48 blocks of the local player, other than the player, in the order the
     * version renders them. Fresh each tick.
     */
    List<TrackedEntity> nearby();

    /** A player by entity id, the local player included, or null if the id is not a player in the world. */
    Avatar avatar(int entityId);

    interface BoxConsumer {
        void box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ);
    }
}
