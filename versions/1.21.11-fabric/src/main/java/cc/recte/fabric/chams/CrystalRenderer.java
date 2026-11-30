package cc.recte.fabric.chams;

import cc.recte.Recte;
import cc.recte.module.impl.CrystalChams;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EndCrystalRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.phys.Vec3;

/**
 * Crystal Chams on 1.21.11: the vanilla crystal model submitted recolored, or skipped for a custom model, which
 * {@link #drawModels} draws at the end of the main pass.
 */
public final class CrystalRenderer {
    private static final Identifier TEXTURE =
            Identifier.withDefaultNamespace("textures/entity/end_crystal/end_crystal.png");
    private static final RenderType MODELS = RenderType.create(Recte.MOD_ID + "_crystal_models",
            RenderSetup.builder(RenderPipelines.register(RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "pipeline/crystal_models"))
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withCull(false)
                    .build())).sortOnUpload().createRenderSetup());

    private CrystalRenderer() {
    }

    /** In place of the vanilla model submission. */
    public static void submitVanilla(SubmitNodeCollector collector, Model<? super EndCrystalRenderState> model,
                                     EndCrystalRenderState state, PoseStack poseStack, RenderType renderType,
                                     int light, int overlay, int outlineColor,
                                     ModelFeatureRenderer.CrumblingOverlay crumbling, Runnable original) {
        if (CrystalViewRenderer.hidesModel(state)) {
            return;
        }
        CrystalChams chams = CrystalChams.enabled();
        if (chams == null) {
            original.run();
            return;
        }
        if (chams.replacesModel() && Minecraft.getInstance().player.distanceToSqr(state.x, state.y, state.z)
                <= CrystalChams.RANGE_SQ) {
            return;
        }
        if (!chams.recolorsVanilla()) {
            original.run();
            return;
        }
        RenderType type = chams.glows() ? RenderTypes.entityTranslucentEmissive(TEXTURE)
                : chams.translucent() ? RenderTypes.entityTranslucent(TEXTURE) : renderType;
        collector.submitModel(model, state, poseStack, type, chams.glows() ? LightTexture.FULL_BRIGHT : light, overlay,
                chams.tint(state.x, state.z), null, outlineColor, crumbling);
    }

    /** At the end of the main pass: the custom models near the player, relative to the camera. */
    public static void drawModels(WorldRenderContext context) {
        CrystalChams chams = CrystalChams.enabled();
        Minecraft mc = Minecraft.getInstance();
        if (chams == null || !chams.replacesModel() || mc.level == null || mc.player == null) {
            return;
        }
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 eye = camera.position();
        float partialTick = camera.getPartialTickTime();
        VertexConsumer buffer = context.consumers().getBuffer(MODELS);
        int drawn = 0;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof EndCrystal crystal) || mc.player.distanceToSqr(entity) > CrystalChams.RANGE_SQ) {
                continue;
            }
            if (drawn++ == CrystalChams.MAX_CRYSTALS) {
                break;
            }
            Vec3 foot = crystal.getPosition(partialTick);
            chams.drawModel((x, y, z, argb) -> buffer.addVertex(x, y, z).setColor(argb), foot.x, foot.y, foot.z,
                    eye.x, eye.y, eye.z, crystal.time + partialTick, crystal.showsBottom(), false);
        }
    }
}
