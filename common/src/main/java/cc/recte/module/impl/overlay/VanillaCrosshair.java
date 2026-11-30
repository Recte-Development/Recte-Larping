package cc.recte.module.impl.overlay;

import cc.recte.Recte;
import cc.recte.module.Module;
import cc.recte.module.impl.CustomCrosshair;

/**
 * The crosshair sprite the vanilla HUD last drew, reported by each version's crosshair mixin. Overlay modules draw
 * only after a report, so they follow vanilla's own rules (first person, spectator targets, the debug crosshair) on
 * every version without asking the game directly.
 */
public final class VanillaCrosshair {
    private static int reports;
    private static float centerX;
    private static float centerY;
    private static int guiScale = 1;

    private VanillaCrosshair() {
    }

    /**
     * Called where vanilla is about to draw its crosshair sprite. Returns whether vanilla should still draw it, which
     * is false while {@link CustomCrosshair} replaces it.
     */
    public static boolean report(float centerX, float centerY, int guiScale) {
        VanillaCrosshair.centerX = centerX;
        VanillaCrosshair.centerY = centerY;
        VanillaCrosshair.guiScale = guiScale;
        reports++;
        // Vanilla runs this before Recte.init registers the modules too; its crosshair stays until then.
        Module customCrosshair = Recte.modules().byName(CustomCrosshair.NAME);
        return customCrosshair == null || !customCrosshair.isEnabled();
    }

    /**
     * Grows by one per report. A module that keeps the count from its previous HUD frame knows vanilla drew the
     * crosshair since then, whether the platform runs the HUD hook before or after vanilla's crosshair.
     */
    public static int reports() {
        return reports;
    }

    public static float centerX() {
        return centerX;
    }

    public static float centerY() {
        return centerY;
    }

    /** Screen pixels per GUI pixel. */
    public static int guiScale() {
        return guiScale;
    }
}
