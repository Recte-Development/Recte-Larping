package cc.recte.fabric.platform;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

/**
 * Textured quads in one color: a texture region, or the glyphs a string has on one font page. {@code quads} holds
 * x0, y0, x1, y1, u0, v0, u1, v1 per quad, moved by the offset, so a string and its shadow share one array.
 */
record TexturedQuadsState(
        TextureSetup textureSetup,
        Matrix3x2fc pose,
        float[] quads,
        float offsetX,
        float offsetY,
        int color,
        @Nullable ScreenRectangle scissorArea,
        @Nullable ScreenRectangle bounds
) implements GuiElementRenderState {
    @Override
    public void buildVertices(VertexConsumer consumer) {
        for (int i = 0; i < quads.length; i += 8) {
            float x0 = quads[i] + offsetX;
            float y0 = quads[i + 1] + offsetY;
            float x1 = quads[i + 2] + offsetX;
            float y1 = quads[i + 3] + offsetY;
            consumer.addVertexWith2DPose(pose, x0, y0).setUv(quads[i + 4], quads[i + 5]).setColor(color);
            consumer.addVertexWith2DPose(pose, x0, y1).setUv(quads[i + 4], quads[i + 7]).setColor(color);
            consumer.addVertexWith2DPose(pose, x1, y1).setUv(quads[i + 6], quads[i + 7]).setColor(color);
            consumer.addVertexWith2DPose(pose, x1, y0).setUv(quads[i + 6], quads[i + 5]).setColor(color);
        }
    }

    @Override
    public RenderPipeline pipeline() {
        return RenderPipelines.GUI_TEXTURED;
    }
}
