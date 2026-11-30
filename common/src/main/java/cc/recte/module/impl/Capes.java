package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.cosmetic.CapeCatalog;
import cc.recte.setting.ModeSetting;

/** Swaps the local player's cape for an official one. Versions hook the player's cape texture while it is on. */
public final class Capes extends Module {
    private final ModeSetting cape = add(new ModeSetting("Cape", "Official cape to wear. Only your client shows it",
            "MineCon 2011", CapeCatalog.names()));

    public Capes() {
        super("Capes", "Wear any official cape, like the MineCon ones. Only you can see it", Category.COSMETICS);
    }

    public CapeCatalog.Cape selected() {
        return CapeCatalog.byName(cape.get());
    }
}
