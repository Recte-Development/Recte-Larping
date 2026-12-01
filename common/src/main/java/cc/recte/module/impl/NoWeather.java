package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;

/**
 * Clears the weather for your client: versions stop drawing rain and snow and report no rain or thunder in the
 * client world, which also drops the darker sky, fog and lighting that come with them.
 */
public final class NoWeather extends Module {
    public NoWeather() {
        super("NoWeather", "Hides rain and snow", Category.VISUALS);
    }
}
