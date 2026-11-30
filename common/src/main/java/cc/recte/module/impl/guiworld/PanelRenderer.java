package cc.recte.module.impl.guiworld;

import cc.recte.platform.EffectView;
import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.ItemView;
import cc.recte.platform.Renderer;
import cc.recte.platform.Texture;
import cc.recte.theme.Colors;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Draws a screen onto a world panel through the version's renderer: fades every color by the panel's opacity and
 * records the screen bounds of what it drew, so the panel knows where it can be pointed at. Versions whose scissor
 * cannot follow the panel's perspective hand clips to a {@link Clipper} instead.
 */
public final class PanelRenderer implements Renderer {
    /** Limits drawing to a rectangle in the screen's GUI pixels, or lifts the limit; see {@link PanelRenderer}. */
    public interface Clipper {
        void clip(float left, float top, float right, float bottom);

        void unclip();
    }

    private final Renderer target;
    private final Fonts fonts;
    private final Clipper clipper;
    private final float screenWidth;
    private final float screenHeight;
    private final double opacity;
    private final Deque<float[]> transforms = new ArrayDeque<float[]>();
    private final Deque<float[]> clips = new ArrayDeque<float[]>();
    // Local to screen GUI pixels, as in the platform renderers: screen x = a x + c y + e, screen y = b x + d y + f.
    private float a = 1;
    private float b;
    private float c;
    private float d = 1;
    private float e;
    private float f;
    private float left = Float.POSITIVE_INFINITY;
    private float top = Float.POSITIVE_INFINITY;
    private float right = Float.NEGATIVE_INFINITY;
    private float bottom = Float.NEGATIVE_INFINITY;

    /** {@code clipper} may be null, then clips reach the target as they are. */
    public PanelRenderer(Renderer target, Fonts fonts, Clipper clipper, float screenWidth, float screenHeight,
                         double opacity) {
        this.target = target;
        this.fonts = fonts;
        this.clipper = clipper;
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
        this.opacity = opacity;
    }

    /** The drawn bounds {left, top, right, bottom} in screen GUI pixels, or null if nothing visible was drawn. */
    public float[] bounds() {
        return left > right ? null : new float[]{left, top, right, bottom};
    }

    private int faded(int argb) {
        return opacity >= 1.0 ? argb : Colors.multiplyAlpha(argb, opacity);
    }

    private void include(float x, float y, float width, float height, int argb) {
        if (argb >>> 24 == 0 || width <= 0 || height <= 0) {
            return;
        }
        float minX = Float.POSITIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        for (int corner = 0; corner < 4; corner++) {
            float localX = corner == 1 || corner == 2 ? x + width : x;
            float localY = corner >= 2 ? y + height : y;
            float screenX = a * localX + c * localY + e;
            float screenY = b * localX + d * localY + f;
            minX = Math.min(minX, screenX);
            minY = Math.min(minY, screenY);
            maxX = Math.max(maxX, screenX);
            maxY = Math.max(maxY, screenY);
        }
        float[] clip = clips.peek();
        if (clip != null) {
            minX = Math.max(minX, clip[0]);
            minY = Math.max(minY, clip[1]);
            maxX = Math.min(maxX, clip[2]);
            maxY = Math.min(maxY, clip[3]);
            if (minX >= maxX || minY >= maxY) {
                return;
            }
        }
        left = Math.min(left, minX);
        top = Math.min(top, minY);
        right = Math.max(right, maxX);
        bottom = Math.max(bottom, maxY);
    }

    @Override
    public void rect(float x, float y, float width, float height, int argb) {
        include(x, y, width, height, argb);
        target.rect(x, y, width, height, faded(argb));
    }

    @Override
    public void verticalGradient(float x, float y, float width, float height, int topArgb, int bottomArgb) {
        include(x, y, width, height, topArgb | bottomArgb);
        target.verticalGradient(x, y, width, height, faded(topArgb), faded(bottomArgb));
    }

    @Override
    public void horizontalGradient(float x, float y, float width, float height, int leftArgb, int rightArgb) {
        include(x, y, width, height, leftArgb | rightArgb);
        target.horizontalGradient(x, y, width, height, faded(leftArgb), faded(rightArgb));
    }

    @Override
    public void roundedRect(float x, float y, float width, float height, float radius, int argb) {
        include(x, y, width, height, argb);
        target.roundedRect(x, y, width, height, radius, faded(argb));
    }

    @Override
    public void roundedOutline(float x, float y, float width, float height, float radius, float thickness, int argb) {
        include(x, y, width, height, argb);
        target.roundedOutline(x, y, width, height, radius, thickness, faded(argb));
    }

    @Override
    public void circle(float centerX, float centerY, float radius, int argb) {
        include(centerX - radius, centerY - radius, 2 * radius, 2 * radius, argb);
        target.circle(centerX, centerY, radius, faded(argb));
    }

    @Override
    public void texture(Texture texture, float x, float y, float width, float height, int tintArgb) {
        include(x, y, width, height, tintArgb);
        target.texture(texture, x, y, width, height, faded(tintArgb));
    }

    @Override
    public void texture(Texture texture, float x, float y, float width, float height,
                        float u0, float v0, float u1, float v1, int tintArgb) {
        include(x, y, width, height, tintArgb);
        target.texture(texture, x, y, width, height, u0, v0, u1, v1, faded(tintArgb));
    }

    @Override
    public void text(FontRole font, String text, float x, float y, int argb, boolean shadow) {
        include(x, y, fonts.width(font, text), fonts.lineHeight(font), argb);
        target.text(font, text, x, y, faded(argb), shadow);
    }

    @Override
    public void item(ItemView item, float x, float y, float size) {
        include(x, y, size, size, 0xFF000000);
        target.item(item, x, y, size);
    }

    @Override
    public void effectIcon(EffectView effect, float x, float y, float size) {
        include(x, y, size, size, 0xFF000000);
        target.effectIcon(effect, x, y, size);
    }

    /** The blur would sample the flat screen behind the rectangle, not the world behind the panel, so it is left out. */
    @Override
    public void blurBehind(float x, float y, float width, float height, float cornerRadius, float blurRadius) {
        include(x, y, width, height, 0xFF000000);
    }

    @Override
    public void pushClip(float x, float y, float width, float height) {
        float[] clip = {x, y, x + width, y + height};
        float[] enclosing = clips.peek();
        if (enclosing != null) {
            clip[0] = Math.max(clip[0], enclosing[0]);
            clip[1] = Math.max(clip[1], enclosing[1]);
            clip[2] = Math.max(clip[0], Math.min(clip[2], enclosing[2]));
            clip[3] = Math.max(clip[1], Math.min(clip[3], enclosing[3]));
        }
        clips.push(clip);
        if (clipper == null) {
            target.pushClip(x, y, width, height);
            return;
        }
        // The target still sees a clip, the whole screen, so it draws what it batched before the limit changes.
        target.pushClip(0, 0, screenWidth, screenHeight);
        clipper.clip(clip[0], clip[1], clip[2], clip[3]);
    }

    @Override
    public void popClip() {
        clips.pop();
        target.popClip();
        if (clipper == null) {
            return;
        }
        float[] enclosing = clips.peek();
        if (enclosing == null) {
            clipper.unclip();
        } else {
            clipper.clip(enclosing[0], enclosing[1], enclosing[2], enclosing[3]);
        }
    }

    @Override
    public void pushTransform() {
        transforms.push(new float[]{a, b, c, d, e, f});
        target.pushTransform();
    }

    @Override
    public void translate(float x, float y) {
        e += a * x + c * y;
        f += b * x + d * y;
        target.translate(x, y);
    }

    @Override
    public void scale(float x, float y) {
        a *= x;
        b *= x;
        c *= y;
        d *= y;
        target.scale(x, y);
    }

    @Override
    public void rotate(float radians) {
        float cos = (float) Math.cos(radians);
        float sin = (float) Math.sin(radians);
        float newA = a * cos + c * sin;
        float newB = b * cos + d * sin;
        float newC = c * cos - a * sin;
        float newD = d * cos - b * sin;
        a = newA;
        b = newB;
        c = newC;
        d = newD;
        target.rotate(radians);
    }

    @Override
    public void popTransform() {
        float[] saved = transforms.pop();
        a = saved[0];
        b = saved[1];
        c = saved[2];
        d = saved[3];
        e = saved[4];
        f = saved[5];
        target.popTransform();
    }
}
