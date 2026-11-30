package cc.recte.fabric.cosmetic;

import cc.recte.module.impl.cosmetic.CosmeticBlend;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Unlit cosmetic geometry, depth tested. Untextured types draw both faces and, except solid ones, write no depth
 * and sort back to front.
 */
final class CosmeticRenderTypes {
    private static final RenderType SOLID = RenderType.create("recte_cosmetic_solid",
            RenderSetup.builder(RenderPipelines.register(RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("recte", "pipeline/cosmetic_solid"))
                    .withoutBlend()
                    .withDepthWrite(true)
                    .withCull(false)
                    .build())).createRenderSetup());
    private static final RenderType TRANSLUCENT = blended("cosmetic_translucent", BlendFunction.TRANSLUCENT);
    private static final RenderType ADDITIVE = blended("cosmetic_additive", BlendFunction.LIGHTNING);
    /** Opaque, textured and lit by its vertex colors; back faces culled. */
    private static final RenderPipeline TEXTURED = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("recte", "pipeline/cosmetic_textured"))
                    .withoutBlend()
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(true)
                    .withCull(true)
                    .build());

    private static final RenderPipeline SPRITES = sprites("cosmetic_sprites", BlendFunction.TRANSLUCENT);
    private static final RenderPipeline GLOWING_SPRITES = sprites("cosmetic_glowing_sprites", BlendFunction.LIGHTNING);

    private CosmeticRenderTypes() {
    }

    /** Camera-facing sprites cut from an atlas: blended, depth tested without writing depth, both faces. */
    static RenderType sprites(String name, Identifier atlas, CosmeticBlend blend) {
        return RenderType.create("recte_cosmetic_" + name,
                RenderSetup.builder(blend == CosmeticBlend.ADDITIVE ? GLOWING_SPRITES : SPRITES)
                        .withTexture("Sampler0", atlas).sortOnUpload().createRenderSetup());
    }

    private static RenderPipeline sprites(String name, BlendFunction blend) {
        return RenderPipelines.register(RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath("recte", "pipeline/" + name))
                .withBlend(blend)
                .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                .withDepthWrite(false)
                .withCull(false)
                .build());
    }

    static RenderType of(CosmeticBlend blend) {
        switch (blend) {
            case SOLID:
                return SOLID;
            case TRANSLUCENT:
                return TRANSLUCENT;
            case ADDITIVE:
                return ADDITIVE;
            default:
                throw new IllegalArgumentException(blend.name());
        }
    }

    /** Submission order for hat-like geometry: opaque with the entities, then blended, then light. */
    static int order(CosmeticBlend blend) {
        return blend == CosmeticBlend.SOLID ? 0 : blend == CosmeticBlend.TRANSLUCENT ? 2 : 3;
    }

    /** A new type for the texture; create one per texture and keep it. */
    static RenderType textured(String name, Identifier texture) {
        return RenderType.create("recte_cosmetic_" + name,
                RenderSetup.builder(TEXTURED).withTexture("Sampler0", texture).createRenderSetup());
    }

    private static RenderType blended(String name, BlendFunction blend) {
        return RenderType.create("recte_" + name,
                RenderSetup.builder(RenderPipelines.register(RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                        .withLocation(Identifier.fromNamespaceAndPath("recte", "pipeline/" + name))
                        .withBlend(blend)
                        .withCull(false)
                        .build())).sortOnUpload().createRenderSetup());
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
