package cc.recte.forge.platform;

import cc.recte.platform.EffectView;
import cc.recte.platform.ItemView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

/**
 * Draws screens and the HUD on the client thread from vertex arrays, as vanilla's Tessellator does but without its
 * per-vertex format handling, which cost more than everything else in a menu frame. Each batch leaves GL state the
 * way vanilla's {@code Gui.drawRect} does: texturing and alpha test on, blending off, plus a white current color.
 */
public final class GuiRenderer extends GlRenderer {
    /** Bytes per vertex: x and y floats, then RGBA bytes; textured vertices put u and v floats before the color. */
    private static final int COLORED_STRIDE = 12;
    private static final int TEXTURED_STRIDE = 20;
    private static final boolean LITTLE_ENDIAN = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN;
    /** The side of an item's GUI icon at scale 1. */
    private static final float ITEM_SIZE = 16;
    /**
     * The depth renderItemAndEffectIntoGUI centers items at while RenderItem's zLevel is 0: 100, plus the 50 it adds.
     */
    private static final float ITEM_DEPTH = 150;
    private static final int INVENTORY_SIZE = 256;
    /** A player with a hat on is about this tall in blocks, and its widest pose about this wide. */
    private static final float PLAYER_HEIGHT = 2.4f;
    private static final float PLAYER_WIDTH = 1.2f;
    /** The depth vanilla draws a GUI entity at, which the preview scales depth around. */
    private static final float PLAYER_DEPTH = 50;
    private final FloatBuffer matrix = BufferUtils.createFloatBuffer(16);
    private final FrameBlur blur = new FrameBlur();
    private final GlTexture statusIcons = new VanillaTexture(Minecraft.getMinecraft().getTextureManager(),
            new ResourceLocation("textures/gui/container/inventory.png"), INVENTORY_SIZE, INVENTORY_SIZE);
    private ByteBuffer vertices = BufferUtils.createByteBuffer(1 << 20);
    private IntBuffer words = vertices.asIntBuffer();
    private int vertexCount;
    /** The open batch's texture, 0 for a colored batch. Bound only when the batch is drawn. */
    private int texture;

    /** Starts a frame in the GUI coordinates of the scale factor, drawn into Minecraft's framebuffer. */
    public void beginFrame(int scaleFactor) {
        startFrame(scaleFactor, Minecraft.getMinecraft().displayHeight);
    }

    public void endFrame() {
        finishFrame();
    }

    @Override
    protected void beginColored() {
        texture = 0;
        words.clear();
        vertexCount = 0;
    }

    @Override
    protected void beginTextured(int texture) {
        this.texture = texture;
        words.clear();
        vertexCount = 0;
    }

    @Override
    protected void vertex(float x, float y, int argb) {
        reserve(COLORED_STRIDE / 4);
        words.put(Float.floatToRawIntBits(x));
        words.put(Float.floatToRawIntBits(y));
        words.put(rgba(argb));
        vertexCount++;
    }

    @Override
    protected void vertex(float x, float y, float u, float v, int argb) {
        reserve(TEXTURED_STRIDE / 4);
        words.put(Float.floatToRawIntBits(x));
        words.put(Float.floatToRawIntBits(y));
        words.put(Float.floatToRawIntBits(u));
        words.put(Float.floatToRawIntBits(v));
        words.put(rgba(argb));
        vertexCount++;
    }

    /** The alpha test would cut off the faint edge pixels of anti-aliased shapes and text. */
    @Override
    protected void endBatch() {
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        int stride = texture == 0 ? COLORED_STRIDE : TEXTURED_STRIDE;
        vertices.clear();
        GL11.glVertexPointer(2, GL11.GL_FLOAT, stride, vertices);
        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
        vertices.position(stride - 4);
        GL11.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, stride, vertices);
        GL11.glEnableClientState(GL11.GL_COLOR_ARRAY);
        if (texture == 0) {
            GlStateManager.disableTexture2D();
        } else {
            GlStateManager.enableTexture2D();
            GlStateManager.bindTexture(texture);
            vertices.position(8);
            OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
            GL11.glTexCoordPointer(2, GL11.GL_FLOAT, stride, vertices);
            GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        }
        boolean depthTest = suspendDepthTest();
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, vertexCount);
        resumeDepthTest(depthTest);
        GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
        GL11.glDisableClientState(GL11.GL_COLOR_ARRAY);
        if (texture != 0) {
            GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        }
        restoreState();
    }

    @Override
    protected void bindTexture(int texture) {
        GlStateManager.bindTexture(texture);
    }

    /**
     * The game's item renderer, with the count and durability bar the hotbar shows, scaled to fill the square. Block
     * models need depth testing to cover their far faces with their near ones, so the depth under the item is cleared
     * before it, which keeps items drawn earlier from hiding it, and after it, which keeps it from hiding later
     * drawing.
     */
    @Override
    public void item(ItemView item, float x, float y, float size) {
        if (size <= 0) {
            return;
        }
        flush();
        Minecraft minecraft = Minecraft.getMinecraft();
        RenderItem renderItem = minecraft.getRenderItem();
        ItemStack stack = ((ForgeItemView) item).stack;
        float scale = size / ITEM_SIZE;
        int[] bounds = screenBounds(x, y, size, size);
        // GlStateManager keeps its depth state private, and the overlays below turn depth testing on regardless.
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        GlStateManager.enableDepth();
        clearDepth(bounds);
        GlStateManager.pushMatrix();
        transformMatrix(matrix, x, y, scale, ITEM_DEPTH);
        GlStateManager.multMatrix(matrix);
        // Lights set under the transform turn with the item, so a rotated block is shaded like a turned picture of it.
        RenderHelper.enableGUIStandardItemLighting();
        renderItem.renderItemAndEffectIntoGUI(stack, 0, 0);
        GlStateManager.popMatrix();
        // The count and durability bar are flat and drawn without depth testing; around depth 0 no size moves them out
        // of the GUI's depth range.
        GlStateManager.pushMatrix();
        transformMatrix(matrix, x, y, scale, 0);
        GlStateManager.multMatrix(matrix);
        renderItem.renderItemOverlays(minecraft.fontRendererObj, stack, 0, 0);
        GlStateManager.popMatrix();
        RenderHelper.disableStandardItemLighting();
        clearDepth(bounds);
        if (!depthTest) {
            GlStateManager.disableDepth();
        }
        restoreState();
    }

    @Override
    public void player(float x, float y, float width, float height, float yaw) {
        if (!PlayerPreview.isInWorld() || width <= 0 || height <= 0) {
            return;
        }
        flush();
        float scale = Math.min(height / PLAYER_HEIGHT, width / PLAYER_WIDTH);
        int[] bounds = screenBounds(x, y, width, height);
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        GlStateManager.enableDepth();
        clearDepth(bounds);
        GlStateManager.pushMatrix();
        transformMatrix(matrix, x + width / 2, y + (height + PLAYER_HEIGHT * scale) / 2, scale, PLAYER_DEPTH);
        GlStateManager.multMatrix(matrix);
        PlayerPreview.draw((float) (40 * Math.tan(yaw / 20.0)));
        GlStateManager.popMatrix();
        clearDepth(bounds);
        if (!depthTest) {
            GlStateManager.disableDepth();
        }
        restoreState();
    }

    /** Potions that mods give no icon on the sheet draw nothing; vanilla's inventory leaves them to the mod too. */
    @Override
    public void effectIcon(EffectView effect, float x, float y, float size) {
        Potion potion = ((ForgeEffectView) effect).potion();
        if (!potion.hasStatusIcon()) {
            return;
        }
        float[] uv = statusIconUv(potion.getStatusIconIndex());
        texture(statusIcons, x, y, size, size, uv[0], uv[1], uv[2], uv[3], 0xFFFFFFFF);
    }

    /** Status icons are 18 pixels square, eight to a row from y 198 of the 256-pixel inventory sheet. */
    static float[] statusIconUv(int index) {
        float u = index % 8 * 18f / INVENTORY_SIZE;
        float v = (198 + index / 8 * 18) / (float) INVENTORY_SIZE;
        float side = 18f / INVENTORY_SIZE;
        return new float[] {u, v, u + side, v + side};
    }

    @Override
    protected int blurScreen(int[] box, int scaleFactor, float sigma, float[] mapping) {
        Minecraft minecraft = Minecraft.getMinecraft();
        return blur.blur(box[0], box[1], box[2], box[3], minecraft.displayWidth, minecraft.displayHeight, scaleFactor,
                sigma, mapping);
    }

    /** The font renderer would draw alpha under 4 opaque, as it reads such colors as having no alpha at all. */
    @Override
    protected void gameText(String text, float x, float y, int argb, boolean shadow) {
        if (argb >>> 24 < 4) {
            return;
        }
        flush();
        GlStateManager.pushMatrix();
        transformMatrix(matrix, 0, 0, 1, 0);
        GlStateManager.multMatrix(matrix);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        boolean depthTest = suspendDepthTest();
        Minecraft.getMinecraft().fontRendererObj.drawString(text, x, y, argb, shadow);
        resumeDepthTest(depthTest);
        GlStateManager.popMatrix();
        restoreState();
    }

    /**
     * Turns depth testing off and says whether it was on. Recte draws in painter's order, but vanilla keeps the depth
     * of the items it drew, such as the hotbar's, which would hide what Recte draws over them. Raw GL leaves
     * GlStateManager's depth cache as it was.
     */
    private static boolean suspendDepthTest() {
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        if (depthTest) {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
        }
        return depthTest;
    }

    private static void resumeDepthTest(boolean depthTest) {
        if (depthTest) {
            GL11.glEnable(GL11.GL_DEPTH_TEST);
        }
    }

    /** Leaves GL state as the class comment says batches do. */
    private static void restoreState() {
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        // The color array leaves GL's current color undefined, so GlStateManager's cache must not skip resetting it.
        GlStateManager.resetColor();
        GlStateManager.color(1, 1, 1, 1);
    }

    private void reserve(int count) {
        if (words.remaining() >= count) {
            return;
        }
        ByteBuffer larger = BufferUtils.createByteBuffer(vertices.capacity() * 2);
        IntBuffer largerWords = larger.asIntBuffer();
        words.flip();
        largerWords.put(words);
        vertices = larger;
        words = largerWords;
    }

    /** GL reads the color as R, G, B and A bytes, in that order in memory. */
    private static int rgba(int argb) {
        return LITTLE_ENDIAN ? argb & 0xFF00FF00 | argb >> 16 & 0xFF | (argb & 0xFF) << 16 : argb << 8 | argb >>> 24;
    }
}
