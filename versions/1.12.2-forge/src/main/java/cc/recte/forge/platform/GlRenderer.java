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
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Turns {@link Renderer} calls into triangles under the current transform and hands them to a subclass in batches:
 * consecutive draws share one batch until the texture or the clip changes. Rounded shapes are built in local space
 * with a one-framebuffer-pixel alpha ramp along their outline, which anti-aliases them. Triangles reach the subclass
 * counter-clockwise on screen, also under mirroring transforms, so back-face culling never removes them.
 */
abstract class GlRenderer implements Renderer {
    static final int ALL_MIP_LEVELS = 1000;
    /** {@link FontAtlas} pads glyphs for linear filtering on the base level and the first mipmap level only. */
    private static final int FONT_MIP_LEVELS = 1;
    private static final int MAX_RINGS = 4;
    private static final int NO_BATCH = -2;
    private static final int COLORED = -1;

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
    // Local to screen GUI pixels: screen x = a x + c y + e, screen y = b x + d y + f.
    private float a = 1;
    private float b;
    private float c;
    private float d = 1;
    private float e;
    private float f;
    private int scaleFactor = 1;
    private int framebufferHeight;
    /** One framebuffer pixel in screen GUI pixels. */
    private float pixel = 1;
    /** {@link #NO_BATCH}, {@link #COLORED}, or the texture of the open textured batch. */
    private int batch = NO_BATCH;
    /**
     * While {@link #blurBehind} draws its rounded rectangle: the texture its triangles show at their screen position,
     * u = screenMapping[0] x + screenMapping[1] and v = screenMapping[2] y + screenMapping[3].
     */
    private int screenTexture;
    private final float[] screenMapping = new float[4];

    /** Starts a batch of colored triangles. */
    protected abstract void beginColored();

    /** Starts a batch of textured triangles; vertex colors multiply the texture. */
    protected abstract void beginTextured(int texture);

    protected abstract void vertex(float x, float y, int argb);

    protected abstract void vertex(float x, float y, float u, float v, int argb);

    /** Draws the batch and restores the GL state it changed. */
    protected abstract void endBatch();

    /** Binds the texture outside a batch, for uploads. */
    protected abstract void bindTexture(int texture);

    /** Limits drawing to the clip, in framebuffer pixels from the top left; null turns the limit off. */
    protected void scissor(int[] clip) {
        if (clip == null) {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            return;
        }
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(clip[0], framebufferHeight - clip[3], clip[2] - clip[0], clip[3] - clip[1]);
    }

    /** Resets the transform for a frame drawn at the GUI scale into a framebuffer of the given height. */
    protected final void startFrame(int scaleFactor, int framebufferHeight) {
        this.scaleFactor = scaleFactor;
        this.framebufferHeight = framebufferHeight;
        pixel = 1f / scaleFactor;
        setTransform(1, 0, 0, 1, 0, 0);
    }

    /**
     * Draws what is still batched and ends the frame. A push without its pop is a bug in the screen that drew the
     * frame, so after turning a leftover clip off this throws instead of letting it leak into the next frame.
     */
    protected final void finishFrame() {
        flush();
        boolean clipsLeft = !clips.isEmpty();
        boolean transformsLeft = !transforms.isEmpty();
        clips.clear();
        transforms.clear();
        if (clipsLeft) {
            scissor(null);
        }
        if (clipsLeft || transformsLeft) {
            throw new IllegalStateException("Frame ended with " + (clipsLeft ? "a pushClip" : "a pushTransform")
                    + " that was never popped");
        }
    }

    /** Draws the batched geometry now, so the caller's own draws land after it. */
    public final void flush() {
        if (batch != NO_BATCH) {
            batch = NO_BATCH;
            endBatch();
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
        float localPixel = localPixel();
        float edge = localPixel / 2;
        ringOffsets[0] = -edge;
        ringOffsets[1] = edge;
        ringAlphas[0] = 0;
        ringAlphas[1] = 1;
        roundedShape(x, y, width, height, radius, argb, 2, true, localPixel);
    }

    @Override
    public void roundedOutline(float x, float y, float width, float height, float radius, float thickness, int argb) {
        if (thickness <= 0) {
            return;
        }
        float localPixel = localPixel();
        float edge = localPixel / 2;
        ringOffsets[0] = -edge;
        ringOffsets[3] = thickness + edge;
        ringAlphas[0] = 0;
        ringAlphas[3] = 0;
        if (thickness >= localPixel) {
            ringOffsets[1] = edge;
            ringOffsets[2] = thickness - edge;
            ringAlphas[1] = 1;
            ringAlphas[2] = 1;
        } else {
            // A stroke thinner than a pixel peaks below full alpha, so it covers as much as its thickness.
            ringOffsets[1] = thickness / 2;
            ringOffsets[2] = thickness / 2;
            ringAlphas[1] = 2 * thickness / (thickness + localPixel);
            ringAlphas[2] = ringAlphas[1];
        }
        roundedShape(x, y, width, height, radius, argb, 4, false, localPixel);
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
        textured(((GlTexture) texture).glId());
        texturedQuad(x, y, x + width, y + height, u0, v0, u1, v1, tintArgb);
    }

    @Override
    public void text(FontRole font, String text, float x, float y, int argb, boolean shadow) {
        if (text.isEmpty() || argb >>> 24 == 0) {
            return;
        }
        if (font.isVanilla()) {
            gameText(text, x, y, argb, shadow);
            return;
        }
        FontAtlas atlas = FontAtlas.of(font);
        // Look every glyph up before reading page versions, so the pages already hold them when uploaded.
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            atlas.glyph(codePoint);
            i += Character.charCount(codePoint);
        }
        if (b == 0 && c == 0 && a != 0 && d != 0) {
            // Whole framebuffer pixels, so unrotated text keeps the same sharpness wherever it is drawn.
            float screenX = a * x + e;
            float screenY = d * y + f;
            x += (Math.round(screenX * scaleFactor) / (float) scaleFactor - screenX) / a;
            y += (Math.round(screenY * scaleFactor) / (float) scaleFactor - screenY) / d;
        }
        if (shadow) {
            glyphs(atlas, text, x + 1, y + 1, (argb & 0xFCFCFC) >> 2 | argb & 0xFF000000);
        }
        glyphs(atlas, text, x, y, argb);
    }

    /** The blur radius reaches three standard deviations of the Gaussian. */
    @Override
    public void blurBehind(float x, float y, float width, float height, float cornerRadius, float blurRadius) {
        if (width <= 0 || height <= 0 || blurRadius <= 0) {
            return;
        }
        flush();
        int[] box = screenBounds(x, y, width, height);
        // One pixel more on each side for the anti-aliased edge.
        box[0]--;
        box[1]--;
        box[2]++;
        box[3]++;
        int[] clip = clips.peek();
        if (clip != null) {
            box[0] = Math.max(box[0], clip[0]);
            box[1] = Math.max(box[1], clip[1]);
            box[2] = Math.min(box[2], clip[2]);
            box[3] = Math.min(box[3], clip[3]);
        }
        if (box[2] <= box[0] || box[3] <= box[1]) {
            return;
        }
        int texture = blurScreen(box, scaleFactor, blurRadius * scaleFactor / 3, screenMapping);
        if (texture == 0) {
            return;
        }
        screenTexture = texture;
        roundedRect(x, y, width, height, cornerRadius, 0xFFFFFFFF);
        screenTexture = 0;
        // The next blur draws into the same texture, so this one is drawn before that happens.
        flush();
    }

    /**
     * Blurs what the framebuffer shows in the box ({left, top, right, bottom} in framebuffer pixels from the top
     * left) and returns the texture holding the result, with how it lays out screen GUI pixels in {@code mapping}:
     * u = mapping[0] x + mapping[1], v = mapping[2] y + mapping[3]. 0 when the GPU cannot blur.
     */
    protected int blurScreen(int[] box, int scaleFactor, float sigma, float[] mapping) {
        throw new UnsupportedOperationException(getClass().getSimpleName() + " cannot blur");
    }

    @Override
    public void pushClip(float x, float y, float width, float height) {
        flush();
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
        flush();
        clips.pop();
        scissor(clips.peek());
    }

    @Override
    public void pushTransform() {
        transforms.push(new float[] {a, b, c, d, e, f});
    }

    @Override
    public void translate(float x, float y) {
        e += a * x + c * y;
        f += b * x + d * y;
    }

    @Override
    public void scale(float x, float y) {
        a *= x;
        b *= x;
        c *= y;
        d *= y;
    }

    @Override
    public void rotate(float radians) {
        float cos = (float) Math.cos(radians);
        float sin = (float) Math.sin(radians);
        setTransform(a * cos + c * sin, b * cos + d * sin, c * cos - a * sin, d * cos - b * sin, e, f);
    }

    @Override
    public void popTransform() {
        float[] saved = transforms.pop();
        setTransform(saved[0], saved[1], saved[2], saved[3], saved[4], saved[5]);
    }

    /** Draws {@link FontRole#MINECRAFT} text; only renderers on the client thread have the game's font. */
    protected void gameText(String text, float x, float y, int argb, boolean shadow) {
        throw new UnsupportedOperationException(getClass().getSimpleName() + " cannot draw the game's font");
    }

    /**
     * Puts the current transform, followed by a move to (x, y) and a uniform scale, into the buffer as a column-major
     * 4x4 matrix for {@code glMultMatrix}, for drawing that goes through GL's matrix stack instead of this renderer's
     * vertices. Depth scales as much as the drawing grows, around depth pivotZ, so 3D item models keep their
     * proportions and lighting at the depth vanilla gives them.
     */
    protected final void transformMatrix(FloatBuffer matrix, float x, float y, float scale, float pivotZ) {
        float depthScale = (float) Math.sqrt(Math.abs(a * d - b * c)) * scale;
        matrix.clear();
        matrix.put(a * scale).put(b * scale).put(0).put(0);
        matrix.put(c * scale).put(d * scale).put(0).put(0);
        matrix.put(0).put(0).put(depthScale).put(0);
        matrix.put(a * x + c * y + e).put(b * x + d * y + f).put(pivotZ * (1 - depthScale)).put(1);
        matrix.flip();
    }

    /** The framebuffer pixels the rectangle covers under the current transform: left, top, right, bottom. */
    protected final int[] screenBounds(float x, float y, float width, float height) {
        float originX = a * x + c * y + e;
        float originY = b * x + d * y + f;
        return new int[] {
                (int) Math.floor((originX + Math.min(0, a * width) + Math.min(0, c * height)) * scaleFactor),
                (int) Math.floor((originY + Math.min(0, b * width) + Math.min(0, d * height)) * scaleFactor),
                (int) Math.ceil((originX + Math.max(0, a * width) + Math.max(0, c * height)) * scaleFactor),
                (int) Math.ceil((originY + Math.max(0, b * width) + Math.max(0, d * height)) * scaleFactor)};
    }

    /** Clears depth within the framebuffer pixels, then limits drawing to the current clip again. */
    protected final void clearDepth(int[] bounds) {
        scissor(bounds);
        GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
        scissor(clips.peek());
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

    private void setTransform(float a, float b, float c, float d, float e, float f) {
        this.a = a;
        this.b = b;
        this.c = c;
        this.d = d;
        this.e = e;
        this.f = f;
    }

    /** One framebuffer pixel in local units, for a transform that scales both axes alike; 0 if it collapses. */
    private float localPixel() {
        float determinant = Math.abs(a * d - b * c);
        return determinant == 0 ? 0 : pixel / (float) Math.sqrt(determinant);
    }

    private void colored() {
        if (batch != COLORED) {
            flush();
            batch = COLORED;
            beginColored();
        }
    }

    private void textured(int texture) {
        if (batch != texture) {
            flush();
            batch = texture;
            beginTextured(texture);
        }
    }

    /** A triangle in local coordinates, counter-clockwise on screen when the transform does not mirror. */
    private void triangle(float x0, float y0, int argb0, float x1, float y1, int argb1, float x2, float y2,
                          int argb2) {
        screenVertex(a * x0 + c * y0 + e, b * x0 + d * y0 + f, argb0);
        if (a * d - b * c < 0) {
            screenVertex(a * x2 + c * y2 + e, b * x2 + d * y2 + f, argb2);
            screenVertex(a * x1 + c * y1 + e, b * x1 + d * y1 + f, argb1);
        } else {
            screenVertex(a * x1 + c * y1 + e, b * x1 + d * y1 + f, argb1);
            screenVertex(a * x2 + c * y2 + e, b * x2 + d * y2 + f, argb2);
        }
    }

    /** A vertex at a screen position, showing {@link #screenTexture} there while one is set. */
    private void screenVertex(float x, float y, int argb) {
        if (screenTexture == 0) {
            vertex(x, y, argb);
        } else {
            vertex(x, y, screenMapping[0] * x + screenMapping[1], screenMapping[2] * y + screenMapping[3], argb);
        }
    }

    private void texturedTriangle(float x0, float y0, float u0, float v0, float x1, float y1, float u1, float v1,
                                  float x2, float y2, float u2, float v2, int argb) {
        vertex(a * x0 + c * y0 + e, b * x0 + d * y0 + f, u0, v0, argb);
        if (a * d - b * c < 0) {
            vertex(a * x2 + c * y2 + e, b * x2 + d * y2 + f, u2, v2, argb);
            vertex(a * x1 + c * y1 + e, b * x1 + d * y1 + f, u1, v1, argb);
        } else {
            vertex(a * x1 + c * y1 + e, b * x1 + d * y1 + f, u1, v1, argb);
            vertex(a * x2 + c * y2 + e, b * x2 + d * y2 + f, u2, v2, argb);
        }
    }

    /** Colors at the top-left, top-right, bottom-right and bottom-left corners. */
    private void quad(float x, float y, float width, float height,
                      int topLeft, int topRight, int bottomRight, int bottomLeft) {
        if (width <= 0 || height <= 0 || (topLeft | topRight | bottomRight | bottomLeft) >>> 24 == 0) {
            return;
        }
        colored();
        float right = x + width;
        float bottom = y + height;
        triangle(x, bottom, bottomLeft, right, bottom, bottomRight, right, y, topRight);
        triangle(x, bottom, bottomLeft, right, y, topRight, x, y, topLeft);
    }

    private void texturedQuad(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1,
                              int argb) {
        texturedTriangle(x0, y1, u0, v1, x1, y1, u1, v1, x1, y0, u1, v0, argb);
        texturedTriangle(x0, y1, u0, v1, x1, y0, u1, v0, x0, y0, u0, v0, argb);
    }

    private void glyphs(FontAtlas atlas, String text, float x, float y, int argb) {
        int page = -1;
        int texture = 0;
        float pen = 0;
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            i += Character.charCount(codePoint);
            Glyph glyph = atlas.glyph(codePoint);
            if (glyph.width() > 0) {
                if (glyph.page() != page) {
                    page = glyph.page();
                    texture = pageTexture(atlas.page(page));
                }
                textured(texture);
                float x0 = x + pen + glyph.xOffset();
                float y0 = y + glyph.yOffset();
                texturedQuad(x0, y0, x0 + glyph.width(), y0 + glyph.height(),
                        glyph.u0(), glyph.v0(), glyph.u1(), glyph.v1(), argb);
            }
            pen += glyph.advance();
        }
    }

    private int pageTexture(Page page) {
        PageTexture texture = pageTextures.get(page);
        int version = page.version();
        if (texture != null && texture.version == version) {
            return texture.id;
        }
        // Immediate mode allows no texture calls inside a batch, and the upload binds over the batch's texture.
        flush();
        if (texture == null) {
            texture = new PageTexture(GL11.glGenTextures());
            pageTextures.put(page, texture);
        }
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
        return texture.id;
    }

    /**
     * Fills or strokes a rounded rectangle from rings of its outline: {@link #ringOffsets} are the rings' inward
     * distances from the outline in local units, outermost first, and {@link #ringAlphas} scale the color's alpha on
     * each. Neighboring rings are joined by bands; a fill also fans the innermost ring from the center.
     */
    private void roundedShape(float x, float y, float width, float height, float radius, int argb, int rings,
                              boolean fill, float localPixel) {
        if (width <= 0 || height <= 0 || argb >>> 24 == 0 || localPixel == 0) {
            return;
        }
        float x1 = x + width;
        float y1 = y + height;
        float corner = Math.max(0, Math.min(radius, Math.min(width, height) / 2));
        int segments = cornerSegments((corner + localPixel) / localPixel);
        int points = 4 * (segments + 1);
        prepareRings(segments, points);
        for (int ring = 0; ring < rings; ring++) {
            outline(x, y, x1, y1, corner, ringOffsets[ring], segments, ringX[ring], ringY[ring]);
            ringColors[ring] = Math.round((argb >>> 24) * ringAlphas[ring]) << 24 | argb & 0xFFFFFF;
        }

        if (screenTexture == 0) {
            colored();
        } else {
            textured(screenTexture);
        }
        if (fill) {
            float centerX = (x + x1) / 2;
            float centerY = (y + y1) / 2;
            float[] innerX = ringX[rings - 1];
            float[] innerY = ringY[rings - 1];
            int color = ringColors[rings - 1];
            for (int i = 0; i < points; i++) {
                int next = (i + 1) % points;
                triangle(centerX, centerY, color, innerX[i], innerY[i], color, innerX[next], innerY[next], color);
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
                triangle(innerX[i], innerY[i], innerColor, outerX[i], outerY[i], outerColor,
                        outerX[next], outerY[next], outerColor);
                triangle(innerX[i], innerY[i], innerColor, outerX[next], outerY[next], outerColor,
                        innerX[next], innerY[next], innerColor);
            }
        }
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

    /**
     * Enough segments per quarter circle that the polygon stays within 0.1 framebuffer pixels of the arc. A segment
     * may span 2 acos(1 - 0.1 / r); acos(1 - x) is a little over sqrt(2 x), and sqrt is much cheaper than acos.
     */
    private static int cornerSegments(float radiusPixels) {
        return Math.max(1, Math.min(32, (int) Math.ceil(Math.PI / 4 * Math.sqrt(radiusPixels / 0.2))));
    }

    private static final class PageTexture {
        final int id;
        int version = -1;

        PageTexture(int id) {
            this.id = id;
        }
    }
}
