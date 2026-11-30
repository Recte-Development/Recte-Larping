package cc.recte.module.impl;

import cc.recte.Recte;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.camera.CameraView;
import cc.recte.module.impl.camera.ZoomController;
import cc.recte.platform.Keys;
import cc.recte.platform.Services;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.KeySetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

import java.util.Locale;

/**
 * Narrows the world's field of view while the zoom key is held or toggled on. Version hooks pass the world field of
 * view through {@link #fov}, mouse turning through {@link #sensitivity} and the wheel through {@link #scroll}; each
 * reads the key again, so the zoom follows it within the frame. Custom FOV applies first, then this.
 */
public final class Zoom extends Module {
    private static Zoom instance;

    // In the order the reference's page shows them: its "Zoom controls" group, then its "View" group.
    private final KeySetting zoomKey = add(new KeySetting("Zoom Key", "Key used while this module is enabled",
            Keys.C));
    private final ModeSetting activation = add(new ModeSetting("Activation",
            "Hold the zoom key or press it to toggle the zoom", "Hold", "Hold", "Toggle"));
    private final BooleanSetting scrollZoom = add(new BooleanSetting("Scroll Zoom",
            "Adjust magnification with the mouse wheel while zoomed", true));
    private final BooleanSetting rememberMagnification = add(new BooleanSetting("Remember Magnification",
            "Keep the last wheel adjustment for the next zoom", false));
    private final NumberSetting magnification = add(new NumberSetting("Magnification",
            "Optical magnification before scroll adjustment", 4, 1.25, ZoomController.MAX_ZOOM, 0.25).suffix("x"));
    private final BooleanSetting reduceSensitivity = add(new BooleanSetting("Reduce Sensitivity",
            "Scale mouse motion with optical magnification", true));
    private final BooleanSetting smoothTransition = add(new BooleanSetting("Smooth Transition",
            "Ease into and out of zoom without delaying input", true));
    private final NumberSetting transitionTime = add(new NumberSetting("Transition Time",
            "Seconds to reach approximately 99 percent of a new zoom", 0.15, 0, 0.5, 0.01).suffix("s"));

    private final ZoomController controller = new ZoomController();
    private Object lastPlayer;
    private Object lastLevel;

    public Zoom() {
        super("Zoom", "Hold a key to zoom in. Scroll to change how far, and your mouse slows down so you can aim",
                Category.VISUALS);
        rememberMagnification.visibleWhen(scrollZoom::isOn);
        transitionTime.visibleWhen(smoothTransition::isOn);
        zoomKey.onChange(this::reset);
        activation.onChange(this::reset);
        magnification.onChange(this::reset);
        instance = this;
    }

    /** The world field of view after zooming; unchanged while the module is off and for panoramas. */
    public static float fov(float fov, boolean panorama) {
        Zoom zoom = instance;
        if (zoom == null || !zoom.isEnabled() || panorama) {
            return fov;
        }
        zoom.update();
        return ZoomController.scaleFov(fov, zoom.controller.scale());
    }

    /** What mouse turning is multiplied by: the zoom's scale with Reduce Sensitivity on, otherwise 1. */
    public static double sensitivity() {
        Zoom zoom = instance;
        if (zoom == null || !zoom.isEnabled()) {
            return 1;
        }
        zoom.update();
        return zoom.reduceSensitivity.isOn() ? zoom.controller.scale() : 1;
    }

    /**
     * Offers a wheel movement in notches, positive away from the player, while no screen is open. Returns true
     * when the zoom used it, so the game should not also scroll the hotbar.
     */
    public static boolean scroll(double notches) {
        Zoom zoom = instance;
        if (zoom == null || !zoom.isEnabled()) {
            return false;
        }
        zoom.update();
        return zoom.scrollZoom.isOn() && zoom.controller.applyScroll(notches);
    }

    @Override
    protected void onEnable() {
        reset();
    }

    @Override
    protected void onDisable() {
        reset();
    }

    @Override
    public void onTick() {
        update();
    }

    @Override
    public String status() {
        if (!isEnabled()) {
            return "Idle";
        }
        return controller.isActive() ? String.format(Locale.ROOT, "%.2fx", controller.zoom()) : "Waiting for zoom key";
    }

    private void reset() {
        controller.reset(true);
        lastPlayer = null;
        lastLevel = null;
    }

    private void update() {
        CameraView view = Services.get(CameraView.class);
        if (!view.canZoom()) {
            reset();
            return;
        }
        Object player = view.player();
        Object level = view.level();
        if (player != lastPlayer || level != lastLevel) {
            controller.reset(true);
            lastPlayer = player;
            lastLevel = level;
        }
        controller.update(Recte.platform().input().isKeyDown(zoomKey.key()), activation.is("Hold"),
                magnification.get(), rememberMagnification.isOn());
        controller.advanceScale(System.nanoTime(), transitionTime.get(), smoothTransition.isOn());
    }
}
