package cc.recte.gui.menu;

import cc.recte.platform.Renderer;

/**
 * Draws a menu label's goo with this version's shader. Each version names its implementation for
 * {@link cc.recte.platform.Services} in {@code META-INF/services/cc.recte.gui.menu.GooDrawer}.
 */
public interface GooDrawer {
    /**
     * Draws the goo after what the renderer has drawn so far and under what it draws next. Returns false when it
     * cannot this frame, as before its shader is ready or where shaders are unsupported; the menu then draws the
     * letters' soft glow instead.
     */
    boolean draw(Renderer renderer, Goo goo);
}
