package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.setting.ModeSetting;

/**
 * Draws dropped items lying flat, floating and tumbling instead of bobbing and spinning. Only the drawing changes;
 * where an item is and where it lands stay vanilla's. The pose itself is
 * {@link cc.recte.module.impl.player.DroppedItemMotion}.
 */
public final class ItemPhysic extends Module {
    private static ItemPhysic instance;

    private final ModeSetting physics = add(new ModeSetting("Physics",
            "Normal lays items flat and tumbles them; 2D draws them as flat pictures facing you", "Normal",
            "Normal", "2D"));

    public ItemPhysic() {
        super("Item Physic", "Dropped items lie flat on the ground, float in water and tumble through the air",
                Category.COSMETICS);
        instance = this;
    }

    /** The registered module while it is enabled, else null. */
    public static ItemPhysic enabled() {
        ItemPhysic module = instance;
        return module != null && module.isEnabled() ? module : null;
    }

    public boolean facesCamera() {
        return physics.is("2D");
    }
}
