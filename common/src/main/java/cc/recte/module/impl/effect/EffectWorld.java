package cc.recte.module.impl.effect;

/** What effects may ask of the loaded world during a tick. Implemented by each version. */
public interface EffectWorld {
    /** The local player; the same instance every tick. */
    PlayerState player();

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

    interface BoxConsumer {
        void box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ);
    }
}
