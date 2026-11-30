package cc.recte.module;

import cc.recte.module.impl.AmbientParticles;
import cc.recte.module.impl.AstralWeaponTrails;
import cc.recte.module.impl.BlockOverlay;
import cc.recte.module.impl.Capes;
import cc.recte.module.impl.CelestialWeather;
import cc.recte.module.impl.ClickPulse;
import cc.recte.module.impl.CrystalChams;
import cc.recte.module.impl.CrystalView;
import cc.recte.module.impl.CustomChat;
import cc.recte.module.impl.CustomCrosshair;
import cc.recte.module.impl.EchoHand;
import cc.recte.module.impl.Emotes;
import cc.recte.module.impl.FlameHands;
import cc.recte.module.impl.Fog;
import cc.recte.module.impl.HandChams;
import cc.recte.module.impl.Hats;
import cc.recte.module.impl.HeadlessKorblox;
import cc.recte.module.impl.HideArmour;
import cc.recte.module.impl.Hud;
import cc.recte.module.impl.IdleEmote;
import cc.recte.module.impl.ItemPhysic;
import cc.recte.module.impl.JumpFx;
import cc.recte.module.impl.KillFx;
import cc.recte.module.impl.LineGlyphs;
import cc.recte.module.impl.MapArt;
import cc.recte.module.impl.MenuBackground;
import cc.recte.module.impl.MotionBlur;
import cc.recte.module.impl.NoBlockRotation;
import cc.recte.module.impl.PlayerTrail;
import cc.recte.module.impl.SelfVisuals;
import cc.recte.module.impl.SmoothCamera;
import cc.recte.module.impl.SwingAnimation;
import cc.recte.module.impl.ViewModel;
import cc.recte.module.impl.WalkStyle;
import cc.recte.module.impl.Wings;

/** Every module, in each tab's order in the reference client's click GUI. */
public final class Modules {
    private Modules() {
    }

    public static void registerAll(ModuleManager manager) {
        manager.register(new CustomChat());
        manager.register(new MenuBackground());
        manager.register(new BlockOverlay());
        manager.register(new CustomCrosshair());
        manager.register(new Hud());
        manager.register(new SmoothCamera());
        manager.register(new MapArt());
        manager.register(new SwingAnimation());
        manager.register(new ViewModel());
        manager.register(new PlayerTrail());
        manager.register(new ClickPulse());
        manager.register(new JumpFx());
        manager.register(new SelfVisuals());
        manager.register(new Hats());
        manager.register(new Wings());
        manager.register(new HeadlessKorblox());
        manager.register(new HideArmour());
        manager.register(new AmbientParticles());
        manager.register(new ItemPhysic());
        manager.register(new EchoHand());
        manager.register(new HandChams());
        manager.register(new FlameHands());
        manager.register(new Capes());
        manager.register(new CrystalChams());
        manager.register(new CrystalView());
        manager.register(new WalkStyle());
        Emotes emotes = new Emotes();
        manager.register(emotes);
        manager.register(new IdleEmote(emotes));
        manager.register(new AstralWeaponTrails());
        manager.register(new CelestialWeather());
        manager.register(new Fog());
        manager.register(new KillFx());
        manager.register(new LineGlyphs());
        manager.register(new NoBlockRotation());
        manager.register(new MotionBlur());
    }
}
