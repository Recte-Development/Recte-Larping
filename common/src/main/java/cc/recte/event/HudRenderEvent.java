package cc.recte.event;

import cc.recte.platform.Renderer;

/** Posted by {@link cc.recte.Recte#onHudRender} every HUD frame, after enabled modules drew, so listeners draw on top. */
public final class HudRenderEvent {
    private final Renderer renderer;
    private final float partialTicks;
    private final int width;
    private final int height;

    public HudRenderEvent(Renderer renderer, float partialTicks, int width, int height) {
        this.renderer = renderer;
        this.partialTicks = partialTicks;
        this.width = width;
        this.height = height;
    }

    /** Valid only while the event is being delivered. */
    public Renderer renderer() {
        return renderer;
    }

    public float partialTicks() {
        return partialTicks;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }
}
