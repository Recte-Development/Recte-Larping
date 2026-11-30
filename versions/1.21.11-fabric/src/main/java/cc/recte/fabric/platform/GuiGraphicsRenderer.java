package cc.recte.fabric.platform;

import cc.recte.font.FontAtlas;
import cc.recte.font.Glyph;
import cc.recte.platform.FontRole;
import cc.recte.platform.Renderer;
import cc.recte.platform.Texture;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

/**
 * Draws common GUI into one frame's {@link GuiGraphics}. Like vanilla's drawing, every call records an element
 * that the game renders at the end of the frame, with the pose and clip current at the call.
 */
public final class GuiGraphicsRenderer implements Renderer {
    private final GuiGraphics graphics;
    private final float alpha;

    public GuiGraphicsRenderer(GuiGraphics graphics) {
        this(graphics, 1.0F);
    }

    /** Multiplies the alpha of everything drawn, to fade a whole layer. */
    public GuiGraphicsRenderer(GuiGraphics graphics, float alpha) {
        this.graphics = graphics;
        this.alpha = alpha;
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
        quad(x, y, width, height, leftArgb, rightArgb, leftArgb, rightArgb);
    }

    private void quad(float x, float y, float width, float height, int topLeft, int topRight, int bottomLeft,
                      int bottomRight) {
        topLeft = fade(topLeft);
        topRight = fade(topRight);
        bottomLeft = fade(bottomLeft);
        bottomRight = fade(bottomRight);
        if (width <= 0 || height <= 0 || ARGB.alpha(topLeft | topRight | bottomLeft | bottomRight) == 0) {
            return;
        }
        Matrix3x2f pose = pose();
        submit(new ColorQuadState(pose, x, y, x + width, y + height, topLeft, topRight, bottomLeft, bottomRight,
                scissor(), bounds(pose, x, y, x + width, y + height)));
    }

    @Override
    public void roundedRect(float x, float y, float width, float height, float radius, int argb) {
        shape(x, y, width, height, radius, 0, argb);
    }

    @Override
    public void roundedOutline(float x, float y, float width, float height, float radius, float thickness, int argb) {
        if (thickness > 0) {
            shape(x, y, width, height, radius, thickness, argb);
        }
    }

    @Override
    public void circle(float centerX, float centerY, float radius, int argb) {
        shape(centerX - radius, centerY - radius, 2 * radius, 2 * radius, radius, 0, argb);
    }

    private void shape(float x, float y, float width, float height, float radius, float thickness, int argb) {
        int color = fade(argb);
        Matrix3x2f pose = pose();
        float scale = (float) Math.min(Math.hypot(pose.m00(), pose.m01()), Math.hypot(pose.m10(), pose.m11()));
        if (width <= 0 || height <= 0 || ARGB.alpha(color) == 0 || scale == 0) {
            return;
        }
        // One GUI pixel after the pose, so at least one screen pixel, for the edge to fade out in.
        float margin = 1 / scale;
        RoundedPipeline.compile();
        submit(new RoundedRectState(pose, x + width / 2, y + height / 2, width / 2, height / 2,
                Mth.clamp(radius, 0, Math.min(width, height) / 2), thickness, margin, color, scissor(),
                bounds(pose, x - margin, y - margin, x + width + margin, y + height + margin)));
    }

    @Override
    public void texture(Texture texture, float x, float y, float width, float height, int tintArgb) {
        texture(texture, x, y, width, height, 0, 0, 1, 1, tintArgb);
    }

    @Override
    public void texture(Texture texture, float x, float y, float width, float height,
                        float u0, float v0, float u1, float v1, int tintArgb) {
        int color = fade(tintArgb);
        if (width <= 0 || height <= 0 || ARGB.alpha(color) == 0) {
            return;
        }
        FabricTexture gpuTexture = (FabricTexture) texture;
        Matrix3x2f pose = pose();
        submit(new TexturedQuadsState(TextureSetup.singleTexture(gpuTexture.getTextureView(), gpuTexture.getSampler()),
                pose, new float[] {x, y, x + width, y + height, u0, v0, u1, v1}, 0, 0, color, scissor(),
                bounds(pose, x, y, x + width, y + height)));
    }

    @Override
    public void text(FontRole font, String text, float x, float y, int argb, boolean shadow) {
        int color = fade(argb);
        if (text.isEmpty() || ARGB.alpha(color) == 0) {
            return;
        }
        FontAtlas atlas = FontAtlas.of(font);
        Glyph[] glyphs = new Glyph[text.codePointCount(0, text.length())];
        float[] pens = new float[glyphs.length];
        float pen = 0;
        float left = Float.MAX_VALUE;
        float top = Float.MAX_VALUE;
        float right = -Float.MAX_VALUE;
        float bottom = -Float.MAX_VALUE;
        for (int i = 0, index = 0; i < glyphs.length; i++) {
            int codePoint = text.codePointAt(index);
            index += Character.charCount(codePoint);
            Glyph glyph = atlas.glyph(codePoint);
            glyphs[i] = glyph;
            pens[i] = pen;
            if (glyph.width() > 0) {
                left = Math.min(left, pen + glyph.xOffset());
                right = Math.max(right, pen + glyph.xOffset() + glyph.width());
                top = Math.min(top, glyph.yOffset());
                bottom = Math.max(bottom, glyph.yOffset() + glyph.height());
            }
            pen += glyph.advance();
        }
        if (left > right) {
            return;
        }
        // Only now, with every glyph looked up, may the pages be read; lookups can also add pages.
        int pageCount = atlas.pageCount();
        TextureSetup[] setups = new TextureSetup[pageCount];
        float[][] quads = new float[pageCount][];
        for (int page = 0; page < pageCount; page++) {
            quads[page] = quadsOnPage(glyphs, pens, page);
            if (quads[page].length > 0) {
                setups[page] = TextureSetup.singleTexture(FontPageTextures.view(atlas.page(page)),
                        RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            }
        }
        Matrix3x2f pose = pose();
        if (shadow) {
            // Vanilla's text shadow: one pixel down and right, a quarter as bright.
            int shadowColor = ARGB.scaleRGB(color, 0.25F);
            submitGlyphs(setups, quads, pose, x + 1, y + 1, shadowColor, left, top, right, bottom);
        }
        submitGlyphs(setups, quads, pose, x, y, color, left, top, right, bottom);
    }

    private static float[] quadsOnPage(Glyph[] glyphs, float[] pens, int page) {
        int count = 0;
        for (Glyph glyph : glyphs) {
            if (glyph.page() == page && glyph.width() > 0) {
                count++;
            }
        }
        float[] quads = new float[count * 8];
        int i = 0;
        for (int g = 0; g < glyphs.length; g++) {
            Glyph glyph = glyphs[g];
            if (glyph.page() != page || glyph.width() == 0) {
                continue;
            }
            float x0 = pens[g] + glyph.xOffset();
            quads[i++] = x0;
            quads[i++] = glyph.yOffset();
            quads[i++] = x0 + glyph.width();
            quads[i++] = glyph.yOffset() + glyph.height();
            quads[i++] = glyph.u0();
            quads[i++] = glyph.v0();
            quads[i++] = glyph.u1();
            quads[i++] = glyph.v1();
        }
        return quads;
    }

    // left, top, right and bottom bound the quads of every page before the offset.
    private void submitGlyphs(TextureSetup[] setups, float[][] quads, Matrix3x2fc pose, float offsetX, float offsetY,
                              int color, float left, float top, float right, float bottom) {
        ScreenRectangle bounds = bounds(pose, offsetX + left, offsetY + top, offsetX + right, offsetY + bottom);
        for (int page = 0; page < setups.length; page++) {
            if (setups[page] != null) {
                submit(new TexturedQuadsState(setups[page], pose, quads[page], offsetX, offsetY, color, scissor(),
                        bounds));
            }
        }
    }

    /**
     * Clips ignore the pose, unlike vanilla's {@link GuiGraphics#enableScissor}, so the rectangle goes onto the
     * scissor stack as it is, widened to whole GUI pixels because the scissor works in those.
     */
    @Override
    public void pushClip(float x, float y, float width, float height) {
        int left = Mth.floor(x);
        int top = Mth.floor(y);
        graphics.scissorStack.push(new ScreenRectangle(left, top, Math.max(0, Mth.ceil(x + width) - left),
                Math.max(0, Mth.ceil(y + height) - top)));
    }

    @Override
    public void popClip() {
        graphics.scissorStack.pop();
    }

    @Override
    public void pushTransform() {
        graphics.pose().pushMatrix();
    }

    @Override
    public void translate(float x, float y) {
        graphics.pose().translate(x, y);
    }

    @Override
    public void scale(float x, float y) {
        graphics.pose().scale(x, y);
    }

    @Override
    public void rotate(float radians) {
        graphics.pose().rotate(radians);
    }

    @Override
    public void popTransform() {
        graphics.pose().popMatrix();
    }

    private int fade(int argb) {
        return ARGB.multiplyAlpha(argb, alpha);
    }

    private Matrix3x2f pose() {
        return new Matrix3x2f(graphics.pose());
    }

    private @Nullable ScreenRectangle scissor() {
        return graphics.scissorStack.peek();
    }

    /** Whole GUI pixels covering the local rectangle after the pose, cut to the clip; null when nothing shows. */
    private @Nullable ScreenRectangle bounds(Matrix3x2fc pose, float x0, float y0, float x1, float y1) {
        int left = Mth.floor(x0);
        int top = Mth.floor(y0);
        ScreenRectangle area = new ScreenRectangle(left, top, Mth.ceil(x1) - left, Mth.ceil(y1) - top)
                .transformMaxBounds(pose);
        ScreenRectangle clip = scissor();
        return clip == null ? area : clip.intersection(area);
    }

    private void submit(GuiElementRenderState state) {
        graphics.guiRenderState.submitGuiElement(state);
    }
}
