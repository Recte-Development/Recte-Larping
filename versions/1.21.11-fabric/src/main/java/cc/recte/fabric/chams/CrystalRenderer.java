package cc.recte.fabric.chams;

import cc.recte.Recte;
import cc.recte.module.impl.CrystalChams;
import cc.recte.module.impl.chams.ColorBuffer;
import cc.recte.module.impl.chams.ScreenShader;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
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
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Crystal Chams on 1.21.11: the vanilla crystal model submitted recolored, or skipped for a custom model, which
 * {@link #drawModels} draws at the end of the main pass.
 */
public final class CrystalRenderer {
    private static final Identifier TEXTURE =
            Identifier.withDefaultNamespace("textures/entity/end_crystal/end_crystal.png");
    private static final RenderPipeline MODEL_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "pipeline/crystal_models"))
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withCull(false)
                    .build());
    private static final RenderType MODELS = RenderType.create(Recte.MOD_ID + "_crystal_models",
            RenderSetup.builder(MODEL_PIPELINE).sortOnUpload().createRenderSetup());
    private static final ColorBuffer CORES = new ColorBuffer();
    private static final ByteBufferBuilder BYTES = new ByteBufferBuilder(RenderType.SMALL_BUFFER_SIZE);
    private static final float[] PARAMETERS = new float[4];
    /** The cores over a copy of the frame's depth, and the two half-size steps of their blur. */
    private static TextureTarget glow;
    private static TextureTarget across;
    private static TextureTarget down;
    private static GpuBuffer blurParameters;
    private static GpuBuffer bloomParameters;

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
            releaseGlow();
            return;
        }
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 eye = camera.position();
        float partialTick = camera.getPartialTickTime();
        VertexConsumer buffer = context.consumers().getBuffer(MODELS);
        CORES.clear();
        int drawn = 0;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof EndCrystal crystal) || mc.player.distanceToSqr(entity) > CrystalChams.RANGE_SQ) {
                continue;
            }
            if (drawn++ == CrystalChams.MAX_CRYSTALS) {
                break;
            }
            Vec3 foot = crystal.getPosition(partialTick);
            float age = crystal.time + partialTick;
            chams.drawModel((x, y, z, argb) -> buffer.addVertex(x, y, z).setColor(argb), foot.x, foot.y, foot.z,
                    eye.x, eye.y, eye.z, age, crystal.showsBottom(), false);
            chams.drawModel(CORES, foot.x, foot.y, foot.z, eye.x, eye.y, eye.z, age, crystal.showsBottom(), true);
        }
        if (CORES.vertexCount() == 0 || !ScreenPipelines.compiled(ScreenPipelines.BLOOM_BLUR)
                || !ScreenPipelines.compiled(ScreenPipelines.BLOOM)) {
            releaseGlow();
            return;
        }
        // The glow goes over the models, as the reference's bloom does, so they are drawn first.
        if (context.consumers() instanceof MultiBufferSource.BufferSource source) {
            source.endBatch(MODELS);
        }
        drawGlow(mc.getMainRenderTarget());
    }

    /**
     * The luminous cores, as the reference's bloom has them: drawn over a copy of the frame's depth, blurred at half
     * size across and then down, and added onto the frame.
     */
    private static void drawGlow(RenderTarget main) {
        resizeGlow(main);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        glow.copyDepthFrom(main);
        encoder.clearColorTexture(glow.getColorTexture(), 0);
        BufferBuilder builder = new BufferBuilder(BYTES, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < CORES.vertexCount(); i++) {
            builder.addVertex(CORES.x(i), CORES.y(i), CORES.z(i)).setColor(CORES.color(i));
        }
        try (MeshData mesh = builder.buildOrThrow()) {
            GpuBuffer vertices = MODEL_PIPELINE.getVertexFormat().uploadImmediateVertexBuffer(mesh.vertexBuffer());
            RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
            int indexCount = mesh.drawState().indexCount();
            GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(
                    RenderSystem.getModelViewMatrix(), new Vector4f(1, 1, 1, 1), new Vector3f(), new Matrix4f());
            try (RenderPass pass = encoder.createRenderPass(() -> "Recte crystal cores", glow.getColorTextureView(),
                    OptionalInt.empty(), glow.getDepthTextureView(), OptionalDouble.empty())) {
                pass.setPipeline(MODEL_PIPELINE);
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", transforms);
                pass.setVertexBuffer(0, vertices);
                pass.setIndexBuffer(indices.getBuffer(indexCount), indices.type());
                pass.drawIndexed(0, 0, indexCount, 1);
            }
        }
        ScreenPipelines.write(encoder, blurParameters,
                ScreenShader.blurStep(PARAMETERS, true, across.width, across.height), 4);
        ScreenPipelines.draw(encoder, "Recte crystal glow blur", across.getColorTextureView(),
                ScreenPipelines.BLOOM_BLUR, ScreenShader.BLOOM_BLUR, blurParameters, glow.getColorTextureView());
        ScreenPipelines.write(encoder, blurParameters,
                ScreenShader.blurStep(PARAMETERS, false, down.width, down.height), 4);
        ScreenPipelines.draw(encoder, "Recte crystal glow blur", down.getColorTextureView(),
                ScreenPipelines.BLOOM_BLUR, ScreenShader.BLOOM_BLUR, blurParameters, across.getColorTextureView());
        ScreenPipelines.write(encoder, bloomParameters, ScreenShader.bloomStrength(PARAMETERS), 4);
        ScreenPipelines.draw(encoder, "Recte crystal glow", main.getColorTextureView(), ScreenPipelines.BLOOM,
                ScreenShader.BLOOM, bloomParameters, down.getColorTextureView());
    }

    private static void resizeGlow(RenderTarget main) {
        int width = Math.max(1, main.width / 2);
        int height = Math.max(1, main.height / 2);
        if (glow == null) {
            glow = new TextureTarget("Recte crystal glow", main.width, main.height, true);
            across = new TextureTarget("Recte crystal glow blur", width, height, false);
            down = new TextureTarget("Recte crystal glow blur", width, height, false);
            blurParameters = ScreenPipelines.parameterBuffer("Recte crystal glow blur parameters",
                    ScreenShader.Parameters.BLOOM_BLUR);
            bloomParameters = ScreenPipelines.parameterBuffer("Recte crystal glow parameters",
                    ScreenShader.Parameters.BLOOM);
        } else if (glow.width != main.width || glow.height != main.height) {
            glow.resize(main.width, main.height);
            across.resize(width, height);
            down.resize(width, height);
        }
    }

    private static void releaseGlow() {
        if (glow == null) {
            return;
        }
        glow.destroyBuffers();
        across.destroyBuffers();
        down.destroyBuffers();
        blurParameters.close();
        bloomParameters.close();
        glow = across = down = null;
        blurParameters = bloomParameters = null;
    }
}
