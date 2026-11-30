package cc.recte.fabric.effects;

import cc.recte.Recte;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.Effects;
import cc.recte.module.impl.effect.Mesh;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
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

    static {
        for (Mesh.Layer layer : Mesh.Layer.values()) {
            String name = "effects_" + layer.name().toLowerCase(Locale.ROOT);
            RenderPipeline.Builder pipeline = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "pipeline/" + name))
                    .withVertexShader("core/position_tex_color")
                    .withFragmentShader("core/position_tex_color")
                    .withSampler("Sampler0")
                    .withBlend(layer.additive ? BlendFunction.LIGHTNING : BlendFunction.TRANSLUCENT)
                    .withDepthWrite(false)
                    .withCull(false)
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
        FRAME.firstPerson = mc.options.getCameraType().isFirstPerson() && camera.entity() == mc.player;
        FRAME.player = world.player();
        Effects.render(FRAME, MESH, mc.isPaused());
        MultiBufferSource consumers = context.consumers();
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
}
