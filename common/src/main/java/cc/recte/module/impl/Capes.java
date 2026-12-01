package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.cosmetic.CapeCatalog;
import cc.recte.module.impl.cosmetic.CapeTextures;
import cc.recte.platform.Services;
import cc.recte.setting.ModeSetting;

/** Swaps the local player's cape for an official one. Versions hook the player's cape texture while it is on. */
public final class Capes extends Module {
    private final ModeSetting cape = add(new ModeSetting("Cape", "Official cape to wear. Only your client shows it",
            "MineCon 2011", CapeCatalog.names()));
    private boolean restored;

    public Capes() {
        super("Capes", "Wear any official cape, like the MineCon ones. Only you can see it", Category.COSMETICS);
        for (CapeCatalog.Cape official : CapeCatalog.all()) {
            if (!official.label().equals(official.name())) {
                cape.labelOption(official.name(), official.label());
            }
        }
    }

    public CapeCatalog.Cape selected() {
        return CapeCatalog.byName(cape.get());
    }

    @Override
    protected void onEnable() {
        restored = false;
    }

    @Override
    protected void onDisable() {
        restored = true;
    }

    @Override
    public String status() {
        if (!isEnabled()) {
            return restored ? "Original cape restored" : "";
        }
        return Services.get(CapeTextures.class).status(selected());
    }
}
