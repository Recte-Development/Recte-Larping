package cc.recte.fabric.platform;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import org.joml.Matrix3x2fc;
import org.joml.Vector2f;
import org.jspecify.annotations.Nullable;

/**
 * A rounded rectangle, filled or outlined with {@code thickness} inside its edge. The quad extends {@code margin}
 * past the shape so the shader has room for the anti-aliased edge.
 */
record RoundedRectState(
        Matrix3x2fc pose,
        float centerX,
        float centerY,
        float halfWidth,
        float halfHeight,
        float radius,
        float thickness,
        float margin,
        int color,
        @Nullable ScreenRectangle scissorArea,
        @Nullable ScreenRectangle bounds
) implements GuiElementRenderState {
    @Override
    public void buildVertices(VertexConsumer consumer) {
        float x = halfWidth + margin;
        float y = halfHeight + margin;
        vertex(consumer, -x, -y);
        vertex(consumer, -x, y);
        vertex(consumer, x, y);
        vertex(consumer, x, -y);
    }

    private void vertex(VertexConsumer consumer, float localX, float localY) {
        Vector2f position = pose.transformPosition(centerX + localX, centerY + localY, new Vector2f());
        consumer.addVertex(position.x, position.y, margin)
                .setUv(localX, localY)
                .setColor(color)
                .setUv1(sixteenths(radius), sixteenths(thickness));
    }

    // Rounded down, so the shader never sees a radius past the half size it derives from the quad.
    private static int sixteenths(float pixels) {
        return Math.min((int) (pixels * 16), Short.MAX_VALUE);
    }

    @Override
    public RenderPipeline pipeline() {
        return RoundedPipeline.PIPELINE;
    }

    @Override
    public TextureSetup textureSetup() {
        return TextureSetup.noTexture();
    }
}
