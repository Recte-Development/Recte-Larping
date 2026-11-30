package cc.recte.forge.player;

import cc.recte.module.impl.player.HandBounds;
import cc.recte.module.impl.player.Transform;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.util.EnumFacing;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;

/**
 * Adds the first-person item to ViewModel's hand bounds. RenderItem only reaches the model's own frame after the
 * item's camera transform, where nothing says the item is held, so ItemRendererMixin marks the first-person pass.
 */
public final class FirstPersonItem {
    private static final FloatBuffer MODEL_VIEW = BufferUtils.createFloatBuffer(16);
    private static final Transform TO_VIEW = new Transform();
    private static HandBounds bounds;

    private FirstPersonItem() {
    }

    /** Until {@link #end}, items drawn are the main hand's. */
    public static void begin(HandBounds bounds) {
        FirstPersonItem.bounds = bounds;
    }

    public static void end() {
        bounds = null;
    }

    /** Called as RenderItem.renderItem starts, before it halves the model and centres its block on the origin. */
    public static void track(IBakedModel model) {
        if (bounds == null) {
            return;
        }
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MODEL_VIEW);
        Transform toView = TO_VIEW.load(MODEL_VIEW).scale(0.5F, 0.5F, 0.5F).translate(-0.5F, -0.5F, -0.5F);
        if (model.isBuiltInRenderer()) {
            // Chests, skulls and banners draw themselves within the block.
            bounds.addBox(false, false, toView, 0, 0, 0, 1, 1, 1);
            return;
        }
        for (EnumFacing face : EnumFacing.values()) {
            for (BakedQuad quad : model.getFaceQuads(face)) {
                bounds.addQuad(false, false, toView, quad.getVertexData());
            }
        }
        for (BakedQuad quad : model.getGeneralQuads()) {
            bounds.addQuad(false, false, toView, quad.getVertexData());
        }
    }
}
