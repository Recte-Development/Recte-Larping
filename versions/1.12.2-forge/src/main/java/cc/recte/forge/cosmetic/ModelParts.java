package cc.recte.forge.cosmetic;

import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;

/** Model part transforms for cosmetics attached to a player's parts. */
final class ModelParts {
    private static final float DEGREES_PER_RADIAN = (float) (180 / Math.PI);

    private ModelParts() {
    }

    /**
     * Moves the GL matrix into the part's frame, as {@link ModelRenderer#postRender} does, even while the part is
     * hidden: postRender does nothing for a hidden part, and Headless Korblox hides the head and legs that hats and
     * the spike follow.
     */
    static void follow(ModelRenderer part, float scale) {
        GlStateManager.translate(part.rotationPointX * scale, part.rotationPointY * scale, part.rotationPointZ * scale);
        if (part.rotateAngleZ != 0) {
            GlStateManager.rotate(part.rotateAngleZ * DEGREES_PER_RADIAN, 0, 0, 1);
        }
        if (part.rotateAngleY != 0) {
            GlStateManager.rotate(part.rotateAngleY * DEGREES_PER_RADIAN, 0, 1, 0);
        }
        if (part.rotateAngleX != 0) {
            GlStateManager.rotate(part.rotateAngleX * DEGREES_PER_RADIAN, 1, 0, 0);
        }
    }
}
