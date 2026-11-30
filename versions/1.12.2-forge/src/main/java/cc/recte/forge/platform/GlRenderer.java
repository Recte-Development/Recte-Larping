package cc.recte.forge.platform;

import cc.recte.font.FontAtlas;
import cc.recte.font.Glyph;
import cc.recte.font.Page;
import cc.recte.platform.FontRole;
import cc.recte.platform.Renderer;
import cc.recte.platform.Texture;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;

import java.awt.image.BufferedImage;
import java.nio.IntBuffer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Turns {@link Renderer} calls into colored and textured primitives in screen space; subclasses submit them to GL.
 * Rounded shapes get anti-aliased edges from a one-framebuffer-pixel alpha ramp along their outline. Every primitive
 * is wound counter-clockwise on screen, so back-face culling never removes it.
 */
abstract class GlRenderer implements Renderer {
    static final int ALL_MIP_LEVELS = 1000;
    /** {@link FontAtlas} pads glyphs for linear filtering on the base level and the first mipmap level only. */
    private static final int FONT_MIP_LEVELS = 1;
    private static final int MAX_RINGS = 4;

    private final Deque<float[]> transforms = new ArrayDeque<float[]>();
    private final Deque<int[]> clips = new ArrayDeque<int[]>();
    private final Map<Page, PageTexture> pageTextures = new IdentityHashMap<Page, PageTexture>();
    private final float[] ringOffsets = new float[MAX_RINGS];
    private final float[] ringAlphas = new float[MAX_RINGS];
    private final float[][] ringX = new float[MAX_RINGS][];
    private final float[][] ringY = new float[MAX_RINGS][];
    private final int[] ringColors = new int[MAX_RINGS];
    private float[] directionX = new float[0];
    private float[] directionY = new float[0];
    private IntBuffer pageUpload;
    private float translateX;
    private float translateY;
    private float scaleX = 1;
    private float scaleY = 1;
    private int scaleFactor = 1;
    private int framebufferHeight;
    /** One framebuffer pixel in GUI pixels. */
    private float pixel = 1;

    /** Starts a batch of untextured primitives in the GL mode, with a color per vertex. */
    protected abstract void begin(int mode);

    /** Starts a batch of textured primitives in the GL mode; vertex colors multiply the texture. */
    protected abstract void beginTextured(int mode, int texture);

    protected abstract void vertex(float x, float y, int argb);

    protected abstract void vertex(float x, float y, float u, float v, int argb);

    /** Draws the batch and restores the state its begin call changed. */
    protected abstract void end();

    /** Binds the texture outside a batch, for uploads. */
    protected abstract void bindTexture(int texture);

    protected abstract int textureId(Texture texture);

    /** Resets the transform for a frame drawn at the GUI scale into a framebuffer of the given height. */
    protected final void startFrame(int scaleFactor, int framebufferHeight) {
        this.scaleFactor = scaleFactor;
        this.framebufferHeight = framebufferHeight;
        pixel = 1f / scaleFactor;
        translateX = 0;
        translateY = 0;
        scaleX = 1;
        scaleY = 1;
    }

    /**
     * Ends the frame. A push without its pop is a bug in the screen that drew the frame, so after turning a leftover
     * clip off this throws instead of letting the clip or transform leak into the next frame.
     */
    protected final void finishFrame() {
        boolean clipsLeft = !clips.isEmpty();
        boolean transformsLeft = !transforms.isEmpty();
        clips.clear();
        transforms.clear();
        if (clipsLeft) {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }
        if (clipsLeft || transformsLeft) {
            throw new IllegalStateException("Frame ended with " + (clipsLeft ? "a pushClip" : "a pushTransform")
                    + " that was never popped");
        }
    }

    @Override
    public void rect(float x, float y, float width, float height, int argb) {
        quad(x, y, width, height, argb, argb, argb, argb);
    }

    @Override
    public void verticalGradient(float x, float y, float width, float height, int topArgb, int bottomArgb) {
        quad(x, y, width, height, topArgb, topArgb, bottomArgb, bottomArgb);
    }

    @Override
    public void horizontalGradient(float x, float y, float width, float height, int leftArgb, int rightArgb) {
        quad(x, y, width, height, leftArgb, rightArgb, rightArgb, leftArgb);
    }

    @Override
    public void roundedRect(float x, float y, float width, float height, float radius, int argb) {
        float edge = pixel / 2;
        ringOffsets[0] = -edge;
        ringOffsets[1] = edge;
        ringAlphas[0] = 0;
        ringAlphas[1] = 1;
        roundedShape(x, y, width, height, radius, argb, 2, true);
    }

    @Override
    public void roundedOutline(float x, float y, float width, float height, float radius, float thickness, int argb) {
        if (thickness <= 0) {
            return;
        }
        float stroke = thickness * Math.min(Math.abs(scaleX), Math.abs(scaleY));
        float edge = pixel / 2;
        ringOffsets[0] = -edge;
        ringOffsets[3] = stroke + edge;
        ringAlphas[0] = 0;
        ringAlphas[3] = 0;
        if (stroke >= pixel) {
            ringOffsets[1] = edge;
            ringOffsets[2] = stroke - edge;
            ringAlphas[1] = 1;
            ringAlphas[2] = 1;
        } else {
            // A stroke thinner than a pixel peaks below full alpha, so it covers as much as its thickness.
            ringOffsets[1] = stroke / 2;
            ringOffsets[2] = stroke / 2;
            ringAlphas[1] = 2 * stroke / (stroke + pixel);
            ringAlphas[2] = ringAlphas[1];
        }
        roundedShape(x, y, width, height, radius, argb, 4, false);
    }

    @Override
    public void circle(float centerX, float centerY, float radius, int argb) {
        roundedRect(centerX - radius, centerY - radius, 2 * radius, 2 * radius, radius, argb);
    }

    @Override
    public void texture(Texture texture, float x, float y, float width, float height, int tintArgb) {
        texture(texture, x, y, width, height, 0, 0, 1, 1, tintArgb);
    }

    @Override
    public void texture(Texture texture, float x, float y, float width, float height,
                        float u0, float v0, float u1, float v1, int tintArgb) {
        if (width <= 0 || height <= 0 || tintArgb >>> 24 == 0) {
            return;
        }
        beginTextured(GL11.GL_QUADS, textureId(texture));
        texturedQuad(screenX(x), screenY(y), screenX(x + width), screenY(y + height), u0, v0, u1, v1, tintArgb);
        end();
    }

    @Override
    public void text(FontRole font, String text, float x, float y, int argb, boolean shadow) {
        if (text.isEmpty() || argb >>> 24 == 0) {
            return;
        }
        FontAtlas atlas = FontAtlas.of(font);
        // Look every glyph up before reading page versions, so the pages already hold them when uploaded.
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            atlas.glyph(codePoint);
            i += Character.charCount(codePoint);
        }
        // Whole framebuffer pixels, so unscaled text keeps the same sharpness wherever it is drawn.
        float originX = Math.round(screenX(x) * scaleFactor) / (float) scaleFactor;
        float originY = Math.round(screenY(y) * scaleFactor) / (float) scaleFactor;
        if (shadow) {
            glyphs(atlas, text, originX + scaleX, originY + scaleY, (argb & 0xFCFCFC) >> 2 | argb & 0xFF000000);
        }
        glyphs(atlas, text, originX, originY, argb);
    }

    @Override
    public void pushClip(float x, float y, float width, float height) {
        int left = Math.round(x * scaleFactor);
        int top = Math.round(y * scaleFactor);
        int right = Math.max(left, Math.round((x + width) * scaleFactor));
        int bottom = Math.max(top, Math.round((y + height) * scaleFactor));
        int[] enclosing = clips.peek();
        if (enclosing != null) {
            left = Math.max(left, enclosing[0]);
            top = Math.max(top, enclosing[1]);
            right = Math.max(left, Math.min(right, enclosing[2]));
            bottom = Math.max(top, Math.min(bottom, enclosing[3]));
        }
        int[] clip = {left, top, right, bottom};
        clips.push(clip);
        scissor(clip);
    }

    @Override
    public void popClip() {
        clips.pop();
        int[] enclosing = clips.peek();
        if (enclosing == null) {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        } else {
            scissor(enclosing);
        }
    }

    @Override
    public void pushTransform() {
        transforms.push(new float[] {translateX, translateY, scaleX, scaleY});
    }

    @Override
    public void translate(float x, float y) {
        translateX += x * scaleX;
        translateY += y * scaleY;
    }

    @Override
    public void scale(float x, float y) {
        scaleX *= x;
        scaleY *= y;
    }

    @Override
    public void popTransform() {
        float[] saved = transforms.pop();
        translateX = saved[0];
        translateY = saved[1];
        scaleX = saved[2];
        scaleY = saved[3];
    }

    /** Deletes the font page textures, for renderers whose textures GlStateManager never bound. */
    protected final void deletePageTextures() {
        for (PageTexture texture : pageTextures.values()) {
            GL11.glDeleteTextures(texture.id);
        }
        pageTextures.clear();
    }

    /**
     * Uploads pixels to the bound 2D texture with linear filtering, clamped edges and mipmaps up to {@code maxLevel}.
     * GUI images are drawn at any size, mostly smaller than their pixels.
     */
    static void upload(IntBuffer argb, int width, int height, int maxLevel) {
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, maxLevel);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_GENERATE_MIPMAP, maxLevel > 0 ? GL11.GL_TRUE : GL11.GL_FALSE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER,
                maxLevel > 0 ? GL11.GL_LINEAR_MIPMAP_LINEAR : GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0, GL12.GL_BGRA,
                GL12.GL_UNSIGNED_INT_8_8_8_8_REV, argb);
    }

    static IntBuffer pixels(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        IntBuffer pixels = BufferUtils.createIntBuffer(width * height);
        pixels.put(image.getRGB(0, 0, width, height, null, 0, width));
        pixels.flip();
        return pixels;
    }

    private float screenX(float x) {
        return translateX + scaleX * x;
    }

    private float screenY(float y) {
        return translateY + scaleY * y;
    }

    private void scissor(int[] clip) {
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(clip[0], framebufferHeight - clip[3], clip[2] - clip[0], clip[3] - clip[1]);
    }

    /** Colors at the top-left, top-right, bottom-right and bottom-left corners. */
    private void quad(float x, float y, float width, float height,
                      int topLeft, int topRight, int bottomRight, int bottomLeft) {
        if (width <= 0 || height <= 0 || (topLeft | topRight | bottomRight | bottomLeft) >>> 24 == 0) {
            return;
        }
        float x0 = screenX(x);
        float y0 = screenY(y);
        float x1 = screenX(x + width);
        float y1 = screenY(y + height);
        if (x1 < x0) {
            float swap = x0;
            x0 = x1;
            x1 = swap;
            int left = topLeft;
            topLeft = topRight;
            topRight = left;
            left = bottomLeft;
            bottomLeft = bottomRight;
            bottomRight = left;
        }
        if (y1 < y0) {
            float swap = y0;
            y0 = y1;
            y1 = swap;
            int top = topLeft;
            topLeft = bottomLeft;
            bottomLeft = top;
            top = topRight;
            topRight = bottomRight;
            bottomRight = top;
        }
        begin(GL11.GL_QUADS);
        vertex(x0, y1, bottomLeft);
        vertex(x1, y1, bottomRight);
        vertex(x1, y0, topRight);
        vertex(x0, y0, topLeft);
        end();
    }

    /** Screen-space corners; a mirrored transform swaps them, so they are swapped back with their UVs. */
    private void texturedQuad(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1,
                              int argb) {
        if (x1 < x0) {
            float swap = x0;
            x0 = x1;
            x1 = swap;
            swap = u0;
            u0 = u1;
            u1 = swap;
        }
        if (y1 < y0) {
            float swap = y0;
            y0 = y1;
            y1 = swap;
            swap = v0;
            v0 = v1;
            v1 = swap;
        }
        vertex(x0, y1, u0, v1, argb);
        vertex(x1, y1, u1, v1, argb);
        vertex(x1, y0, u1, v0, argb);
        vertex(x0, y0, u0, v0, argb);
    }

    private void glyphs(FontAtlas atlas, String text, float originX, float originY, int argb) {
        int batchPage = -1;
        float pen = 0;
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            i += Character.charCount(codePoint);
            Glyph glyph = atlas.glyph(codePoint);
            if (glyph.width() > 0) {
                if (glyph.page() != batchPage) {
                    if (batchPage != -1) {
                        end();
                    }
                    batchPage = glyph.page();
                    beginTextured(GL11.GL_QUADS, pageTexture(atlas.page(batchPage)));
                }
                float x0 = originX + scaleX * (pen + glyph.xOffset());
                float y0 = originY + scaleY * glyph.yOffset();
                texturedQuad(x0, y0, x0 + scaleX * glyph.width(), y0 + scaleY * glyph.height(),
                        glyph.u0(), glyph.v0(), glyph.u1(), glyph.v1(), argb);
            }
            pen += glyph.advance();
        }
        if (batchPage != -1) {
            end();
        }
    }

    private int pageTexture(Page page) {
        PageTexture texture = pageTextures.get(page);
        if (texture == null) {
            texture = new PageTexture(GL11.glGenTextures());
            pageTextures.put(page, texture);
        }
        int version = page.version();
        if (texture.version != version) {
            int[] argb = page.argb();
            if (pageUpload == null || pageUpload.capacity() < argb.length) {
                pageUpload = BufferUtils.createIntBuffer(argb.length);
            }
            pageUpload.clear();
            pageUpload.put(argb);
            pageUpload.flip();
            bindTexture(texture.id);
            upload(pageUpload, page.width(), page.height(), FONT_MIP_LEVELS);
            texture.version = version;
        }
        return texture.id;
    }

    /**
     * Fills or strokes a rounded rectangle from rings of its outline: {@link #ringOffsets} are the rings' inward
     * distances from the outline in screen GUI pixels, outermost first, and {@link #ringAlphas} scale the color's
     * alpha on each. Neighboring rings are joined by bands; a fill also fans the innermost ring from the center.
     */
    private void roundedShape(float x, float y, float width, float height, float radius, int argb, int rings,
                              boolean fill) {
        if (width <= 0 || height <= 0 || argb >>> 24 == 0) {
            return;
        }
        float x0 = Math.min(screenX(x), screenX(x + width));
        float x1 = Math.max(screenX(x), screenX(x + width));
        float y0 = Math.min(screenY(y), screenY(y + height));
        float y1 = Math.max(screenY(y), screenY(y + height));
        float corner = Math.max(0, Math.min(radius * Math.min(Math.abs(scaleX), Math.abs(scaleY)),
                Math.min(x1 - x0, y1 - y0) / 2));
        int segments = cornerSegments((corner + pixel) * scaleFactor);
        int points = 4 * (segments + 1);
        prepareRings(segments, points);
        for (int ring = 0; ring < rings; ring++) {
            outline(x0, y0, x1, y1, corner, ringOffsets[ring], segments, ringX[ring], ringY[ring]);
            ringColors[ring] = Math.round((argb >>> 24) * ringAlphas[ring]) << 24 | argb & 0xFFFFFF;
        }

        begin(GL11.GL_TRIANGLES);
        if (fill) {
            float centerX = (x0 + x1) / 2;
            float centerY = (y0 + y1) / 2;
            float[] innerX = ringX[rings - 1];
            float[] innerY = ringY[rings - 1];
            int color = ringColors[rings - 1];
            for (int i = 0; i < points; i++) {
                int next = (i + 1) % points;
                vertex(centerX, centerY, color);
                vertex(innerX[i], innerY[i], color);
                vertex(innerX[next], innerY[next], color);
            }
        }
        for (int ring = 0; ring + 1 < rings; ring++) {
            float[] outerX = ringX[ring];
            float[] outerY = ringY[ring];
            float[] innerX = ringX[ring + 1];
            float[] innerY = ringY[ring + 1];
            int outerColor = ringColors[ring];
            int innerColor = ringColors[ring + 1];
            for (int i = 0; i < points; i++) {
                int next = (i + 1) % points;
                vertex(innerX[i], innerY[i], innerColor);
                vertex(outerX[i], outerY[i], outerColor);
                vertex(outerX[next], outerY[next], outerColor);
                vertex(innerX[i], innerY[i], innerColor);
                vertex(outerX[next], outerY[next], outerColor);
                vertex(innerX[next], innerY[next], innerColor);
            }
        }
        end();
    }

    /**
     * Unit vectors from each corner's center to its arc points, in outline order: down the left side, along the
     * bottom, up the right side and back along the top, which is counter-clockwise on screen.
     */
    private void prepareRings(int segments, int points) {
        if (directionX.length == points) {
            return;
        }
        directionX = new float[points];
        directionY = new float[points];
        for (int ring = 0; ring < MAX_RINGS; ring++) {
            ringX[ring] = new float[points];
            ringY[ring] = new float[points];
        }
        for (int corner = 0; corner < 4; corner++) {
            double start = Math.PI * 1.5 - corner * Math.PI / 2;
            for (int step = 0; step <= segments; step++) {
                double angle = start - step * Math.PI / 2 / segments;
                directionX[corner * (segments + 1) + step] = (float) Math.cos(angle);
                directionY[corner * (segments + 1) + step] = (float) Math.sin(angle);
            }
        }
    }

    /** The outline of the rounded rectangle moved inward by {@code inset}, which is negative outside it. */
    private void outline(float x0, float y0, float x1, float y1, float radius, float inset, int segments,
                         float[] pointsX, float[] pointsY) {
        float left = x0 + inset;
        float right = x1 - inset;
        float top = y0 + inset;
        float bottom = y1 - inset;
        if (left > right) {
            left = right = (x0 + x1) / 2;
        }
        if (top > bottom) {
            top = bottom = (y0 + y1) / 2;
        }
        float arc = Math.min(Math.max(radius - inset, 0), Math.min(right - left, bottom - top) / 2);
        // Corners in outline order: top left, bottom left, bottom right, top right.
        for (int corner = 0; corner < 4; corner++) {
            float centerX = corner < 2 ? left + arc : right - arc;
            float centerY = corner == 0 || corner == 3 ? top + arc : bottom - arc;
            for (int step = 0; step <= segments; step++) {
                int index = corner * (segments + 1) + step;
                pointsX[index] = centerX + arc * directionX[index];
                pointsY[index] = centerY + arc * directionY[index];
            }
        }
    }

    /** Enough segments per quarter circle that the polygon stays within 0.1 framebuffer pixels of the arc. */
    private static int cornerSegments(float radiusPixels) {
        if (radiusPixels <= 0.1f) {
            return 1;
        }
        double step = 2 * Math.acos(1 - 0.1 / radiusPixels);
        return Math.max(1, Math.min(32, (int) Math.ceil(Math.PI / 2 / step)));
    }

    private static final class PageTexture {
        final int id;
        int version = -1;

        PageTexture(int id) {
            this.id = id;
        }
    }
}
