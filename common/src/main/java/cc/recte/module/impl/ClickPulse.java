package cc.recte.module.impl;

import cc.recte.Recte;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.overlay.Accent;
import cc.recte.module.impl.overlay.HudElement;
import cc.recte.module.impl.overlay.HudLayout;
import cc.recte.module.impl.overlay.VanillaCrosshair;
import cc.recte.platform.Renderer;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

import java.util.ArrayDeque;

/** A ring grows out of the crosshair and fades on each click. */
public final class ClickPulse extends Module {
    /** Older pulses drop out once this many are running. */
    private static final int MAX_PULSES = 12;
    /** Rings start this many GUI pixels out. */
    private static final double START_RADIUS = 3;

    private final ModeSetting trigger = add(new ModeSetting("Trigger", "Which clicks start a pulse",
            "Both", "Both", "Left", "Right", "On Hit"));
    private final NumberSetting size = add(new NumberSetting("Size", "Final ring radius", 14, 6, 40, 1));
    private final NumberSetting duration = add(new NumberSetting("Duration", "Milliseconds until the ring fades out",
            350, 120, 1000, 10));
    private final NumberSetting thickness = add(new NumberSetting("Thickness", "Ring width in screen pixels",
            2, 2, 8, 2));
    private final BooleanSetting themeColor = add(new BooleanSetting("Theme Color",
            "Follow the interface accent color", true));
    private final ColorSetting color = add(new ColorSetting("Color", "Ring color and opacity", 0xFFFFFFFF));
    /** Start times, oldest first. */
    private final ArrayDeque<Long> pulses = new ArrayDeque<Long>();
    private int seenCrosshairReports;

    public ClickPulse() {
        super("Click Pulse", "Shows a ring coming out of your crosshair when you click", Category.COSMETICS);
        color.visibleWhen(() -> !themeColor.isOn());
        trigger.onChange(pulses::clear);
    }

    @Override
    protected void onEnable() {
        pulses.clear();
    }

    @Override
    protected void onDisable() {
        pulses.clear();
    }

    @Override
    public void onMouseButton(int button, boolean pressed) {
        if (pressed && triggeredBy(button)) {
            addPulse();
        }
    }

    @Override
    public void onAttack(boolean targetIsPlayer, double x, double y, double z) {
        if (trigger.is("On Hit")) {
            addPulse();
        }
    }

    private boolean triggeredBy(int button) {
        if (trigger.is("On Hit")) {
            return false;
        }
        if (trigger.is("Left")) {
            return button == 0;
        }
        if (trigger.is("Right")) {
            return button == 1;
        }
        return button == 0 || button == 1;
    }

    private void addPulse() {
        if (pulses.size() >= MAX_PULSES) {
            pulses.removeFirst();
        }
        pulses.addLast(System.nanoTime());
    }

    @Override
    public void onHudRender(Renderer renderer, float partialTicks, int width, int height) {
        int reports = VanillaCrosshair.reports();
        boolean crosshairShown = reports != seenCrosshairReports;
        seenCrosshairReports = reports;
        if (!crosshairShown) {
            pulses.clear();
            return;
        }
        long now = System.nanoTime();
        double durationNanos = duration.get() * 1e6;
        while (!pulses.isEmpty() && now - pulses.peekFirst() >= durationNanos) {
            pulses.removeFirst();
        }
        int argb = themeColor.isOn() ? Accent.PRIMARY : color.argb();
        if (pulses.isEmpty() || argb >>> 24 == 0) {
            return;
        }
        int guiScale = VanillaCrosshair.guiScale();
        HudLayout.Bounds crosshair = Recte.modules().get(Hud.class).crosshair(width, height);
        float half = HudElement.CROSSHAIR_SIZE / 2f * crosshair.scale;
        float centerX = Math.round((crosshair.x + half) * guiScale);
        float centerY = Math.round((crosshair.y + half) * guiScale);
        // Screen pixels, since Thickness is given in them.
        renderer.pushTransform();
        renderer.scale(1f / guiScale, 1f / guiScale);
        for (long start : pulses) {
            double progress = Math.min(1, (now - start) / durationNanos);
            int alpha = ringAlpha(argb >>> 24, progress);
            if (alpha == 0) {
                continue;
            }
            int radius = ringRadius(progress, guiScale, size.get());
            renderer.roundedOutline(centerX - radius, centerY - radius, 2 * radius, 2 * radius, radius,
                    ringWidth(radius, thickness.intValue()), alpha << 24 | (argb & 0xFFFFFF));
        }
        renderer.popTransform();
    }

    /** Radius in screen pixels: an ease-out cubic from the start radius to the final one, both in GUI pixels. */
    static int ringRadius(double progress, int guiScale, double finalRadius) {
        double eased = 1 - Math.pow(1 - progress, 3);
        return (int) Math.round((START_RADIUS + (finalRadius - START_RADIUS) * eased) * guiScale);
    }

    /**
     * Width in screen pixels, made of 2-pixel rings stacked inward from the radius. A ring under 2 pixels is left
     * out, so a ring near the center is narrower than the thickness asks for.
     */
    static int ringWidth(int radius, int thickness) {
        int fitting = (radius - 2) / 2 + 1;
        return 2 * Math.min(thickness / 2, fitting);
    }

    /** Fades with the square of the remaining time. */
    static int ringAlpha(int baseAlpha, double progress) {
        double remaining = 1 - progress;
        return (int) Math.round(baseAlpha * remaining * remaining);
    }
}
