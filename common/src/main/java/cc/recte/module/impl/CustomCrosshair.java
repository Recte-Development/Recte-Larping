package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.overlay.Accent;
import cc.recte.module.impl.overlay.CrosshairMask;
import cc.recte.module.impl.overlay.CrosshairRotation;
import cc.recte.module.impl.overlay.CrosshairStyle;
import cc.recte.module.impl.overlay.VanillaCrosshair;
import cc.recte.platform.Renderer;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

/** Draws a vector crosshair in place of vanilla's, wherever and whenever vanilla would draw its own. */
public final class CustomCrosshair extends Module {
    public static final String NAME = "CustomCrosshair";

    private final ModeSetting style = add(new ModeSetting("Style", "Crosshair geometry",
            CrosshairStyle.CROSS.label(), CrosshairStyle.labels()));
    private final NumberSetting size = add(new NumberSetting("Size", "Shape radius", 7, 2, 24, 1));
    private final NumberSetting thickness = add(new NumberSetting("Thickness", "Line width", 1, 1, 5, 1));
    private final BooleanSetting themeColor = add(new BooleanSetting("Theme Color",
            "Follow the interface accent color", true));
    private final ColorSetting color = add(new ColorSetting("Color", "Crosshair color and opacity", 0xFF009BFF));
    private final BooleanSetting outline = add(new BooleanSetting("Outline",
            "Thin dark contour for bright and dark scenery", false));
    private final BooleanSetting spin = add(new BooleanSetting("Spin", "Continuously rotate the crosshair", true));
    private final NumberSetting spinSpeed = add(new NumberSetting("Spin Speed", "Degrees per second",
            180, 30, 720, 15));
    private final BooleanSetting clickSpin = add(new BooleanSetting("Click Spin",
            "Turn a quarter on each left click", false));
    private final NumberSetting clickSpinTime = add(new NumberSetting("Click Spin Time",
            "Milliseconds per quarter turn", 350, 100, 1000, 25));
    private final CrosshairRotation rotation = new CrosshairRotation();
    private CrosshairMask mask;
    private int seenCrosshairReports;

    public CustomCrosshair() {
        super(NAME, "Change how your crosshair looks", Category.VISUALS);
        thickness.visibleWhen(() -> style.is(CrosshairStyle.CROSS.label()));
        color.visibleWhen(() -> !themeColor.isOn());
        spinSpeed.visibleWhen(spin::isOn);
        clickSpinTime.visibleWhen(clickSpin::isOn);
        clickSpin.onChange(rotation::resetTurn);
    }

    @Override
    protected void onEnable() {
        rotation.reset();
    }

    @Override
    protected void onDisable() {
        rotation.reset();
        mask = null;
    }

    @Override
    public void onMouseButton(int button, boolean pressed) {
        if (pressed && button == 0 && clickSpin.isOn()) {
            rotation.queueTurn(System.nanoTime(), clickSpinTime.get() / 1000);
        }
    }

    @Override
    public void onHudRender(Renderer renderer, float partialTicks, int width, int height) {
        int reports = VanillaCrosshair.reports();
        boolean crosshairShown = reports != seenCrosshairReports;
        seenCrosshairReports = reports;
        if (!crosshairShown) {
            return;
        }
        CrosshairStyle shape = CrosshairStyle.byLabel(style.get());
        int guiScale = VanillaCrosshair.guiScale();
        if (mask == null || !mask.matches(shape, size.intValue(), thickness.intValue(), outline.isOn(), guiScale)) {
            mask = new CrosshairMask(shape, size.intValue(), thickness.intValue(), outline.isOn(), guiScale);
        }
        long now = System.nanoTime();
        double angle = rotation.spin(spin.isOn(), spinSpeed.get(), now)
                + rotation.turnAngle(clickSpin.isOn(), clickSpinTime.get() / 1000, now);
        int argb = themeColor.isOn() ? Accent.PRIMARY : color.argb();
        mask.draw(renderer, VanillaCrosshair.centerX(), VanillaCrosshair.centerY(), angle, argb);
    }
}
