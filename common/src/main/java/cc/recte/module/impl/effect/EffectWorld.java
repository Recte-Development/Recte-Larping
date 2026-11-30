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
}
