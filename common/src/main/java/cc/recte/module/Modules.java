package cc.recte.module;

import cc.recte.module.impl.AmbientParticles;
import cc.recte.module.impl.AstralWeaponTrails;
import cc.recte.module.impl.CelestialWeather;
import cc.recte.module.impl.HideArmour;
import cc.recte.module.impl.ItemPhysic;
import cc.recte.module.impl.JumpFx;
import cc.recte.module.impl.KillFx;
import cc.recte.module.impl.LineGlyphs;
import cc.recte.module.impl.PlayerTrail;
import cc.recte.module.impl.SwingAnimation;
import cc.recte.module.impl.ViewModel;

/** Every module, in click GUI order. */
public final class Modules {
    private Modules() {
    }

    public static void registerAll(ModuleManager manager) {
        manager.register(new HideArmour());
        manager.register(new ViewModel());
        manager.register(new SwingAnimation());
        manager.register(new ItemPhysic());
        manager.register(new AmbientParticles());
        manager.register(new JumpFx());
        manager.register(new KillFx());
        manager.register(new LineGlyphs());
        manager.register(new PlayerTrail());
        manager.register(new AstralWeaponTrails());
        manager.register(new CelestialWeather());
    }
}
