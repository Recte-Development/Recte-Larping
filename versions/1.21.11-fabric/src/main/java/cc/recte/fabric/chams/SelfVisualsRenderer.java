package cc.recte.fabric.chams;

import cc.recte.Recte;
import cc.recte.fabric.mixin.module.chams.RenderTypeAccessor;
import cc.recte.module.impl.SelfVisuals;
import cc.recte.module.impl.chams.CometSprites;
import cc.recte.module.impl.chams.ScreenShader;
import cc.recte.module.impl.chams.SelfMaterial;
import cc.recte.module.impl.chams.SpriteBuffer;
import cc.recte.theme.Colors;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerCapeModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.Predicate;

/**
 * SelfVisuals on 1.21.11. While the local player's render state is submitted, a recording collector keeps its
 * models and held items and holds back the vanilla parts the material replaces. Before translucent terrain the
 * outline, Liquid Glass's refraction, the material and the comets are drawn from those records in render passes of
 * their own, and at the end of the main pass the glow; where the translucent hook does not run, all of it happens
 * at the end of the main pass. First-person arms and items are recorded the same way and drawn with the hand pass.
 */
public final class SelfVisualsRenderer {
    private static final String SHADER_FAILED = "Its shaders did not build on this graphics driver; see the log";
    private static final String SHADERS = "chams/selfvisuals_";
    private static final Identifier COMET_SPRITES = Identifier.fromNamespaceAndPath(Recte.MOD_ID,
            "chams/selfvisuals_comets");
    private static final RenderPipeline HALO = ScreenPipelines.create(ScreenShader.SELF_HALO,
            BlendFunction.TRANSLUCENT, "");
    private static final RenderPipeline BLUR = ScreenPipelines.create(ScreenShader.SELF_BLUR, null, "");
    private static final RenderPipeline REFRACTION = ScreenPipelines.create(ScreenShader.SELF_REFRACTION, null, "");
    private static final RenderPipeline BLOOM = ScreenPipelines.create(ScreenShader.SELF_BLOOM,
            BlendFunction.ADDITIVE, "");
    private static final RenderPipeline COMETS = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "pipeline/selfvisuals_comets"))
            .withVertexShader("core/position_tex_color")
            .withFragmentShader("core/position_tex_color")
            .withSampler("Sampler0")
            .withBlend(BlendFunction.LIGHTNING)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
            .build();
    /** Material pipelines by material and pass, built on first use. */
    private static final RenderPipeline[][] PIPELINES =
            new RenderPipeline[SelfMaterial.values().length][Pass.values().length];

    private static final List<Draw> RECORDS = new ArrayList<>();
    private static final List<Draw> HAND_RECORDS = new ArrayList<>();
    private static final ByteBufferBuilder BYTES = new ByteBufferBuilder(RenderType.SMALL_BUFFER_SIZE);
    private static final ByteBufferBuilder SORT_BYTES = new ByteBufferBuilder(RenderType.TRANSIENT_BUFFER_SIZE);
    private static final float[] PARAMETERS = new float[16];
    private static final float[] SCREEN = new float[8];
    private static final SpriteBuffer COMET_QUADS = new SpriteBuffer();

    /** The module while this frame's records restyle the local player, else null. */
    private static SelfVisuals frame;
    /** The module while the hand pass styles first-person arms or items, else null. */
    private static SelfVisuals hands;
    private static boolean drawnBeforeTranslucent;
    private static boolean bloomed;
    private static TextureTarget mask;
    private static TextureTarget glass;
    private static TextureTarget bloom;
    private static TextureTarget ping;
    private static TextureTarget pong;
    private static GpuTexture sceneColor;
    private static GpuTextureView sceneColorView;
    private static GpuBuffer haloParameters;
    private static GpuBuffer blurParameters;
    private static GpuBuffer refractionParameters;
    private static GpuBuffer bloomParameters;
    private static boolean spritesLoaded;

    private SelfVisualsRenderer() {
    }

    /** Which of the player's draws a pass takes, and how it blends and writes depth. */
    private enum Pass {
        BODY,
        MASK,
        GLASS,
        BLOOM
    }

    private enum Kind {
        BODY,
        CAPE,
        /** Armor, the elytra, a worn skull: the player's other models. */
        OTHER,
        ITEM,
        /** An armor glint held back with the armor it covers, drawn again over the styled armor. */
        GLINT
    }

    /** The fog color of the frame being drawn, which Liquid Glass reflects as its sky. */
    public static void fogColor(Vector4f color) {
        SelfVisuals visuals = SelfVisuals.enabled();
        if (visuals != null) {
            visuals.environment(0xFF000000 | channel(color.x()) << 16 | channel(color.y()) << 8 | channel(color.z()));
        }
    }

    /**
     * The collector an entity's render state is submitted to: for the local player's state, while SelfVisuals
     * restyles it, one that records its models and holds back the vanilla parts the material replaces.
     */
    public static SubmitNodeCollector collector(EntityRenderState state, SubmitNodeCollector vanilla) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (!(state instanceof AvatarRenderState avatar) || player == null || avatar.id != player.getId()) {
            return vanilla;
        }
        SelfVisuals visuals = SelfVisuals.enabled();
        if (visuals == null || !visuals.stylesThirdPerson() || mc.options.getCameraType().isFirstPerson()
                || player.isSpectator() || !visuals.rendersModel() && !visuals.drawsOutline() || !ready(visuals)) {
            return vanilla;
        }
        frame = visuals;
        RECORDS.clear();
        Vec3 camera = mc.gameRenderer.getMainCamera().position();
        return (SubmitNodeCollector) recorder(SubmitNodeCollector.class,
                new Recorder(vanilla, RECORDS, false, (float) (state.x - camera.x), (float) (state.y - camera.y)));
    }

    /** Before translucent terrain: everything but the glow. */
    public static void beforeTranslucent(WorldRenderContext context) {
        drawnBeforeTranslucent = true;
        drawFrame();
    }

    /** At the end of the main pass: the glow, after the rest if the translucent hook did not run. */
    public static void endMain(WorldRenderContext context) {
        if (!drawnBeforeTranslucent) {
            drawFrame();
        }
        drawnBeforeTranslucent = false;
        SelfVisuals visuals = frame != null ? frame : SelfVisuals.enabled();
        if (visuals != null && (bloomed || visuals.cometBloom() && COMET_QUADS.vertexCount() > 0)) {
            drawBloom(visuals);
        }
        bloomed = false;
        frame = null;
        RECORDS.clear();
        COMET_QUADS.clear();
    }

    private static void drawFrame() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        SelfVisuals visuals = SelfVisuals.enabled();
        if (visuals == null || player == null) {
            return;
        }
        float partialTick = mc.gameRenderer.getMainCamera().getPartialTickTime();
        boolean thirdPerson = visuals.stylesThirdPerson() && !mc.options.getCameraType().isFirstPerson();
        Vec3 position = player.position();
        Vec3 drawn = player.getPosition(partialTick);
        visuals.updateComets(thirdPerson && player.isAlive() && !player.isInvisible() && !player.isSpectator(),
                mc.level, player, position.x, position.y, position.z, drawn.x, drawn.y, drawn.z,
                player.getBbHeight(), player.getBbWidth(), partialTick);
        RenderTarget main = mc.getMainRenderTarget();
        if (frame != null && !RECORDS.isEmpty()) {
            resize(main);
            if (frame.drawsOutline()) {
                drawOutline(frame, main, partialTick);
            }
            if (frame.refracts()) {
                drawRefraction(frame, main, partialTick);
            }
            if (frame.rendersModel()) {
                drawRecords(RECORDS, SelfVisualsRenderer::styled, frame, frame.material(), Pass.BODY,
                        frame.opacity(), partialTick, main.getColorTextureView(), main.getDepthTextureView());
                drawGlints();
            }
            if (frame.modelBloom()) {
                bloomed = true;
            }
        }
        COMET_QUADS.clear();
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 eye = camera.position();
        Vector3fc left = camera.leftVector();
        Vector3fc up = camera.upVector();
        visuals.drawComets(COMET_QUADS, eye.x, eye.y, eye.z, eye.x, eye.y, eye.z,
                new float[] {-left.x(), -left.y(), -left.z()}, new float[] {up.x(), up.y(), up.z()});
        if (COMET_QUADS.vertexCount() > 0) {
            drawComets(main.getColorTextureView(), main.getDepthTextureView());
        }
    }

    /** The silhouette's border, and its halo with Outline Bloom, outside the player as the scene shows it. */
    private static void drawOutline(SelfVisuals visuals, RenderTarget main, float partialTick) {
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        mask.copyDepthFrom(main);
        encoder.clearColorTexture(mask.getColorTexture(), 0);
        drawRecords(RECORDS, draw -> draw.kind != Kind.GLINT, visuals, SelfMaterial.SILHOUETTE, Pass.MASK, 1,
                partialTick, mask.getColorTextureView(), mask.getDepthTextureView());
        GpuTextureView source = mask.getColorTextureView();
        if (visuals.outlineBloom()) {
            blur(encoder, source);
            source = pong.getColorTextureView();
        }
        ScreenPipelines.write(encoder, haloParameters, visuals.haloParameters(SCREEN, main.width, main.height), 8);
        ScreenPipelines.draw(encoder, "Recte self outline", main.getColorTextureView(), HALO, ScreenShader.SELF_HALO,
                haloParameters, source, mask.getColorTextureView());
    }

    /** Shifts the scene behind the glass along its normals, before the glass is drawn over it. */
    private static void drawRefraction(SelfVisuals visuals, RenderTarget main, float partialTick) {
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(main.getColorTexture(), sceneColor, 0, 0, 0, 0, 0, main.width, main.height);
        glass.copyDepthFrom(main);
        encoder.clearColorTexture(glass.getColorTexture(), 0);
        drawRecords(RECORDS, draw -> draw.kind == Kind.BODY || draw.kind == Kind.OTHER && visuals.stylesArmor(),
                visuals, SelfMaterial.GLASS_MASK, Pass.GLASS, visuals.opacity(), partialTick,
                glass.getColorTextureView(), glass.getDepthTextureView());
        ScreenPipelines.write(encoder, refractionParameters,
                visuals.refractionParameters(SCREEN, main.width, main.height), 4);
        ScreenPipelines.draw(encoder, "Recte self refraction", main.getColorTextureView(), REFRACTION,
                ScreenShader.SELF_REFRACTION, refractionParameters, sceneColorView, glass.getColorTextureView(),
                main.getDepthTextureView(), glass.getDepthTextureView());
    }

    /** The body's glow and the comets' into a mask with the scene's depth, blurred and added onto the frame. */
    private static void drawBloom(SelfVisuals visuals) {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        resize(main);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        bloom.copyDepthFrom(main);
        encoder.clearColorTexture(bloom.getColorTexture(), 0);
        if (bloomed) {
            float partialTick = Minecraft.getInstance().gameRenderer.getMainCamera().getPartialTickTime();
            drawRecords(RECORDS, SelfVisualsRenderer::styled, visuals, visuals.bloomMaterial(), Pass.BLOOM,
                    visuals.bloomAlpha(), partialTick, bloom.getColorTextureView(), bloom.getDepthTextureView());
        }
        if (visuals.cometBloom() && COMET_QUADS.vertexCount() > 0) {
            drawComets(bloom.getColorTextureView(), bloom.getDepthTextureView());
        }
        blur(encoder, bloom.getColorTextureView());
        ScreenPipelines.write(encoder, bloomParameters, SelfVisuals.bloomParameters(SCREEN), 4);
        ScreenPipelines.draw(encoder, "Recte self glow", main.getColorTextureView(), BLOOM, ScreenShader.SELF_BLOOM,
                bloomParameters, pong.getColorTextureView());
    }

    /** One Gaussian pass across and one down, at half resolution, into {@link #pong}. */
    private static void blur(CommandEncoder encoder, GpuTextureView source) {
        ScreenPipelines.write(encoder, blurParameters,
                SelfVisuals.blurParameters(SCREEN, true, ping.width, ping.height), 4);
        ScreenPipelines.draw(encoder, "Recte self blur", ping.getColorTextureView(), BLUR, ScreenShader.SELF_BLUR,
                blurParameters, source);
        ScreenPipelines.write(encoder, blurParameters,
                SelfVisuals.blurParameters(SCREEN, false, pong.width, pong.height), 4);
        ScreenPipelines.draw(encoder, "Recte self blur", pong.getColorTextureView(), BLUR, ScreenShader.SELF_BLUR,
                blurParameters, ping.getColorTextureView());
    }

    /** The draws that take the material: the body, a styled cape, and armor and items as the settings say. */
    private static boolean styled(Draw draw) {
        return draw.kind == Kind.BODY || draw.kind == Kind.CAPE
                || draw.kind == Kind.OTHER && frame.stylesArmor() || draw.kind == Kind.ITEM && frame.stylesHeldItems();
    }

    /** Held-back armor glints, with vanilla's glint render type, over the styled armor. */
    private static void drawGlints() {
        for (Draw draw : RECORDS) {
            if (draw.kind == Kind.GLINT) {
                BufferBuilder builder = new BufferBuilder(BYTES, draw.renderType.mode(), draw.renderType.format());
                draw.emit(builder);
                MeshData mesh = builder.build();
                if (mesh != null) {
                    draw.renderType.draw(mesh);
                }
            }
        }
    }

    /** Draws each kept record with the material's pipeline for the pass into the target, one draw per record. */
    private static void drawRecords(List<Draw> records, Predicate<Draw> keep, SelfVisuals visuals,
                                    SelfMaterial material, Pass pass, float k, float partialTick, GpuTextureView color,
                                    GpuTextureView depth) {
        RenderPipeline pipeline = pipeline(material, pass);
        if (pipeline == null) {
            return;
        }
        visuals.materialParameters(PARAMETERS, material, k, partialTick);
        for (Draw draw : records) {
            if (draw.kind == Kind.GLINT || !keep.test(draw)) {
                continue;
            }
            BufferBuilder builder = new BufferBuilder(BYTES, VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
            draw.emit(new SelfVertices(builder, material, PARAMETERS, draw.originX, draw.originY));
            MeshData mesh = builder.build();
            if (mesh != null) {
                submit(mesh, pipeline, draw.texture, color, depth, pass == Pass.BODY || pass == Pass.BLOOM);
            }
        }
    }

    private static void submit(MeshData mesh, RenderPipeline pipeline, RenderSetup.TextureAndSampler texture,
                               GpuTextureView color, GpuTextureView depth, boolean sorted) {
        try (MeshData drawn = mesh) {
            if (sorted) {
                drawn.sortQuads(SORT_BYTES, VertexSorting.DISTANCE_TO_ORIGIN);
            }
            VertexFormat format = pipeline.getVertexFormat();
            GpuBuffer vertices = format.uploadImmediateVertexBuffer(drawn.vertexBuffer());
            int indexCount = drawn.drawState().indexCount();
            GpuBuffer indices;
            VertexFormat.IndexType indexType;
            if (drawn.indexBuffer() == null) {
                RenderSystem.AutoStorageIndexBuffer sequential = RenderSystem.getSequentialBuffer(drawn.drawState().mode());
                indices = sequential.getBuffer(indexCount);
                indexType = sequential.type();
            } else {
                indices = format.uploadImmediateIndexBuffer(drawn.indexBuffer());
                indexType = drawn.drawState().indexType();
            }
            GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(
                    RenderSystem.getModelViewMatrix(), new Vector4f(1, 1, 1, 1), new Vector3f(), new Matrix4f());
            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                    () -> "Recte self visuals", color, OptionalInt.empty(), depth, OptionalDouble.empty())) {
                pass.setPipeline(pipeline);
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", transforms);
                pass.bindTexture("Sampler0", texture.textureView(), texture.sampler());
                pass.setVertexBuffer(0, vertices);
                pass.setIndexBuffer(indices, indexType);
                pass.drawIndexed(0, 0, indexCount, 1);
            }
        }
    }

    /** The frame's comets, relative to the camera, additive and depth-tested without depth writes. */
    private static void drawComets(GpuTextureView color, GpuTextureView depth) {
        if (!RenderSystem.getDevice().precompilePipeline(COMETS, SelfVisualsRenderer::source).isValid()) {
            return;
        }
        loadSprites();
        BufferBuilder builder = new BufferBuilder(BYTES, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        float[] v = COMET_QUADS.vertices();
        for (int i = 0; i < COMET_QUADS.vertexCount(); i++) {
            builder.addVertex(v[i * 5], v[i * 5 + 1], v[i * 5 + 2]).setUv(v[i * 5 + 3], v[i * 5 + 4])
                    .setColor(COMET_QUADS.color(i));
        }
        MeshData mesh = builder.build();
        if (mesh != null) {
            AbstractTexture sprites = Minecraft.getInstance().getTextureManager().getTexture(COMET_SPRITES);
            submit(mesh, COMETS, new RenderSetup.TextureAndSampler(sprites.getTextureView(), sprites.getSampler()),
                    color, depth, false);
        }
    }

    private static void loadSprites() {
        if (spritesLoaded) {
            return;
        }
        spritesLoaded = true;
        int[] pixels = CometSprites.pixels();
        NativeImage image = new NativeImage(CometSprites.WIDTH, CometSprites.HEIGHT, false);
        for (int i = 0; i < pixels.length; i++) {
            image.setPixel(i % CometSprites.WIDTH, i / CometSprites.WIDTH, pixels[i]);
        }
        Minecraft.getInstance().getTextureManager().register(COMET_SPRITES,
                new DynamicTexture(() -> "Recte self comets", image) {
                    {
                        sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
                    }
                });
    }

    /** As the first-person hands start. */
    public static void beginHands() {
        HAND_RECORDS.clear();
        hands = null;
        SelfVisuals visuals = SelfVisuals.enabled();
        if (visuals != null && (visuals.stylesArms() || visuals.stylesHeldItems())
                && pipeline(visuals.material(), Pass.BODY) != null) {
            hands = visuals;
        }
    }

    public static void endHands() {
        hands = null;
        HAND_RECORDS.clear();
    }

    /** Whether a first-person arm is recorded for the material instead of drawn as it is. */
    public static boolean recordsArm(ModelPart arm, PoseStack poseStack, RenderType renderType, int light) {
        RenderSetup.TextureAndSampler skin = hands == null || !hands.stylesArms() ? null : texture(renderType);
        if (skin == null) {
            return false;
        }
        Matrix4f pose = poseStack.last().pose();
        HAND_RECORDS.add(new PartDraw(Kind.BODY, arm, poseStack.last().copy(), skin, light, pose.m30(), pose.m31()));
        return true;
    }

    /** The collector a first-person item is submitted to: with Affect Held Items, one that records its quads. */
    public static SubmitNodeCollector handCollector(SubmitNodeCollector vanilla) {
        if (hands == null || !hands.stylesHeldItems()) {
            return vanilla;
        }
        return (SubmitNodeCollector) recorder(SubmitNodeCollector.class,
                new Recorder(vanilla, HAND_RECORDS, true, 0, 0));
    }

    /** Before the hand pass draws what was submitted, under the hands' projection. */
    public static void drawHands() {
        if (hands == null || HAND_RECORDS.isEmpty()) {
            return;
        }
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        float partialTick = Minecraft.getInstance().gameRenderer.getMainCamera().getPartialTickTime();
        drawRecords(HAND_RECORDS, draw -> true, hands, hands.material(), Pass.BODY, hands.opacity(), partialTick,
                main.getColorTextureView(), main.getDepthTextureView());
        HAND_RECORDS.clear();
    }

    /** Whether everything the frame needs builds, reported to the module. */
    private static boolean ready(SelfVisuals visuals) {
        boolean built = (visuals.material() == null || pipeline(visuals.material(), Pass.BODY) != null)
                && pipeline(SelfMaterial.SILHOUETTE, Pass.MASK) != null && pipeline(SelfMaterial.GLASS_MASK, Pass.GLASS) != null
                && (visuals.bloomMaterial() == null || pipeline(visuals.bloomMaterial(), Pass.BLOOM) != null);
        for (RenderPipeline pass : new RenderPipeline[] {HALO, BLUR, REFRACTION, BLOOM}) {
            built &= ScreenPipelines.compiled(pass);
        }
        visuals.unavailable(built ? "" : SHADER_FAILED);
        return built;
    }

    /** The material's pipeline for a pass, or null if it did not build (the device logs why). */
    private static RenderPipeline pipeline(SelfMaterial material, Pass pass) {
        RenderPipeline pipeline = PIPELINES[material.ordinal()][pass.ordinal()];
        if (pipeline == null) {
            String name = material.name().toLowerCase(Locale.ROOT);
            RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID,
                            "pipeline/selfvisuals_" + name + "_" + pass.name().toLowerCase(Locale.ROOT)))
                    .withVertexShader(Identifier.fromNamespaceAndPath(Recte.MOD_ID, SHADERS + name))
                    .withFragmentShader(Identifier.fromNamespaceAndPath(Recte.MOD_ID, SHADERS + name))
                    .withSampler("Sampler0")
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(pass != Pass.MASK && material != SelfMaterial.GLASS_GLOW)
                    .withCull(pass != Pass.MASK)
                    .withVertexFormat(DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS);
            if (pass == Pass.GLASS) {
                builder.withoutBlend();
            } else {
                builder.withBlend(BlendFunction.TRANSLUCENT);
            }
            pipeline = builder.build();
            PIPELINES[material.ordinal()][pass.ordinal()] = pipeline;
        }
        return RenderSystem.getDevice().precompilePipeline(pipeline, SelfVisualsRenderer::source).isValid()
                ? pipeline : null;
    }

    private static String source(Identifier id, ShaderType type) {
        String path = id.getPath();
        if (!id.getNamespace().equals(Recte.MOD_ID) || !path.startsWith(SHADERS)) {
            return Minecraft.getInstance().getShaderManager().getShader(id, type);
        }
        SelfMaterial material = SelfMaterial.valueOf(path.substring(SHADERS.length()).toUpperCase(Locale.ROOT));
        return type == ShaderType.VERTEX ? material.vertex(true) : material.fragment(true);
    }

    /** Matches the masks to the frame's size. */
    private static void resize(RenderTarget main) {
        if (mask == null) {
            mask = new TextureTarget("Recte self mask", main.width, main.height, true);
            glass = new TextureTarget("Recte self glass", main.width, main.height, true);
            bloom = new TextureTarget("Recte self glow", main.width, main.height, true);
            ping = new TextureTarget("Recte self blur", Math.max(1, main.width / 2), Math.max(1, main.height / 2),
                    false);
            pong = new TextureTarget("Recte self blur", Math.max(1, main.width / 2), Math.max(1, main.height / 2),
                    false);
            haloParameters = ScreenPipelines.parameterBuffer("Recte self outline parameters",
                    ScreenShader.Parameters.SELF_HALO);
            blurParameters = ScreenPipelines.parameterBuffer("Recte self blur parameters",
                    ScreenShader.Parameters.SELF_BLUR);
            refractionParameters = ScreenPipelines.parameterBuffer("Recte self refraction parameters",
                    ScreenShader.Parameters.SELF_REFRACTION);
            bloomParameters = ScreenPipelines.parameterBuffer("Recte self glow parameters",
                    ScreenShader.Parameters.SELF_BLOOM);
        } else if (mask.width != main.width || mask.height != main.height) {
            mask.resize(main.width, main.height);
            glass.resize(main.width, main.height);
            bloom.resize(main.width, main.height);
            ping.resize(Math.max(1, main.width / 2), Math.max(1, main.height / 2));
            pong.resize(Math.max(1, main.width / 2), Math.max(1, main.height / 2));
        }
        if (sceneColor == null || sceneColor.getWidth(0) != main.width || sceneColor.getHeight(0) != main.height) {
            if (sceneColor != null) {
                sceneColorView.close();
                sceneColor.close();
            }
            sceneColor = RenderSystem.getDevice().createTexture(() -> "Recte self scene",
                    GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST, TextureFormat.RGBA8, main.width,
                    main.height, 1, 1);
            sceneColorView = RenderSystem.getDevice().createTextureView(sceneColor);
        }
    }

    /** The texture a vanilla render type draws with, which the material samples in its place. */
    private static RenderSetup.TextureAndSampler texture(RenderType renderType) {
        return ((RenderTypeAccessor) renderType).recte$chams$state().getTextures().get("Sampler0");
    }

    private static Object recorder(Class<?> type, InvocationHandler handler) {
        return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, handler);
    }

    private static int channel(float value) {
        return Math.max(0, Math.min(255, Math.round(value * 255)));
    }

    /**
     * Records what the player submits. Third person: the body (held back when the material replaces it), a styled
     * cape (held back), the other models (held back, with their glints, when armor is styled) and held items
     * (drawn as they are too). First person: only held items, held back. Everything else goes on to vanilla.
     */
    private static final class Recorder implements InvocationHandler {
        private final Object vanilla;
        private final List<Draw> records;
        private final boolean hands;
        private final float originX;
        private final float originY;

        Recorder(Object vanilla, List<Draw> records, boolean hands, float originX, float originY) {
            this.vanilla = vanilla;
            this.records = records;
            this.hands = hands;
            this.originX = originX;
            this.originY = originY;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            if (method.isDefault()) {
                return InvocationHandler.invokeDefault(proxy, method, args);
            }
            switch (method.getName()) {
                case "order":
                    Object ordered = forward(method, args);
                    return recorder(OrderedSubmitNodeCollector.class,
                            new Recorder(ordered, records, hands, originX, originY));
                case "submitModel":
                    if (!hands && args.length == 10 && model(args)) {
                        return null;
                    }
                    break;
                case "submitItem":
                    RenderSetup.TextureAndSampler texture = args.length == 9 ? texture((RenderType) args[7]) : null;
                    if (texture != null) {
                        PoseStack poseStack = (PoseStack) args[0];
                        Matrix4f pose = poseStack.last().pose();
                        @SuppressWarnings("unchecked")
                        List<BakedQuad> quads = (List<BakedQuad>) args[6];
                        records.add(new ItemDraw(poseStack.last().copy(), texture, (Integer) args[2],
                                (Integer) args[3], ((int[]) args[5]).clone(), quads, hands ? pose.m30() : originX,
                                hands ? pose.m31() : originY));
                        if (hands) {
                            return null;
                        }
                    }
                    break;
                default:
                    break;
            }
            return forward(method, args);
        }

        /**
         * Records a model; true if vanilla's draw is held back. Arguments: model, state, pose stack, render type,
         * light, overlay, tint, sprite, outline color, crumbling.
         */
        @SuppressWarnings("unchecked")
        private boolean model(Object[] args) {
            Model<Object> model = (Model<Object>) args[0];
            RenderType renderType = (RenderType) args[3];
            PoseStack.Pose pose = ((PoseStack) args[2]).last().copy();
            Kind kind = args[0] instanceof PlayerCapeModel ? Kind.CAPE : args[0] instanceof PlayerModel ? Kind.BODY
                    : renderType.pipeline() == RenderPipelines.GLINT ? Kind.GLINT : Kind.OTHER;
            if (kind == Kind.CAPE && !frame.stylesCape()) {
                return false;
            }
            if (kind == Kind.GLINT && !frame.stylesArmor()) {
                return false;
            }
            RenderSetup.TextureAndSampler texture = kind == Kind.GLINT ? null : texture(renderType);
            if (texture == null && kind != Kind.GLINT) {
                return false;
            }
            records.add(new ModelDraw(kind, model, args[1], pose, texture, renderType, (Integer) args[4],
                    (Integer) args[5], (Integer) args[6], (TextureAtlasSprite) args[7], originX, originY));
            switch (kind) {
                case BODY:
                    return frame.rendersModel();
                case OTHER:
                case GLINT:
                    return frame.stylesArmor();
                default:
                    return true;
            }
        }

        private Object forward(Method method, Object[] args) throws Throwable {
            try {
                return method.invoke(vanilla, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        }
    }

    /** One of the player's models as it was submitted, replayed into each pass that draws it. */
    private abstract static class Draw {
        final Kind kind;
        final PoseStack.Pose pose;
        final RenderSetup.TextureAndSampler texture;
        final int light;
        final int overlay;
        /** Where the rainbow's height starts, relative to the camera: the feet, or the hand's own origin. */
        final float originX;
        final float originY;
        /** For a glint, the vanilla render type it draws with again. */
        RenderType renderType;

        Draw(Kind kind, PoseStack.Pose pose, RenderSetup.TextureAndSampler texture, int light, int overlay,
             float originX, float originY) {
            this.kind = kind;
            this.pose = pose;
            this.texture = texture;
            this.light = light;
            this.overlay = overlay;
            this.originX = originX;
            this.originY = originY;
        }

        abstract void emit(VertexConsumer consumer);

        PoseStack poseStack() {
            PoseStack poseStack = new PoseStack();
            poseStack.last().set(pose);
            return poseStack;
        }
    }

    private static final class ModelDraw extends Draw {
        private final Model<Object> model;
        private final Object state;
        private final int tint;
        private final TextureAtlasSprite sprite;

        ModelDraw(Kind kind, Model<Object> model, Object state, PoseStack.Pose pose,
                  RenderSetup.TextureAndSampler texture, RenderType renderType, int light, int overlay, int tint,
                  TextureAtlasSprite sprite, float originX, float originY) {
            super(kind, pose, texture, light, overlay, originX, originY);
            this.model = model;
            this.state = state;
            this.tint = tint;
            this.sprite = sprite;
            this.renderType = renderType;
        }

        /** As vanilla's model feature draws it: posed for the state, through the sprite's UVs if it has one. */
        @Override
        void emit(VertexConsumer consumer) {
            model.setupAnim(state);
            model.renderToBuffer(poseStack(), sprite == null ? consumer : sprite.wrap(consumer), light, overlay, tint);
        }
    }

    private static final class PartDraw extends Draw {
        private final ModelPart part;

        PartDraw(Kind kind, ModelPart part, PoseStack.Pose pose, RenderSetup.TextureAndSampler texture, int light,
                 float originX, float originY) {
            super(kind, pose, texture, light, OverlayTexture.NO_OVERLAY, originX, originY);
            this.part = part;
        }

        @Override
        void emit(VertexConsumer consumer) {
            part.render(poseStack(), consumer, light, overlay);
        }
    }

    private static final class ItemDraw extends Draw {
        private final int[] tints;
        private final List<BakedQuad> quads;

        ItemDraw(PoseStack.Pose pose, RenderSetup.TextureAndSampler texture, int light, int overlay, int[] tints,
                 List<BakedQuad> quads, float originX, float originY) {
            super(Kind.ITEM, pose, texture, light, overlay, originX, originY);
            this.tints = tints;
            this.quads = quads;
        }

        /** As vanilla's item renderer draws the quads, each tinted by its layer's color. */
        @Override
        void emit(VertexConsumer consumer) {
            for (BakedQuad quad : quads) {
                int argb = quad.isTinted() && quad.tintIndex() < tints.length ? tints[quad.tintIndex()] : -1;
                consumer.putBulkData(pose, quad, (argb >> 16 & 0xFF) / 255f, (argb >> 8 & 0xFF) / 255f,
                        (argb & 0xFF) / 255f, (argb >>> 24) / 255f, light, overlay);
            }
        }
    }

    /**
     * Model vertices for the material's core dialect, as the reference client packs them: the material color and
     * pass alpha in the color, the secondary color and shading (chams) or the sky color (glass) in UV1, and in UV2
     * the hue (the rainbow's position, the pattern phase or the flow phase, in 4096ths) with the pattern scale in
     * 256ths or the glass's face corner.
     */
    private static final class SelfVertices implements VertexConsumer {
        private final VertexConsumer out;
        private final SelfMaterial material;
        private final int color;
        private final int accent;
        private final float alpha;
        private final int uv1High;
        private final int uv1Low;
        private final int pattern;
        private final float phase;
        private final float cycles;
        private final boolean horizontal;
        private final float originX;
        private final float originY;
        private float lastX;
        private float lastY;
        private int vertex = -1;

        SelfVertices(VertexConsumer out, SelfMaterial material, float[] parameters, float originX, float originY) {
            this.out = out;
            this.material = material;
            int r = (int) (parameters[0] * 255);
            int g = (int) (parameters[1] * 255);
            int b = (int) (parameters[2] * 255);
            alpha = parameters[3];
            color = (int) (Math.max(0, Math.min(1, alpha)) * 255) << 24 | r << 16 | g << 8 | b;
            accent = 0xFF000000 | r << 16 | g << 8 | b;
            if (material.isGlass()) {
                int fogR = (int) (parameters[12] * 255);
                uv1High = fogR << 8 | (int) (parameters[13] * 255);
                uv1Low = (int) (parameters[14] * 255);
            } else if (material.isChams()) {
                uv1High = (int) (parameters[4] * 255) << 8 | (int) (parameters[5] * 255);
                uv1Low = (int) (parameters[6] * 255) | Math.round(parameters[7] * 255) << 8;
            } else {
                uv1High = -1;
                uv1Low = -1;
            }
            pattern = Math.round(parameters[11] * 256);
            phase = parameters[8];
            cycles = parameters[9];
            horizontal = parameters[10] > 0.5f;
            this.originX = originX;
            this.originY = originY;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            lastX = x;
            lastY = y;
            vertex++;
            out.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return setColor(alpha << 24 | red << 16 | green << 8 | blue);
        }

        @Override
        public VertexConsumer setColor(int argb) {
            int hue = 0;
            if (material == SelfMaterial.RAINBOW) {
                float height = horizontal ? lastX - originX : lastY - originY;
                hue = (int) Math.max(-32768, Math.min(32767, Math.round((height * cycles + phase) * 4096)));
            } else if (material.isGlass() || material.isChams()) {
                hue = (int) (phase * 4096);
            }
            int corner = vertex & 3;
            out.setUv2(hue, material.isGlass() ? corner == 2 ? 3 : corner == 3 ? 2 : corner
                    : material.isChams() ? pattern : 0);
            if (material.tintsVertexColor()) {
                int lerped = Colors.lerp(argb, accent, 0.85);
                out.setColor(Colors.multiplyAlpha(lerped, alpha));
            } else {
                out.setColor(color);
            }
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            out.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            out.setUv1(uv1High < 0 ? u : uv1High, uv1Low < 0 ? v : uv1Low);
            return this;
        }

        /** UV2 carries the material's values instead of the light, written with the color. */
        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            out.setNormal(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            return this;
        }
    }
}
