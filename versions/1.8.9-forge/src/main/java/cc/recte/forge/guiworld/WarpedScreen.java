package cc.recte.forge.guiworld;

import cc.recte.module.impl.GuiAnimation;
import cc.recte.module.impl.guiworld.Homography;

/** What the screen mixin adds to {@code GuiScreen}: how it was drawn last frame, so input can follow. */
public interface WarpedScreen {
    /** The 3D UI's homography, or null when the screen was drawn flat. */
    Homography recte$guiworld$warp();

    /** GUI Animation's entrance scale, around the screen's center. */
    float recte$guiworld$scale();

    /** When the screen was last laid out, as {@link System#nanoTime}: its entrance starts there. */
    long recte$guiworld$openedAt();

    /** Records how the screen is drawn this frame. */
    void recte$guiworld$drawnWith(Homography warp, float scale);

    /** The GUI point the screen shows at the mouse position. */
    static double[] toScreen(Object screen, int width, int height, double mouseX, double mouseY) {
        if (!(screen instanceof WarpedScreen)) {
            return new double[]{mouseX, mouseY};
        }
        WarpedScreen warped = (WarpedScreen) screen;
        double x = mouseX;
        double y = mouseY;
        Homography warp = warped.recte$guiworld$warp();
        if (warp != null) {
            double[] point = warp.inverse(x, y);
            x = point[0];
            y = point[1];
        }
        float scale = warped.recte$guiworld$scale();
        if (scale != 1f) {
            x = GuiAnimation.towardCenter(x, width / 2.0, scale);
            y = GuiAnimation.towardCenter(y, height / 2.0, scale);
        }
        return new double[]{x, y};
    }
}
