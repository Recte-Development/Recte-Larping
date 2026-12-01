package cc.recte.module.impl.terrain;

/**
 * What the terrain modules ask of the loaded world during a client tick. Each version implements it and lists the
 * implementation in {@code META-INF/services}; find it with {@link cc.recte.platform.Services}.
 */
public interface TerrainWorld {
    /** The loaded level, or null when none is; compared by identity to notice a world change. */
    Object level();

    /** The local player, or null; compared by identity to notice a respawn. */
    Object player();

    boolean paused();

    double cameraX();

    double cameraY();

    double cameraZ();

    /** The bottom center of the local player's bounding box. */
    double feetX();

    double feetY();

    double feetZ();

    /** On the ground and neither riding, spectating, swimming nor flying. */
    boolean walking();

    /** The local player's bounding box, written to out as min x, y, z, max x, y, z. */
    void playerBox(double[] out);

    /** The local player's velocity in blocks per tick, written to out as x, y, z. */
    void playerMotion(double[] out);

    /**
     * The top of the highest block in the column that blocks motion or holds a fluid, and the block light or sky
     * light (as dimmed by the time of day) above it; {@link SnowSimulation.Roof#UNAVAILABLE} when the chunk is not
     * loaded.
     */
    SnowSimulation.Roof roof(int x, int z);

    boolean isLoaded(int x, int y, int z);

    /** Passes each box of the block's collision shape, in world coordinates. */
    void collisionBoxes(int x, int y, int z, BoxConsumer consumer);

    /** The lowest block height of the level. */
    int minY();

    /** Rebuilds the chunk section holding the block and its neighbors, so new vertex tags show. */
    void remesh(int x, int y, int z);

    interface BoxConsumer {
        void box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ);
    }
}
