package cc.recte.fabric.chams;

import cc.recte.Recte;
import cc.recte.module.impl.chams.ScreenShader;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Locale;
import java.util.OptionalInt;

/**
 * Pipelines for the {@link ScreenShader} passes: vanilla's full-screen triangle and the shared fragment shaders,
 * whose sources come from {@code assets/recte/chams/shaders/} rather than the shader manager.
 */
final class ScreenPipelines {
    private static final String SHADER_PATH = "chams/";
    private static final ByteBuffer UPLOAD = ByteBuffer.allocateDirect(256).order(ByteOrder.nativeOrder());
    /** The bloom: its blur replaces each target, and the blurred glow is added onto the frame. */
    static final RenderPipeline BLOOM_BLUR = create(ScreenShader.BLOOM_BLUR, null, "");
    static final RenderPipeline BLOOM = create(ScreenShader.BLOOM, BlendFunction.ADDITIVE, "");

    private ScreenPipelines() {
    }

    /** A pipeline drawing the shader over its target, blended with {@code blend}, or replacing it when null. */
    static RenderPipeline create(ScreenShader shader, BlendFunction blend, String variant) {
        String name = shader.name().toLowerCase(Locale.ROOT);
        RenderPipeline.Builder builder = RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "pipeline/chams_" + name + variant))
                .withVertexShader("core/screenquad")
                .withFragmentShader(Identifier.fromNamespaceAndPath(Recte.MOD_ID, SHADER_PATH + name))
                .withDepthWrite(false)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withCull(false)
                .withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES);
        if (blend != null) {
            builder.withBlend(blend);
        }
        for (String sampler : shader.samplers()) {
            builder.withSampler(sampler);
        }
        if (shader.parameters() != null) {
            builder.withUniform(shader.parameters().blockName, UniformType.UNIFORM_BUFFER);
        }
        return builder.build();
    }

    /** The device logs build errors; a pipeline that failed stays failed until resources reload. */
    static boolean compiled(RenderPipeline pipeline) {
        return RenderSystem.getDevice().precompilePipeline(pipeline, ScreenPipelines::source).isValid();
    }

    private static String source(Identifier id, ShaderType type) {
        if (id.getNamespace().equals(Recte.MOD_ID) && id.getPath().startsWith(SHADER_PATH)) {
            String name = id.getPath().substring(SHADER_PATH.length()).toUpperCase(Locale.ROOT);
            return ScreenShader.valueOf(name).source(true);
        }
        return Minecraft.getInstance().getShaderManager().getShader(id, type);
    }

    /** A uniform buffer for one parameter block, rewritten before each pass that reads it. */
    static GpuBuffer parameterBuffer(String label, ScreenShader.Parameters parameters) {
        return RenderSystem.getDevice().createBuffer(() -> label, GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                parameters.floatCount() * 4L);
    }

    static void write(CommandEncoder encoder, GpuBuffer buffer, float[] values, int count) {
        UPLOAD.clear();
        Std140Builder builder = Std140Builder.intoBuffer(UPLOAD);
        for (int i = 0; i < count; i += 4) {
            builder.putVec4(values[i], values[i + 1], values[i + 2], values[i + 3]);
        }
        encoder.writeToBuffer(buffer.slice(), builder.get());
    }

    /** Draws the full-screen triangle into {@code target} with the textures bound to the shader's samplers in order. */
    static void draw(CommandEncoder encoder, String label, GpuTextureView target, RenderPipeline pipeline,
                     ScreenShader shader, GpuBuffer parameters, GpuTextureView... textures) {
        try (RenderPass pass = encoder.createRenderPass(() -> label, target, OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            if (parameters != null) {
                pass.setUniform(shader.parameters().blockName, parameters);
            }
            for (int i = 0; i < textures.length; i++) {
                String sampler = shader.samplers().get(i);
                FilterMode filter = sampler.endsWith("Depth") ? FilterMode.NEAREST : FilterMode.LINEAR;
                pass.bindTexture(sampler, textures[i], RenderSystem.getSamplerCache().getClampToEdge(filter));
            }
            pass.draw(0, 3);
        }
    }
}
