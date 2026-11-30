package cc.recte.fabric.platform;

import cc.recte.Recte;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.ShaderSource;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.apache.commons.io.IOUtils;

/**
 * The signed-distance quad behind rounded rectangles, outlines, circles and blurred regions; see
 * {@code shaders/core/rounded}.
 */
final class RoundedPipeline {
    private static final Identifier SHADER = Identifier.fromNamespaceAndPath(Recte.MOD_ID, "core/rounded");
    // UV0 is the position from the shape's center, Position.z the quad's margin, UV1 radius and thickness.
    private static final VertexFormat FORMAT = VertexFormat.builder()
            .add("Position", VertexFormatElement.POSITION)
            .add("UV0", VertexFormatElement.UV0)
            .add("Color", VertexFormatElement.COLOR)
            .add("UV1", VertexFormatElement.UV1)
            .build();
    static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "pipeline/rounded"))
            .withVertexShader(SHADER)
            .withFragmentShader(SHADER)
            .withVertexFormat(FORMAT, VertexFormat.Mode.QUADS)
            .build();
    /** The same shapes filled from the framebuffer copy in Sampler0, pixel for pixel, instead of a color. */
    static final RenderPipeline BLURRED = RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "pipeline/rounded_blurred"))
            .withVertexShader(SHADER)
            .withFragmentShader(SHADER)
            .withShaderDefine("BLURRED")
            .withSampler("Sampler0")
            .withVertexFormat(FORMAT, VertexFormat.Mode.QUADS)
            .build();
    // The game compiles pipelines from the shader manager, which stays empty until the first resource load has
    // finished, so the loading screen would get nothing. The resource manager has the files from the start.
    private static final ShaderSource SOURCE = (id, type) -> {
        Identifier file = type.idConverter().idToFile(id);
        try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(file)) {
            return IOUtils.toString(reader);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read shader " + file, e);
        }
    };

    private RoundedPipeline() {
    }

    /** Compiles the pipelines unless they already are: the first time, and again after a resource reload. */
    static void compile() {
        RenderSystem.getDevice().precompilePipeline(PIPELINE, SOURCE);
        RenderSystem.getDevice().precompilePipeline(BLURRED, SOURCE);
    }
}
