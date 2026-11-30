package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.setting.NumberSetting;

/**
 * Renders the world as if the screen were narrower, then fills the real width with it, as a stretched resolution
 * does. Version hooks divide the aspect ratio of the world's projection (not the hand's or the HUD's) by
 * {@link #stretch}.
 */
public final class StretchedRes extends Module {
    private static StretchedRes instance;

    private final NumberSetting stretch = add(new NumberSetting("Stretch",
            "Horizontal stretch multiplier; 1 is normal, 1.33 resembles 4:3 on 16:9", 1.33, 1, 2, 0.01));

    public StretchedRes() {
        super("Stretched Res", "Stretches the game view wider but leaves the HUD alone", Category.VISUALS);
        instance = this;
    }

    /** The Stretch setting while the module is on, otherwise 1. */
    public static float stretch() {
        StretchedRes module = instance;
        return module != null && module.isEnabled() ? module.stretch.floatValue() : 1;
    }
}
