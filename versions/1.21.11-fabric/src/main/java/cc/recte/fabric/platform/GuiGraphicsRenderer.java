package cc.recte.fabric.platform;

import cc.recte.font.FontAtlas;
import cc.recte.font.Glyph;
import cc.recte.platform.EffectView;
import cc.recte.platform.FontRole;
import cc.recte.platform.ItemView;
import cc.recte.platform.Renderer;
import cc.recte.platform.Texture;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;
import org.joml.Matrix3x2fc;
import org.joml.Vector2f;

/**
 * Draws common GUI into one frame's {@link GuiGraphics}. Like vanilla's drawing, calls are recorded and rendered at
 * the end of the frame, with the pose and clip current at each call. Consecutive calls are recorded together, so
 * nothing shows until {@link #flush} after the last one.
 */
public final class GuiGraphicsRenderer implements Renderer {
    /** Vanilla lays out an item and its decorations in a slot this many GUI pixels wide. */
    private static final float ITEM_SLOT_SIZE = 16;
    /** A player with a hat on is about this tall in blocks, and its widest pose about this wide. */
    private static final float PLAYER_HEIGHT = 2.4f;
    private static final float PLAYER_WIDTH = 1.2f;

    private final GuiGraphics graphics;
    private final QuadBatch batch;
    private boolean drewThroughVanilla;

    public GuiGraphicsRenderer(GuiGraphics graphics) {
        this.graphics = graphics;
        batch = new QuadBatch(graphics);
    }

    /** Records what the calls since the last flush drew. */
    public void flush() {
        batch.flush();
    }

    /**
     * The frame's graphics, for a caller that submits its own GUI elements. Call {@link #flush} first, so they land
     * after what was drawn so far.
     */
    public GuiGraphics graphics() {
        return graphics;
    }

    /** True while no call so far has drawn anything visible. */
    public boolean isBlank() {
        return !batch.isUsed() && !drewThroughVanilla;
    }

    /** Records the batch so far, so that what vanilla draws next lands above it. */
    private void flushBeforeVanilla() {
        batch.flush();
        drewThroughVanilla = true;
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
        if (width <= 0 || height <= 0 || ARGB.alpha(topLeft | topRight | bottomLeft | bottomRight) == 0) {
            return;
        }
        Matrix3x2fc pose = graphics.pose();
        float x1 = x + width;
        float y1 = y + height;
        batch.use(QuadsState.Kind.COLOR, TextureSetup.noTexture());
        batch.colorVertex(screenX(pose, x, y), screenY(pose, x, y), topLeft);
        batch.colorVertex(screenX(pose, x, y1), screenY(pose, x, y1), bottomLeft);
        batch.colorVertex(screenX(pose, x1, y1), screenY(pose, x1, y1), bottomRight);
        batch.colorVertex(screenX(pose, x1, y), screenY(pose, x1, y), topRight);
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
        shape(QuadsState.Kind.ROUNDED, TextureSetup.noTexture(), x, y, width, height, radius, thickness, argb);
    }

    private void shape(QuadsState.Kind kind, TextureSetup textureSetup, float x, float y, float width, float height,
                       float radius, float thickness, int argb) {
        Matrix3x2fc pose = graphics.pose();
        float scale = (float) Math.min(Math.hypot(pose.m00(), pose.m01()), Math.hypot(pose.m10(), pose.m11()));
        if (width <= 0 || height <= 0 || ARGB.alpha(argb) == 0 || scale == 0) {
            return;
        }
        // One GUI pixel after the pose, so at least one screen pixel, for the edge to fade out in.
        float margin = 1 / scale;
        float halfWidth = width / 2 + margin;
        float halfHeight = height / 2 + margin;
        float centerX = x + width / 2;
        float centerY = y + height / 2;
        int radiusSixteenths = sixteenths(Mth.clamp(radius, 0, Math.min(width, height) / 2));
        int thicknessSixteenths = sixteenths(thickness);
        RoundedPipeline.compile();
        batch.use(kind, textureSetup);
        for (int corner = 0; corner < 4; corner++) {
            // Corners in vanilla's order: top left, bottom left, bottom right, top right.
            float localX = corner < 2 ? -halfWidth : halfWidth;
            float localY = corner == 0 || corner == 3 ? -halfHeight : halfHeight;
            float px = centerX + localX;
            float py = centerY + localY;
            batch.roundedVertex(screenX(pose, px, py), screenY(pose, px, py), margin, localX, localY, argb,
                    radiusSixteenths, thicknessSixteenths);
        }
    }

    // Rounded down, so the shader never sees a radius past the half size it derives from the quad.
    private static int sixteenths(float pixels) {
        return Math.min((int) (pixels * 16), Short.MAX_VALUE);
    }

    @Override
    public void texture(Texture texture, float x, float y, float width, float height, int tintArgb) {
        texture(texture, x, y, width, height, 0, 0, 1, 1, tintArgb);
    }

    @Override
    public void texture(Texture texture, float x, float y, float width, float height,
                        float u0, float v0, float u1, float v1, int tintArgb) {
        if (width <= 0 || height <= 0 || ARGB.alpha(tintArgb) == 0) {
            return;
        }
        AbstractTexture gpuTexture = texture instanceof SkinTexture skin
                ? Minecraft.getInstance().getTextureManager().getTexture(skin.path())
                : (FabricTexture) texture;
        batch.use(QuadsState.Kind.TEXTURED,
                TextureSetup.singleTexture(gpuTexture.getTextureView(), gpuTexture.getSampler()));
        texturedQuad(graphics.pose(), x, y, x + width, y + height, u0, v0, u1, v1, tintArgb);
    }

    @Override
    public void text(FontRole font, String text, float x, float y, int argb, boolean shadow) {
        if (text.isEmpty() || ARGB.alpha(argb) == 0) {
            return;
        }
        if (font.isVanilla()) {
            vanillaText(text, x, y, argb, shadow);
            return;
        }
        FontAtlas atlas = FontAtlas.of(font);
        int firstPage = Integer.MAX_VALUE;
        int lastPage = -1;
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            i += Character.charCount(codePoint);
            Glyph glyph = atlas.glyph(codePoint);
            if (glyph.width() > 0) {
                firstPage = Math.min(firstPage, glyph.page());
                lastPage = Math.max(lastPage, glyph.page());
            }
        }
        // Only now, with every glyph looked up, may the pages be read.
        if (shadow) {
            // Vanilla's text shadow: one pixel down and right, a quarter as bright.
            glyphs(atlas, text, x + 1, y + 1, ARGB.scaleRGB(argb, 0.25F), firstPage, lastPage);
        }
        glyphs(atlas, text, x, y, argb, firstPage, lastPage);
    }

    private void vanillaText(String text, float x, float y, int argb, boolean shadow) {
        flushBeforeVanilla();
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        // Vanilla text starts on whole GUI pixels; the translation keeps the fraction.
        pose.translate(x, y);
        graphics.drawString(Minecraft.getInstance().font, text, 0, 0, argb, shadow);
        pose.popMatrix();
    }

    /** One textured quad per code point with pixels, page by page. */
    private void glyphs(FontAtlas atlas, String text, float x, float y, int color, int firstPage, int lastPage) {
        Matrix3x2fc pose = graphics.pose();
        for (int page = firstPage; page <= lastPage; page++) {
            boolean pageInUse = false;
            float pen = x;
            for (int i = 0; i < text.length(); ) {
                int codePoint = text.codePointAt(i);
                i += Character.charCount(codePoint);
                Glyph glyph = atlas.glyph(codePoint);
                if (glyph.page() == page && glyph.width() > 0) {
                    if (!pageInUse) {
                        pageInUse = true;
                        batch.use(QuadsState.Kind.TEXTURED, TextureSetup.singleTexture(
                                FontPageTextures.view(atlas.page(page)),
                                RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)));
                    }
                    float left = pen + glyph.xOffset();
                    float top = y + glyph.yOffset();
                    texturedQuad(pose, left, top, left + glyph.width(), top + glyph.height(),
                            glyph.u0(), glyph.v0(), glyph.u1(), glyph.v1(), color);
                }
                pen += glyph.advance();
            }
        }
    }

    private void texturedQuad(Matrix3x2fc pose, float x0, float y0, float x1, float y1,
                              float u0, float v0, float u1, float v1, int color) {
        batch.texturedVertex(screenX(pose, x0, y0), screenY(pose, x0, y0), u0, v0, color);
        batch.texturedVertex(screenX(pose, x0, y1), screenY(pose, x0, y1), u0, v1, color);
        batch.texturedVertex(screenX(pose, x1, y1), screenY(pose, x1, y1), u1, v1, color);
        batch.texturedVertex(screenX(pose, x1, y0), screenY(pose, x1, y0), u1, v0, color);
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
    public void item(ItemView item, float x, float y, float size) {
        if (size <= 0) {
            return;
        }
        ItemStack stack = ((FabricItemView) item).stack();
        flushBeforeVanilla();
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(size / ITEM_SLOT_SIZE);
        graphics.renderItem(stack, 0, 0);
        graphics.renderItemDecorations(Minecraft.getInstance().font, stack, 0, 0);
        pose.popMatrix();
    }

    @Override
    public void player(float x, float y, float width, float height, float yaw) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || width <= 0 || height <= 0) {
            return;
        }
        flushBeforeVanilla();
        // The entity draw takes screen coordinates and ignores the pose, so the box goes through it here.
        Vector2f corner = graphics.pose().transformPosition(x, y, new Vector2f());
        Vector2f opposite = graphics.pose().transformPosition(x + width, y + height, new Vector2f());
        int x1 = Math.round(Math.min(corner.x, opposite.x));
        int y1 = Math.round(Math.min(corner.y, opposite.y));
        int x2 = Math.round(Math.max(corner.x, opposite.x));
        int y2 = Math.round(Math.max(corner.y, opposite.y));
        int scale = Math.max(1, Math.round(Math.min((y2 - y1) / PLAYER_HEIGHT, (x2 - x1) / PLAYER_WIDTH)));
        // Vanilla turns the body by atan((centerX - mouseX) / 40) * 20 degrees, as the inventory's player follows the
        // pointer.
        float lookX = (x1 + x2) / 2f - (float) (40 * Math.tan(yaw / 20.0));
        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, x1, y1, x2, y2, scale, 0.0625f, lookX,
                (y1 + y2) / 2f, player);
    }

    @Override
    public void effectIcon(EffectView effect, float x, float y, float size) {
        if (size <= 0) {
            return;
        }
        Identifier sprite = Gui.getMobEffectSprite(((FabricEffectView) effect).instance().getEffect());
        flushBeforeVanilla();
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(size);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, 0, 0, 1, 1);
        pose.popMatrix();
    }

    /**
     * The shape draws a blurred copy of the frame that {@link RegionBlur} makes right before the shape's turn among
     * the GUI's draws, so whatever is drawn below it is blurred, the world included.
     */
    @Override
    public void blurBehind(float x, float y, float width, float height, float cornerRadius, float blurRadius) {
        if (blurRadius <= 0) {
            return;
        }
        TextureSetup backdrop = RegionBlur.backdrop();
        batch.flush();
        shape(QuadsState.Kind.BLURRED, backdrop, x, y, width, height, cornerRadius, 0, 0xFFFFFFFF);
        ScreenRectangle area = batch.flush();
        if (area != null) {
            RegionBlur.request(backdrop, area, blurRadius);
        }
    }

    @Override
    public void popTransform() {
        graphics.pose().popMatrix();
    }

    private static float screenX(Matrix3x2fc pose, float x, float y) {
        return pose.m00() * x + pose.m10() * y + pose.m20();
    }

    private static float screenY(Matrix3x2fc pose, float x, float y) {
        return pose.m01() * x + pose.m11() * y + pose.m21();
    }
}
