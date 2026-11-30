package cc.recte.forge.player;

import cc.recte.module.impl.player.HandBounds;
import cc.recte.module.impl.player.Transform;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.util.EnumFacing;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;

/**
 * Adds first-person items to ViewModel's hand bounds. RenderItem only reaches a model's own frame after the item's
 * camera transform, where nothing says which hand holds it, so ItemRendererMixin marks each hand's pass.
 */
public final class FirstPersonItem {
    private static final FloatBuffer MODEL_VIEW = BufferUtils.createFloatBuffer(16);
    private static final Transform TO_VIEW = new Transform();
    private static HandBounds bounds;
    private static boolean offhand;
    private static boolean leftArm;

    private FirstPersonItem() {
    }

    /** Until {@link #end}, items drawn are this hand's. "Left arm" is the side of the screen it is drawn on. */
    public static void begin(HandBounds bounds, boolean offhand, boolean leftArm) {
        FirstPersonItem.bounds = bounds;
        FirstPersonItem.offhand = offhand;
        FirstPersonItem.leftArm = leftArm;
    }

    public static void end() {
        bounds = null;
    }

    /** Called as RenderItem.renderItem starts, before it centres the model's block on the origin. */
    public static void track(IBakedModel model) {
        if (bounds == null) {
            return;
        }
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MODEL_VIEW);
        Transform toView = TO_VIEW.load(MODEL_VIEW).translate(-0.5F, -0.5F, -0.5F);
        if (model.isBuiltInRenderer()) {
            // Shields, chests, skulls and banners draw themselves within the block.
            bounds.addBox(offhand, leftArm, toView, 0, 0, 0, 1, 1, 1);
            return;
        }
        for (EnumFacing face : EnumFacing.values()) {
            for (BakedQuad quad : model.getQuads(null, face, 0L)) {
                bounds.addQuad(offhand, leftArm, toView, quad.getVertexData());
            }
        }
        for (BakedQuad quad : model.getQuads(null, null, 0L)) {
            bounds.addQuad(offhand, leftArm, toView, quad.getVertexData());
        }
    }
}
