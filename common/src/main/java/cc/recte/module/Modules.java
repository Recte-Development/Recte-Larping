package cc.recte.module;

import cc.recte.module.impl.Capes;
import cc.recte.module.impl.Emotes;
import cc.recte.module.impl.Hats;
import cc.recte.module.impl.HeadlessKorblox;
import cc.recte.module.impl.HideArmour;
import cc.recte.module.impl.IdleEmote;
import cc.recte.module.impl.ItemPhysic;
import cc.recte.module.impl.SwingAnimation;
import cc.recte.module.impl.ViewModel;
import cc.recte.module.impl.WalkStyle;
import cc.recte.module.impl.Wings;

/** Every module, in click GUI order. */
public final class Modules {
    private Modules() {
    }

    public static void registerAll(ModuleManager manager) {
        manager.register(new HideArmour());
        manager.register(new ViewModel());
        manager.register(new SwingAnimation());
        manager.register(new ItemPhysic());
        manager.register(new Capes());
        manager.register(new Wings());
        manager.register(new Hats());
        manager.register(new HeadlessKorblox());
        manager.register(new WalkStyle());
        Emotes emotes = new Emotes();
        manager.register(emotes);
        manager.register(new IdleEmote(emotes));
    }
}
