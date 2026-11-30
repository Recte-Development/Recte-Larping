package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.setting.NumberSetting;

/**
 * Draws the world and the hand at a fixed field of view, in place of the game's own, which drops sprint, potion,
 * water and death FOV changes while it is on. Version hooks pass both fields of view through {@link #fov}; Zoom
 * narrows the result.
 */
public final class CustomFov extends Module {
    private static CustomFov instance;

    private final NumberSetting fov = add(new NumberSetting("FOV", "Field of view in degrees", 110, 30, 160, 1));

    public CustomFov() {
        super("Custom FOV", "Changes your field of view", Category.VISUALS);
        instance = this;
    }

    /** The FOV setting while the module is on, otherwise the game's field of view unchanged. */
    public static float fov(float fov) {
        CustomFov module = instance;
        return module != null && module.isEnabled() ? module.fov.floatValue() : fov;
    }
}
