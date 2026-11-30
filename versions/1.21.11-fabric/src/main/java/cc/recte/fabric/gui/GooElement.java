package cc.recte.fabric.gui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import org.jspecify.annotations.Nullable;

/**
 * One label's goo quad. {@code corners} holds x and y for each corner after the pose, {@code texels} the field
 * texel there, both in vanilla's corner order; the rest is the same at every corner, packed as the shader reads
 * it: the clock as Position.z, the droplet in quarter texels as UV1, its strength and the nearness and focus as
 * UV2.
 */
record GooElement(
        RenderPipeline pipeline,
        TextureSetup textureSetup,
        float[] corners,
        float[] texels,
        float clock,
        int color,
        int dropX,
        int dropY,
        int strength,
        int nearAndFocus,
        @Nullable ScreenRectangle scissorArea,
        @Nullable ScreenRectangle bounds
) implements GuiElementRenderState {
    @Override
    public void buildVertices(VertexConsumer consumer) {
        for (int corner = 0; corner < 4; corner++) {
            consumer.addVertex(corners[corner * 2], corners[corner * 2 + 1], clock)
                    .setUv(texels[corner * 2], texels[corner * 2 + 1])
                    .setColor(color)
                    .setUv1(dropX, dropY)
                    .setUv2(strength, nearAndFocus);
        }
    }
}
