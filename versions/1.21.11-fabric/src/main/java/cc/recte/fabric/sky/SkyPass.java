package cc.recte.fabric.sky;

import cc.recte.Recte;
import cc.recte.module.impl.Sky;
import cc.recte.module.impl.sky.SkyLayout;
import cc.recte.module.impl.sky.SkyShaders;
import cc.recte.module.impl.sky.SkyStyle;
import cc.recte.module.impl.sky.SkySupport;
import cc.recte.module.impl.sky.SkyTexture;
import cc.recte.module.impl.world.EnabledModules;
import cc.recte.platform.Services;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.ShaderSource;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.material.FogType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.EnumMap;
import java.util.Map;
import java.util.OptionalInt;

/**
 * Draws the Sky module's sky in place of the vanilla sky disc or End sky, and answers the other sky hooks. World
 * styles draw the sky cube with the sky's own transforms; shader styles one screen-covering triangle that rebuilds
 * view rays from the camera, blended over the cleared target.
 */
public final class SkyPass {
    private static final float[] PALETTE = new float[SkyLayout.MAX_FLOATS];
    private static final Map<SkyStyle, RenderPipeline> PIPELINES = new EnumMap<>(SkyStyle.class);
    private static GpuBuffer cube;
    private static GpuBuffer triangle;
    private static MappableRingBuffer uniforms;
    private static boolean shaderDrawn;
    private static float fov = 70;

    private SkyPass() {
    }

    /** Once per frame, before the level renders. */
    public static void beginFrame() {
        shaderDrawn = false;
        Sky sky = EnabledModules.get(Sky.class);
        if (sky != null) {
            sky.beginFrame(System.nanoTime(), Minecraft.getInstance().isPaused());
        }
    }

    /** The frame's field of view in degrees, including sprint and potion changes. */
    public static void captureFov(float degrees) {
        fov = degrees;
    }

    /**
     * The enabled Sky module while its sky applies: an overworld or End sky, the camera not in a fluid, the style
     * loads and nothing like a shader pack is in the way. Null otherwise.
     */
    public static Sky active() {
        Sky sky = EnabledModules.get(Sky.class);
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (sky == null || level == null || !sky.canDraw()
                || Services.get(SkySupport.class).unavailableReason() != null) {
            return null;
        }
        DimensionType.Skybox skybox = level.dimensionType().skybox();
        if (skybox != DimensionType.Skybox.OVERWORLD && skybox != DimensionType.Skybox.END) {
            return null;
        }
        return minecraft.gameRenderer.getMainCamera().getFluidInCamera() == FogType.NONE ? sky : null;
    }

    /** {@link #active()} while a world style is selected, the reference's CustomSky. */
    public static Sky activeWorld() {
        Sky sky = active();
        return sky != null && sky.style().isWorld() ? sky : null;
    }

    /** Whether a shader style drew this frame, after which vanilla's celestials and clouds stay hidden. */
    public static boolean shaderDrawn() {
        return shaderDrawn;
    }

    /** Draws the sky over the cleared main target; false leaves the vanilla sky to draw. */
    public static boolean draw() {
        Sky sky = active();
        if (sky == null) {
            return false;
        }
        SkyStyle style = sky.style();
        RenderPipeline pipeline = PIPELINES.computeIfAbsent(style, SkyPass::pipeline);
        if (!compiles(sky, style, pipeline)) {
            return false;
        }
        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget target = minecraft.getMainRenderTarget();
        Camera camera = minecraft.gameRenderer.getMainCamera();
        sky.palette(PALETTE, target.width, target.height, (float) Math.toRadians(camera.yRot()),
                (float) Math.toRadians(camera.xRot()), fov);
        if (uniforms == null) {
            uniforms = new MappableRingBuffer(() -> "Recte sky palette", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE,
                    SkyLayout.MAX_FLOATS * 4);
        }
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        try (GpuBuffer.MappedView mapped = encoder.mapBuffer(uniforms.currentBuffer(), false, true)) {
            Std140Builder block = Std140Builder.intoBuffer(mapped.data());
            for (int i = 0; i < style.layout().floats(); i += 4) {
                block.putVec4(PALETTE[i], PALETTE[i + 1], PALETTE[i + 2], PALETTE[i + 3]);
            }
        }
        GpuBufferSlice transforms = style.isWorld() ? RenderSystem.getDynamicUniforms().writeTransform(
                RenderSystem.getModelViewMatrix(), new Vector4f(1, 1, 1, 1), new Vector3f(), new Matrix4f()) : null;
        // Loading a texture or a buffer the first time issues commands, which an open render pass forbids.
        GpuBuffer vertices = style.isWorld() ? cube() : triangle();
        SkyTexture texture = style.texture();
        GpuTextureView textureView = texture == null ? null : minecraft.getTextureManager()
                .getTexture(Identifier.fromNamespaceAndPath(Recte.MOD_ID, texture.path())).getTextureView();
        try (RenderPass pass = encoder.createRenderPass(() -> "Recte sky", target.getColorTextureView(),
                OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            if (transforms != null) {
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", transforms);
            }
            pass.setUniform("SkyPalette", uniforms.currentBuffer());
            if (texture != null) {
                GpuSampler sampler = texture.repeats() ? RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR)
                        : RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
                pass.bindTexture(texture.sampler(), textureView, sampler);
            }
            pass.setVertexBuffer(0, vertices);
            pass.draw(0, style.isWorld() ? 36 : 3);
        }
        uniforms.rotate();
        if (!style.isWorld()) {
            shaderDrawn = true;
        }
        return true;
    }

    /** Compiles the style's pipeline unless the device has it, and stops the style if that fails. */
    private static boolean compiles(Sky sky, SkyStyle style, RenderPipeline pipeline) {
        ShaderSource source = (id, type) -> {
            try {
                return type == ShaderType.VERTEX ? SkyShaders.vertex(style, SkyShaders.Dialect.CORE)
                        : SkyShaders.fragment(style, SkyShaders.Dialect.CORE);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        };
        try {
            if (RenderSystem.getDevice().precompilePipeline(pipeline, source).isValid()) {
                return true;
            }
            sky.markFailed(style, "its shaders did not compile; the log above has the driver's message");
        } catch (UncheckedIOException e) {
            sky.markFailed(style, e.getCause().toString());
        }
        return false;
    }

    private static RenderPipeline pipeline(SkyStyle style) {
        String program = style.program();
        RenderPipeline.Builder builder = style.isWorld() ? RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                : RenderPipeline.builder();
        builder.withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "pipeline/sky/" + program))
                .withVertexShader(Identifier.fromNamespaceAndPath(Recte.MOD_ID,
                        style.isWorld() ? "sky/world/dome" : "sky/shader/fullscreen"))
                .withFragmentShader(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "sky/" + program))
                .withUniform("SkyPalette", UniformType.UNIFORM_BUFFER)
                .withVertexFormat(DefaultVertexFormat.POSITION, VertexFormat.Mode.TRIANGLES)
                .withDepthWrite(false)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withCull(false);
        if (style.texture() != null) {
            builder.withSampler(style.texture().sampler());
        }
        if (!style.isWorld()) {
            builder.withBlend(BlendFunction.TRANSLUCENT);
        }
        return builder.build();
    }

    private static GpuBuffer cube() {
        if (cube == null) {
            cube = vertices("Recte sky cube", SkyShaders.CUBE);
        }
        return cube;
    }

    private static GpuBuffer triangle() {
        if (triangle == null) {
            triangle = vertices("Recte sky triangle", SkyShaders.SCREEN_TRIANGLE);
        }
        return triangle;
    }

    private static GpuBuffer vertices(String label, float[] positions) {
        ByteBuffer data = ByteBuffer.allocateDirect(positions.length * Float.BYTES).order(ByteOrder.nativeOrder());
        for (float position : positions) {
            data.putFloat(position);
        }
        data.flip();
        return RenderSystem.getDevice().createBuffer(() -> label, GpuBuffer.USAGE_VERTEX, data);
    }

    /** Releases the GPU buffers with the vanilla sky renderer they draw in place of. */
    public static void close() {
        if (cube != null) {
            cube.close();
            cube = null;
        }
        if (triangle != null) {
            triangle.close();
            triangle = null;
        }
        if (uniforms != null) {
            uniforms.close();
            uniforms = null;
        }
    }
}
