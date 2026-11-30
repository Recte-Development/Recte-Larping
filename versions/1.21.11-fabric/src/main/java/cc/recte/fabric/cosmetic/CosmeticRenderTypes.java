package cc.recte.fabric.cosmetic;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Untextured, unlit cosmetic geometry: depth tested, both faces, no depth writes, sorted back to front. */
final class CosmeticRenderTypes {
    static final RenderType TRANSLUCENT = RenderType.create("recte_cosmetic_translucent",
            RenderSetup.builder(pipeline("cosmetic_translucent", BlendFunction.TRANSLUCENT)).sortOnUpload()
                    .createRenderSetup());
    /** Adds the color weighted by its alpha, for light. */
    static final RenderType ADDITIVE = RenderType.create("recte_cosmetic_additive",
            RenderSetup.builder(pipeline("cosmetic_additive", BlendFunction.LIGHTNING)).sortOnUpload()
                    .createRenderSetup());

    private CosmeticRenderTypes() {
    }

    private static RenderPipeline pipeline(String name, BlendFunction blend) {
        return RenderPipelines.register(RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath("recte", "pipeline/" + name))
                .withBlend(blend)
                .withCull(false)
                .build());
    }

    /**
     * Where the viewer is, in the frame of the given pose, for geometry that faces the camera. The world is drawn
     * relative to the camera, so the camera is the origin; GUI previews look along -z from far away.
     */
    static float[] cameraIn(PoseStack.Pose pose) {
        float depth = RenderSystem.getProjectionType() == ProjectionType.ORTHOGRAPHIC ? 10000 : 0;
        Vector3f camera = new Matrix4f(pose.pose()).invert().transformPosition(0, 0, depth, new Vector3f());
        return new float[] {camera.x, camera.y, camera.z};
    }
}
