package cc.recte.module.impl.world2;

import java.util.List;

/**
 * The thrown ender pearls in the client world, for Pearl Particles. Each version lists its implementation in
 * {@code META-INF/services}; see {@link cc.recte.platform.Services}.
 */
public interface EnderPearls {
    /**
     * Adds every thrown ender pearl that is still in the client world to {@code out}, in the world's entity order,
     * as it stands at the end of the latest tick. Adds nothing while no world is loaded.
     */
    void collect(List<Pearl> out);

    final class Pearl {
        /** The entity object: a pearl that comes back into view is a new object under the same id. */
        public final Object entity;
        public final int id;
        public final double x, y, z;

        public Pearl(Object entity, int id, double x, double y, double z) {
            this.entity = entity;
            this.id = id;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }
}
