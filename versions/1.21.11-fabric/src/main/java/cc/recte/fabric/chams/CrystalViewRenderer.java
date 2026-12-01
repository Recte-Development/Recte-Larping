package cc.recte.fabric.chams;

import cc.recte.Recte;
import cc.recte.module.impl.CrystalView;
import cc.recte.module.impl.chams.CrystalBuffer;
import cc.recte.module.impl.chams.CrystalShader;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.object.crystal.EndCrystalModel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.state.EndCrystalRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Crystal View on 1.21.11: crystals are tracked when the frame's render states are extracted, so entity submission
 * knows which vanilla models to hide, and at the end of the main pass the shapes, shells and pops are drawn in a
 * render pass of their own, which binds the {@code CrystalParameters} block render types cannot.
 */
public final class CrystalViewRenderer {
    private static final Identifier TEXTURE =
            Identifier.withDefaultNamespace("textures/entity/end_crystal/end_crystal.png");
    private static final String SHADERS = "chams/crystal_";
    private static final List<String> HIDDEN_PARTICLES = Arrays.asList("explosion", "explosion_emitter", "poof",
            "smoke", "large_smoke");
    /** By shader kind, variant, and whether it draws over terrain. */
    private static final RenderPipeline[][][] PIPELINES = new RenderPipeline[CrystalShader.values().length][4][2];
    private static final float[] PARAMETERS = new float[20];
    private static final CrystalBuffer QUADS = new CrystalBuffer();
    private static final ByteBufferBuilder BYTES = new ByteBufferBuilder(RenderType.SMALL_BUFFER_SIZE);
    private static final EndCrystalRenderState SHELL_STATE = new EndCrystalRenderState();
    private static GpuBuffer parameters;
    private static EndCrystalModel shell;

    private CrystalViewRenderer() {
    }

    /** As the frame's render states are extracted, before entities are submitted. */
    public static void track(WorldExtractionContext context) {
        CrystalView view = CrystalView.enabled();
        Minecraft mc = Minecraft.getInstance();
        if (view == null || mc.level == null || mc.player == null) {
            return;
        }
        long now = System.nanoTime();
        float partialTick = mc.gameRenderer.getMainCamera().getPartialTickTime();
        view.beginFrame(mc.level);
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof EndCrystal crystal && !crystal.isRemoved()) {
                Vec3 foot = crystal.getPosition(partialTick);
                view.track(crystal.getId(), crystal, foot.x, foot.y, foot.z, crystal.time + partialTick, now);
            }
        }
        view.endFrame(now, mc.player.getX(), mc.player.getY(), mc.player.getZ(), CrystalViewRenderer::unloaded,
                CrystalViewRenderer::playPop);
    }

    private static boolean unloaded(Object entity) {
        Entity.RemovalReason reason = ((Entity) entity).getRemovalReason();
        return reason == Entity.RemovalReason.UNLOADED_TO_CHUNK || reason == Entity.RemovalReason.UNLOADED_WITH_PLAYER
                || reason == Entity.RemovalReason.CHANGED_DIMENSION;
    }

    /** Shapes replace the model of a crystal that is not popped; beamed crystals of the dragon fight keep theirs. */
    public static boolean hidesModel(EndCrystalRenderState state) {
        CrystalView view = CrystalView.enabled();
        return view != null && state.beamOffset == null
                && view.hidesModel(((CrystalStateAccess) state).recte$chams$id());
    }

    public static void explosion(Vec3 center) {
        CrystalView view = CrystalView.enabled();
        if (view != null) {
            view.explosion(center.x, center.y, center.z, System.nanoTime());
        }
    }

    /** Mute Vanilla Boom: the explosion sound at a crystal. */
    public static boolean mutes(SoundInstance sound) {
        CrystalView view = CrystalView.enabled();
        return view != null && view.mutesVanillaBoom()
                && sound.getIdentifier().getPath().equals("entity.generic.explode")
                && view.nearCrystal(sound.getX(), sound.getY(), sound.getZ(), System.nanoTime());
    }

    /** Hide Vanilla Particles: explosion blasts and smoke at a crystal. */
    public static boolean hidesParticle(ParticleOptions options, double x, double y, double z) {
        CrystalView view = CrystalView.enabled();
        if (view == null || !view.hidesVanillaParticles()) {
            return false;
        }
        Identifier type = BuiltInRegistries.PARTICLE_TYPE.getKey(options.getType());
        return type != null && type.getNamespace().equals("minecraft") && HIDDEN_PARTICLES.contains(type.getPath())
                && view.nearCrystal(x, y, z, System.nanoTime());
    }

    /** Chime and Amethyst, the vanilla pop sounds. */
    private static void playPop(String sound, double x, double y, double z, float volume, float pitch) {
        SoundEvent event = sound.equals("Chime") ? SoundEvents.AMETHYST_BLOCK_RESONATE
                : SoundEvents.AMETHYST_CLUSTER_BREAK;
        Minecraft.getInstance().level.playLocalSound(x, y, z, event, SoundSource.BLOCKS, volume, pitch, false);
    }

    /** At the end of the main pass, into the main color and depth targets. */
    public static void draw(WorldRenderContext context) {
        CrystalView view = CrystalView.enabled();
        Minecraft mc = Minecraft.getInstance();
        if (view == null || mc.level == null) {
            return;
        }
        long now = System.nanoTime();
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 eye = camera.position();
        float[] right = negated(camera.leftVector());
        float[] up = components(camera.upVector());
        float[] back = negated(camera.forwardVector());
        view.parameters(PARAMETERS, now, right, up, back);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        if (parameters == null) {
            parameters = RenderSystem.getDevice().createBuffer(() -> "Recte crystal view parameters",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, PARAMETERS.length * 4L);
        }
        ScreenPipelines.write(encoder, parameters, PARAMETERS, PARAMETERS.length);
        boolean drawn;
        if (view.shapeStyle()) {
            QUADS.clear();
            view.drawShapes(QUADS, now, eye.x, eye.y, eye.z, right, up);
            drawn = drawQuads(encoder, CrystalShader.SHAPE, view.variant());
        } else {
            drawn = drawSkins(encoder, view, now, eye);
        }
        QUADS.clear();
        view.drawPops(QUADS, now, eye.x, eye.y, eye.z, right, up);
        drawn &= drawQuads(encoder, CrystalShader.POP, 0);
        view.unavailable(drawn ? "" : "Its shaders did not build on this graphics driver; see the log");
    }

    private static boolean drawQuads(CommandEncoder encoder, CrystalShader kind, int variant) {
        if (QUADS.vertexCount() == 0) {
            return true;
        }
        RenderPipeline pipeline = pipeline(kind, variant);
        if (pipeline == null) {
            return false;
        }
        QUADS.sortBackToFront();
        BufferBuilder builder = new BufferBuilder(BYTES, VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        for (int i = 0; i < QUADS.vertexCount(); i++) {
            vertex(builder, QUADS.get(i, 0), QUADS.get(i, 1), QUADS.get(i, 2), QUADS.color(i), QUADS.get(i, 3),
                    QUADS.get(i, 4), QUADS.get(i, 5), QUADS.get(i, 6));
        }
        submit(encoder, pipeline, builder.build(), false);
        return true;
    }

    /** Each shell is the vanilla model's own cubes, posed by its animation, inflated and recolored for the shader. */
    private static boolean drawSkins(CommandEncoder encoder, CrystalView view, long now, Vec3 eye) {
        RenderPipeline pipeline = pipeline(CrystalShader.SKIN, view.variant());
        if (pipeline == null) {
            return false;
        }
        if (shell == null) {
            shell = new EndCrystalModel(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.END_CRYSTAL));
        }
        BufferBuilder builder = new BufferBuilder(BYTES, VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        Vector3f corner = new Vector3f();
        view.drawSkins(now, (x, y, z, age, strength, inflate, seed) -> {
            SHELL_STATE.ageInTicks = age;
            SHELL_STATE.showsBottom = false;
            shell.setupAnim(SHELL_STATE);
            PoseStack pose = new PoseStack();
            pose.translate(x - eye.x, y - eye.y, z - eye.z);
            pose.scale(2, 2, 2);
            pose.translate(0, -0.5f, 0);
            int alpha = Math.round(Math.min(1, strength / 2) * 255) << 24;
            shell.root().visit(pose, (part, path, index, cube) -> {
                if (path.contains("base")) {
                    return;
                }
                int layer = path.contains("cube") ? 2 : path.contains("inner") ? 1 : 0;
                float centerX = (cube.minX + cube.maxX) / 2;
                float centerY = (cube.minY + cube.maxY) / 2;
                float centerZ = (cube.minZ + cube.maxZ) / 2;
                for (ModelPart.Polygon polygon : cube.polygons) {
                    ModelPart.Vertex[] vertices = polygon.vertices();
                    if (vertices.length != 4) {
                        continue;
                    }
                    for (int i = 0; i < 4; i++) {
                        ModelPart.Vertex v = vertices[i];
                        part.pose().transformPosition((centerX + (v.x() - centerX) * inflate) / 16,
                                (centerY + (v.y() - centerY) * inflate) / 16,
                                (centerZ + (v.z() - centerZ) * inflate) / 16, corner);
                        // Red and green mark the face corner, blue the layer, alpha the strength.
                        int color = alpha | (i == 1 || i == 2 ? 0xFF0000 : 0) | (i >= 2 ? 0xFF00 : 0)
                                | Math.round(layer / 2f * 255);
                        vertex(builder, corner.x, corner.y, corner.z, color, v.u(), v.v(), (float) (eye.y + corner.y),
                                seed);
                    }
                }
            });
        });
        submit(encoder, pipeline, builder.build(), true);
        return true;
    }

    /** The two extra floats travel as the bits of the overlay and light coordinates. */
    private static void vertex(BufferBuilder builder, float x, float y, float z, int argb, float u, float v,
                               float auxA, float auxB) {
        int a = Float.floatToRawIntBits(auxA);
        int b = Float.floatToRawIntBits(auxB);
        builder.addVertex(x, y, z).setColor(argb).setUv(u, v).setUv1(a & 0xFFFF, a >>> 16).setUv2(b & 0xFFFF, b >>> 16)
                .setNormal(0, 1, 0);
    }

    private static void submit(CommandEncoder encoder, RenderPipeline pipeline, MeshData mesh, boolean textured) {
        if (mesh == null) {
            return;
        }
        try (MeshData drawn = mesh) {
            RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
            GpuBuffer vertices = RenderSystem.getDevice().createBuffer(() -> "Recte crystal view vertices",
                    GpuBuffer.USAGE_VERTEX, drawn.vertexBuffer());
            RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
            int indexCount = drawn.drawState().indexCount();
            GpuBuffer indexBuffer = indices.getBuffer(indexCount);
            GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(
                    RenderSystem.getModelViewMatrix(), new Vector4f(1, 1, 1, 1), new Vector3f(), new Matrix4f());
            try (RenderPass pass = encoder.createRenderPass(() -> "Recte crystal view", main.getColorTextureView(),
                    OptionalInt.empty(), main.getDepthTextureView(), OptionalDouble.empty())) {
                pass.setPipeline(pipeline);
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", transforms);
                pass.setUniform("CrystalParameters", parameters);
                if (textured) {
                    AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(TEXTURE);
                    pass.bindTexture("Sampler0", texture.getTextureView(), texture.getSampler());
                }
                pass.setVertexBuffer(0, vertices);
                pass.setIndexBuffer(indexBuffer, indices.type());
                pass.drawIndexed(0, 0, indexCount, 1);
            }
            vertices.close();
        }
    }

    /** The pipeline of a shader kind and variant, or null if it did not build (the device logs why). */
    private static RenderPipeline pipeline(CrystalShader kind, int variant) {
        CrystalView view = CrystalView.enabled();
        int overTerrain = view != null && view.drawsThroughWalls() ? 1 : 0;
        RenderPipeline pipeline = PIPELINES[kind.ordinal()][variant][overTerrain];
        if (pipeline == null) {
            String name = kind.name().toLowerCase(Locale.ROOT) + "_" + variant;
            RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID,
                            "pipeline/crystal_" + name + (overTerrain == 1 ? "_through_walls" : "")))
                    .withVertexShader(Identifier.fromNamespaceAndPath(Recte.MOD_ID, SHADERS + "vertex"))
                    .withFragmentShader(Identifier.fromNamespaceAndPath(Recte.MOD_ID, SHADERS + name))
                    .withUniform("CrystalParameters", UniformType.UNIFORM_BUFFER)
                    .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
                    .withDepthWrite(false)
                    .withCull(false)
                    .withVertexFormat(DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS);
            if (kind == CrystalShader.SKIN) {
                builder.withSampler("Sampler0");
            }
            if (overTerrain == 1) {
                builder.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST);
            }
            pipeline = builder.build();
            PIPELINES[kind.ordinal()][variant][overTerrain] = pipeline;
        }
        return RenderSystem.getDevice().precompilePipeline(pipeline, CrystalViewRenderer::source).isValid()
                ? pipeline : null;
    }

    private static String source(Identifier id, ShaderType type) {
        String path = id.getPath();
        if (!id.getNamespace().equals(Recte.MOD_ID) || !path.startsWith(SHADERS)) {
            return Minecraft.getInstance().getShaderManager().getShader(id, type);
        }
        String name = path.substring(SHADERS.length());
        if (name.equals("vertex")) {
            return CrystalShader.SHAPE.vertex(true);
        }
        int split = name.lastIndexOf('_');
        return CrystalShader.valueOf(name.substring(0, split).toUpperCase(Locale.ROOT))
                .fragment(true, Integer.parseInt(name.substring(split + 1)));
    }

    private static float[] components(Vector3fc vector) {
        return new float[] {vector.x(), vector.y(), vector.z()};
    }

    private static float[] negated(Vector3fc vector) {
        return new float[] {-vector.x(), -vector.y(), -vector.z()};
    }
}
