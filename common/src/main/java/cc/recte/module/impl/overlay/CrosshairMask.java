package cc.recte.module.impl.overlay;

import cc.recte.platform.Renderer;
import cc.recte.platform.Texture;
import cc.recte.platform.Textures;

/**
 * A crosshair shape as a texture rasterized at the screen's pixel density, drawn turned about its center. It is
 * rebuilt when the geometry changes; {@link #release} frees it.
 */
public final class CrosshairMask {
    private CrosshairShape.Geometry geometry;
    private Texture texture;
    private int width;
    private int height;

    /**
     * Draws the shape centered on the GUI point, turned clockwise by the angle in radians: the outline first in black,
     * then the fill, both with the color's alpha. The center snaps to the screen pixel grid the shape was drawn for.
     */
    public void draw(Renderer renderer, Textures textures, CrosshairShape.Geometry geometry, float centerX,
                     float centerY, double angle, int argb, float guiScale, float scale) {
        if (argb >>> 24 == 0) {
            return;
        }
        prepare(textures, geometry);
        double offset = width % 2 == 0 ? 0 : 0.5;
        renderer.pushTransform();
        renderer.translate((float) ((Math.round(centerX * guiScale - offset) + offset) / guiScale),
                (float) ((Math.round(centerY * guiScale - offset) + offset) / guiScale));
        if (angle != 0) {
            renderer.rotate((float) angle);
        }
        float inverseScale = (float) (scale / geometry.scale);
        renderer.scale(inverseScale, inverseScale);
        if (geometry.outline) {
            renderer.texture(texture, -width / 2f, -height / 2f, width, height, 0f, 0.5f, 1f, 1f, argb & 0xFF000000);
        }
        renderer.texture(texture, -width / 2f, -height / 2f, width, height, 0f, 0f, 1f, 0.5f, argb);
        renderer.popTransform();
    }

    public void release(Textures textures) {
        if (texture != null) {
            textures.release(texture);
            texture = null;
            geometry = null;
        }
    }

    private void prepare(Textures textures, CrosshairShape.Geometry wanted) {
        if (wanted.equals(geometry)) {
            return;
        }
        release(textures);
        CrosshairShape.Raster raster = new CrosshairShape(wanted).render();
        texture = textures.create(raster.width, 2 * raster.height, raster.pixels);
        width = raster.width;
        height = raster.height;
        geometry = wanted;
    }
}
