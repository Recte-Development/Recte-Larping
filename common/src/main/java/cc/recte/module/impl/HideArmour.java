package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.setting.BooleanSetting;

/** Skips the armour layer on players. Elytra, skulls, pumpkins and every other layer still draw. */
public final class HideArmour extends Module {
    private static HideArmour instance;

    private final BooleanSetting selfOnly = add(new BooleanSetting("Self Only",
            "Hide only your own armour and keep it on other players", false));

    public HideArmour() {
        super("Hide Armour", "Hides the armour players are wearing", Category.COSMETICS);
        addSearchAliases("Hide Armor", "No Armor", "No Armour");
        instance = this;
    }

    /** Whether to skip a player's armour layer. False until the module is registered and enabled. */
    public static boolean hides(boolean localPlayer) {
        HideArmour module = instance;
        return module != null && module.isEnabled() && (localPlayer || !module.selfOnly.isOn());
    }
}
