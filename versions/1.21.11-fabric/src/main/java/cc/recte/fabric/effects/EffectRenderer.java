package cc.recte.fabric.effects;

import cc.recte.Recte;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.Effects;
import cc.recte.module.impl.effect.Mesh;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

import java.util.Locale;

/** Ticks effects with the client and draws their mesh at the end of the main world pass, before particles. */
public final class EffectRenderer {
    private static final Identifier ATLAS = Identifier.fromNamespaceAndPath(Recte.MOD_ID, Mesh.ATLAS);
    private static final RenderType[] LAYER_TYPES = new RenderType[Mesh.Layer.values().length];
    private static final EffectFrame FRAME = new EffectFrame();
    private static final Mesh MESH = new Mesh();
    private static PlayerModel wideModel;
    private static PlayerModel slimModel;

    static {
        for (Mesh.Layer layer : Mesh.Layer.values()) {
            String name = "effects_" + layer.name().toLowerCase(Locale.ROOT);
            RenderPipeline.Builder pipeline = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "pipeline/" + name))
                    .withVertexShader("core/position_tex_color")
                    .withFragmentShader("core/position_tex_color")
                    .withSampler("Sampler0")
                    .withBlend(layer.additive ? BlendFunction.LIGHTNING : BlendFunction.TRANSLUCENT)
                    .withDepthWrite(layer.solid)
                    .withCull(layer.solid)
                    .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS);
            if (!layer.depthTested) {
                pipeline.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST);
            }
            LAYER_TYPES[layer.ordinal()] = RenderType.create(Recte.MOD_ID + "_" + name,
                    RenderSetup.builder(pipeline.build())
                            .withTexture("Sampler0", ATLAS)
                            .bufferSize(RenderType.SMALL_BUFFER_SIZE)
                            .createRenderSetup());
        }
    }

    private EffectRenderer() {
    }

    /** The render type a mesh layer draws with. */
    static RenderType layerType(Mesh.Layer layer) {
        return LAYER_TYPES[layer.ordinal()];
    }

    /** Once, when the client starts. */
    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(FabricEffectWorld.INSTANCE::tick);
        WorldRenderEvents.END_MAIN.register(EffectRenderer::render);
    }

    /** Vertices are relative to the camera; the pass's model-view holds only the camera rotation. */
    private static void render(WorldRenderContext context) {
        FabricEffectWorld world = FabricEffectWorld.INSTANCE;
        if (!world.isLoaded()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 eye = camera.position();
        Vector3fc left = camera.leftVector();
        Vector3fc up = camera.upVector();
        FRAME.originX = eye.x;
        FRAME.originY = eye.y;
        FRAME.originZ = eye.z;
        FRAME.cameraX = eye.x;
        FRAME.cameraY = eye.y;
        FRAME.cameraZ = eye.z;
        FRAME.rightX = -left.x();
        FRAME.rightY = -left.y();
        FRAME.rightZ = -left.z();
        FRAME.upX = up.x();
        FRAME.upY = up.y();
        FRAME.upZ = up.z();
        FRAME.partialTicks = camera.getPartialTickTime();
        FRAME.aspect = (float) mc.getWindow().getWidth() / Math.max(1, mc.getWindow().getHeight());
        FRAME.tanHalfFov = (float) Math.tan(Math.toRadians(mc.options.fov().get()) / 2);
        FRAME.firstPerson = mc.options.getCameraType().isFirstPerson() && camera.entity() == mc.player;
        FRAME.player = world.player();
        Effects.render(FRAME, MESH, mc.isPaused());
        MultiBufferSource consumers = context.consumers();
        if (MESH.partCount() > 0) {
            drawParts(mc, consumers);
        }
        for (Mesh.Layer layer : Mesh.Layer.values()) {
            Mesh.Buffer vertices = MESH.buffer(layer);
            int count = vertices.vertexCount();
            if (count == 0) {
                continue;
            }
            VertexConsumer buffer = consumers.getBuffer(LAYER_TYPES[layer.ordinal()]);
            for (int i = 0; i < count; i++) {
                buffer.addVertex(vertices.x(i), vertices.y(i), vertices.z(i))
                        .setUv(vertices.u(i), vertices.v(i))
                        .setColor(vertices.color(i));
            }
        }
    }

    /** Player model parts from finishers, fullbright and translucent, in their rest pose. */
    private static void drawParts(Minecraft mc, MultiBufferSource consumers) {
        if (wideModel == null) {
            EntityModelSet models = mc.getEntityModels();
            wideModel = new PlayerModel(models.bakeLayer(ModelLayers.PLAYER), false);
            slimModel = new PlayerModel(models.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        }
        PoseStack pose = new PoseStack();
        for (int i = 0; i < MESH.partCount(); i++) {
            Mesh.PartDraw draw = MESH.part(i);
            PlayerModel model = draw.avatar.slim ? slimModel : wideModel;
            ModelPart box = switch (draw.part) {
                case HEAD -> model.head;
                case BODY -> model.body;
                case RIGHT_ARM -> model.rightArm;
                case LEFT_ARM -> model.leftArm;
                case RIGHT_LEG -> model.rightLeg;
                case LEFT_LEG -> model.leftLeg;
            };
            ModelPart layer = switch (draw.part) {
                case HEAD -> model.hat;
                case BODY -> model.jacket;
                case RIGHT_ARM -> model.rightSleeve;
                case LEFT_ARM -> model.leftSleeve;
                case RIGHT_LEG -> model.rightPants;
                case LEFT_LEG -> model.leftPants;
            };
            box.resetPose();
            layer.visible = (draw.avatar.layers & draw.part.layer) != 0;
            pose.pushPose();
            pose.translate(draw.x, draw.y, draw.z);
            pose.mulPose(Axis.YP.rotation((float) Math.PI - draw.yaw));
            pose.mulPose(Axis.XP.rotation(draw.rotX));
            pose.mulPose(Axis.YP.rotation(draw.rotY));
            pose.mulPose(Axis.ZP.rotation(draw.rotZ));
            float scale = 0.9375f * draw.scale;
            pose.scale(-scale * draw.stretchX, -scale * draw.stretchY, scale * draw.stretchZ);
            pose.translate(-draw.part.boxX(draw.avatar.slim) / 16f, -draw.part.boxY / 16f, 0f);
            VertexConsumer buffer = consumers.getBuffer(RenderTypes.entityTranslucent((Identifier) draw.avatar.skin));
            box.render(pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, draw.argb);
            pose.popPose();
        }
    }
}
