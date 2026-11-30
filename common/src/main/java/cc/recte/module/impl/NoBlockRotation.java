package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;

/**
 * Places every block model with the same random seed, so blocks with random texture rotation all face one way.
 * Only the seed that picks a model variant changes: plant offsets keep their own per-position random.
 */
public final class NoBlockRotation extends Module {
    public static final long SEED = 42L;

    public NoBlockRotation() {
        super("No Block Rotation", "Stops block textures from being randomly rotated", Category.COSMETICS);
    }
}
