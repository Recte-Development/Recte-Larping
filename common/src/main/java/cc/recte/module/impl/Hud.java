package cc.recte.module.impl;

import cc.recte.Recte;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.overlay.HudCanvas;
import cc.recte.module.impl.overlay.ModuleList;
import cc.recte.module.impl.overlay.Watermark;
import cc.recte.platform.Platform;
import cc.recte.platform.Renderer;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ModeSetting;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** The watermark and the list of enabled modules. */
public final class Hud extends Module {
    private final BooleanSetting watermark = add(new BooleanSetting("Watermark", "Show the Recte watermark", true));
    private final BooleanSetting moduleList = add(new BooleanSetting("Module List", "Show active modules", true));
    private final BooleanSetting watermarkFps = add(new BooleanSetting("Watermark FPS", "Show frame rate", true));
    private final BooleanSetting watermarkTime = add(new BooleanSetting("Watermark Time", "Show local time", true));
    private final ModeSetting logoSide = add(new ModeSetting("Watermark Logo Side", "Logo tile position",
            "Left", "Left", "Right"));
    private final BooleanSetting lightSweep = add(new BooleanSetting("Light Sweep",
            "Faint light band crossing every HUD panel", true));
    private final BooleanSetting panelGlow = add(new BooleanSetting("Panel Glow",
            "Accent gradient and edge light inside HUD panels", true));
    private final ModeSetting moduleListStyle = add(new ModeSetting("Module List Style",
            "Card lists active modules in a titled panel; Rows keeps the stepped list", "Card", "Card", "Rows"));
    private final ModuleList modules = new ModuleList();

    public Hud() {
        super("HUD", "Pick what info shows on your screen", Category.VISUALS);
        watermarkFps.visibleWhen(watermark::isOn);
        watermarkTime.visibleWhen(watermark::isOn);
        logoSide.visibleWhen(watermark::isOn);
        moduleListStyle.visibleWhen(moduleList::isOn);
    }

    @Override
    protected void onDisable() {
        modules.reset();
    }

    @Override
    public void onHudRender(Renderer renderer, float partialTicks, int width, int height) {
        Platform platform = Recte.platform();
        long now = System.nanoTime();
        HudCanvas canvas = new HudCanvas(renderer, platform.fonts(), width, now, panelGlow.isOn(), lightSweep.isOn());
        if (watermark.isOn()) {
            List<Watermark.Segment> segments = new ArrayList<Watermark.Segment>();
            segments.add(Watermark.Segment.name(Recte.NAME));
            if (watermarkFps.isOn()) {
                segments.add(Watermark.Segment.frameRate(platform.fps()));
            }
            if (watermarkTime.isOn()) {
                segments.add(Watermark.Segment.clock(LocalTime.now()));
            }
            Watermark.draw(canvas, width, height, logoSide.is("Right"), platform.textures().get("textures/logo.png"),
                    segments);
        }
        if (moduleList.isOn()) {
            List<String> enabled = new ArrayList<String>();
            for (Module module : Recte.modules().all()) {
                if (module.isEnabled()) {
                    enabled.add(module.name());
                }
            }
            if (moduleListStyle.is("Rows")) {
                modules.drawRows(canvas, enabled, width, height);
            } else {
                modules.drawCard(canvas, enabled, width, height, now);
            }
        }
    }
}
