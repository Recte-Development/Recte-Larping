package cc.recte.fabric.platform;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

/** A flat or gradient rectangle with float edges, unlike vanilla's fill. */
record ColorQuadState(
        Matrix3x2fc pose,
        float x0,
        float y0,
        float x1,
        float y1,
        int topLeft,
        int topRight,
        int bottomLeft,
        int bottomRight,
        @Nullable ScreenRectangle scissorArea,
        @Nullable ScreenRectangle bounds
) implements GuiElementRenderState {
    @Override
    public void buildVertices(VertexConsumer consumer) {
        consumer.addVertexWith2DPose(pose, x0, y0).setColor(topLeft);
        consumer.addVertexWith2DPose(pose, x0, y1).setColor(bottomLeft);
        consumer.addVertexWith2DPose(pose, x1, y1).setColor(bottomRight);
        consumer.addVertexWith2DPose(pose, x1, y0).setColor(topRight);
    }

    @Override
    public RenderPipeline pipeline() {
        return RenderPipelines.GUI;
    }

    @Override
    public TextureSetup textureSetup() {
        return TextureSetup.noTexture();
    }
}
