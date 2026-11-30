package cc.recte.fabric.platform;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import org.jspecify.annotations.Nullable;

/**
 * Quads from consecutive draw calls of one kind, with positions already moved by the pose they were drawn with.
 * Per vertex, {@code floats} holds x and y, then u and v for {@link Kind#TEXTURED}, or the shape's margin and the
 * position from its center for the rounded kinds; {@code ints} holds the color, then radius and thickness in
 * sixteenths of a GUI pixel for the rounded kinds.
 */
record QuadsState(
        Kind kind,
        TextureSetup textureSetup,
        float[] floats,
        int[] ints,
        int vertexCount,
        @Nullable ScreenRectangle scissorArea,
        @Nullable ScreenRectangle bounds
) implements GuiElementRenderState {
    enum Kind {
        COLOR(2, 1),
        TEXTURED(4, 1),
        ROUNDED(5, 3),
        /** A rounded shape filled with the blurred copy of the frame its texture setup holds; see {@link RegionBlur}. */
        BLURRED(5, 3);

        final int floatsPerVertex;
        final int intsPerVertex;

        Kind(int floatsPerVertex, int intsPerVertex) {
            this.floatsPerVertex = floatsPerVertex;
            this.intsPerVertex = intsPerVertex;
        }
    }

    @Override
    public void buildVertices(VertexConsumer consumer) {
        for (int vertex = 0, f = 0, i = 0; vertex < vertexCount; vertex++) {
            switch (kind) {
                case COLOR -> consumer.addVertex(floats[f], floats[f + 1], 0).setColor(ints[i]);
                case TEXTURED -> consumer.addVertex(floats[f], floats[f + 1], 0)
                        .setUv(floats[f + 2], floats[f + 3])
                        .setColor(ints[i]);
                case ROUNDED, BLURRED -> consumer.addVertex(floats[f], floats[f + 1], floats[f + 2])
                        .setUv(floats[f + 3], floats[f + 4])
                        .setColor(ints[i])
                        .setUv1(ints[i + 1], ints[i + 2]);
            }
            f += kind.floatsPerVertex;
            i += kind.intsPerVertex;
        }
    }

    @Override
    public RenderPipeline pipeline() {
        return switch (kind) {
            case COLOR -> RenderPipelines.GUI;
            case TEXTURED -> RenderPipelines.GUI_TEXTURED;
            case ROUNDED -> RoundedPipeline.PIPELINE;
            case BLURRED -> RoundedPipeline.BLURRED;
        };
    }
}
