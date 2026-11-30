package cc.recte.fabric.platform;

import java.util.Arrays;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * Collects consecutive quads that share a kind, texture and clip into one GUI element. Vanilla's GUI state checks
 * every element against the ones it may overlap, so the menu's thousands of small draws as separate elements
 * would cost more than drawing them.
 */
final class QuadBatch {
    private final GuiGraphics graphics;
    private QuadsState.Kind kind = QuadsState.Kind.COLOR;
    private TextureSetup textureSetup = TextureSetup.noTexture();
    private @Nullable ScreenRectangle scissor;
    private float[] floats = new float[1024];
    private int[] ints = new int[512];
    private int floatCount;
    private int intCount;
    private int vertexCount;
    private float minX;
    private float minY;
    private float maxX;
    private float maxY;
    private boolean used;

    QuadBatch(GuiGraphics graphics) {
        this.graphics = graphics;
    }

    /** Whether any quad has been added since the batch was made, flushed or not. */
    boolean isUsed() {
        return used;
    }

    /** Prepares to add quads of this kind under the current clip, submitting what came before if it differs. */
    void use(QuadsState.Kind kind, TextureSetup textureSetup) {
        ScreenRectangle scissor = graphics.scissorStack.peek();
        if (vertexCount > 0 && (kind != this.kind || !textureSetup.equals(this.textureSetup)
                || !Objects.equals(scissor, this.scissor))) {
            flush();
        }
        this.kind = kind;
        this.textureSetup = textureSetup;
        this.scissor = scissor;
    }

    void colorVertex(float x, float y, int color) {
        position(x, y, 2, 1);
        ints[intCount++] = color;
    }

    void texturedVertex(float x, float y, float u, float v, int color) {
        position(x, y, 4, 1);
        floats[floatCount++] = u;
        floats[floatCount++] = v;
        ints[intCount++] = color;
    }

    void roundedVertex(float x, float y, float margin, float localX, float localY, int color, int radius,
                       int thickness) {
        position(x, y, 5, 3);
        floats[floatCount++] = margin;
        floats[floatCount++] = localX;
        floats[floatCount++] = localY;
        ints[intCount++] = color;
        ints[intCount++] = radius;
        ints[intCount++] = thickness;
    }

    private void position(float x, float y, int floatsNeeded, int intsNeeded) {
        if (floatCount + floatsNeeded > floats.length) {
            floats = Arrays.copyOf(floats, floats.length * 2);
        }
        if (intCount + intsNeeded > ints.length) {
            ints = Arrays.copyOf(ints, ints.length * 2);
        }
        if (vertexCount == 0) {
            minX = maxX = x;
            minY = maxY = y;
        } else {
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
        }
        floats[floatCount++] = x;
        floats[floatCount++] = y;
        vertexCount++;
        used = true;
    }

    /** Submits the collected quads as one element; returns the screen area it covers within the clip, if any. */
    @Nullable ScreenRectangle flush() {
        if (vertexCount == 0) {
            return null;
        }
        int left = Mth.floor(minX);
        int top = Mth.floor(minY);
        ScreenRectangle area = new ScreenRectangle(left, top, Mth.ceil(maxX) - left, Mth.ceil(maxY) - top);
        ScreenRectangle bounds = scissor == null ? area : scissor.intersection(area);
        graphics.guiRenderState.submitGuiElement(new QuadsState(kind, textureSetup, Arrays.copyOf(floats, floatCount),
                Arrays.copyOf(ints, intCount), vertexCount, scissor, bounds));
        floatCount = 0;
        intCount = 0;
        vertexCount = 0;
        return bounds;
    }
}
