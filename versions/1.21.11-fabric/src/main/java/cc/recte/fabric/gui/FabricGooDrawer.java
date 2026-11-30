package cc.recte.fabric.gui;

import cc.recte.Recte;
import cc.recte.fabric.platform.GuiGraphicsRenderer;
import cc.recte.gui.menu.Goo;
import cc.recte.gui.menu.GooDrawer;
import cc.recte.gui.menu.GooField;
import cc.recte.gui.menu.GooShaders;
import cc.recte.platform.Renderer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2fc;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The menu labels' goo on 1.21.11: a pipeline of its own over vanilla's textured GUI snippet, one element per
 * label submitted between the GUI renderer's batches, and one texture per label field.
 */
public final class FabricGooDrawer implements GooDrawer {
    private static final int CACHED_FIELDS = 24;
    private static final Identifier SHADER = Identifier.fromNamespaceAndPath(Recte.MOD_ID, "core/goo");
    private static final VertexFormat FORMAT = VertexFormat.builder()
            .add("Position", VertexFormatElement.POSITION)
            .add("UV0", VertexFormatElement.UV0)
            .add("Color", VertexFormatElement.COLOR)
            .add("UV1", VertexFormatElement.UV1)
            .add("UV2", VertexFormatElement.UV2)
            .build();
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "pipeline/goo"))
            .withVertexShader(SHADER)
            .withFragmentShader(SHADER)
            .withVertexFormat(FORMAT, VertexFormat.Mode.QUADS)
            .build();

    /** Render thread only, least recently drawn first. */
    private final Map<GooField, FieldTexture> textures = new LinkedHashMap<GooField, FieldTexture>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<GooField, FieldTexture> eldest) {
            if (size() <= CACHED_FIELDS) {
                return false;
            }
            eldest.getValue().close();
            return true;
        }
    };

    /** The shader comes from {@link GooShaders}, so the pipeline compiles before any resource has loaded. */
    private static String source(Identifier id, ShaderType type) {
        if (id.equals(SHADER)) {
            return type == ShaderType.VERTEX ? GooShaders.CORE_VERTEX : GooShaders.CORE_FRAGMENT;
        }
        return Minecraft.getInstance().getShaderManager().getShader(id, type);
    }

    /** False unless the frame draws through Recte's GUI renderer and the pipeline compiles; the device logs why. */
    @Override
    public boolean draw(Renderer renderer, Goo goo) {
        if (!(renderer instanceof GuiGraphicsRenderer)) {
            return false;
        }
        GpuDevice device = RenderSystem.getDevice();
        if (!device.precompilePipeline(PIPELINE, FabricGooDrawer::source).isValid()) {
            return false;
        }
        GuiGraphicsRenderer gui = (GuiGraphicsRenderer) renderer;
        gui.flush();
        GuiGraphics graphics = gui.graphics();
        FieldTexture texture = texture(device, goo.field);

        Matrix3x2fc pose = graphics.pose();
        float[] local = {goo.left, goo.top, goo.left, goo.bottom, goo.right, goo.bottom, goo.right, goo.top};
        float[] corners = new float[8];
        float minX = Float.POSITIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        for (int i = 0; i < 8; i += 2) {
            corners[i] = pose.m00() * local[i] + pose.m10() * local[i + 1] + pose.m20();
            corners[i + 1] = pose.m01() * local[i] + pose.m11() * local[i + 1] + pose.m21();
            minX = Math.min(minX, corners[i]);
            minY = Math.min(minY, corners[i + 1]);
            maxX = Math.max(maxX, corners[i]);
            maxY = Math.max(maxY, corners[i + 1]);
        }
        float[] texels = {goo.texelLeft, goo.texelTop, goo.texelLeft, goo.texelBottom, goo.texelRight,
                goo.texelBottom, goo.texelRight, goo.texelTop};
        int left = Mth.floor(minX);
        int top = Mth.floor(minY);
        ScreenRectangle area = new ScreenRectangle(left, top, Mth.ceil(maxX) - left, Mth.ceil(maxY) - top);
        ScreenRectangle scissor = graphics.scissorStack.peek();
        int nearAndFocus = Math.round(Mth.clamp(goo.near, 0f, 1f) * 255f)
                | Math.round(Mth.clamp(goo.focus, 0f, 1f) * 127f) << 8;
        TextureSetup field = TextureSetup.singleTexture(texture.view,
                RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
        graphics.guiRenderState.submitGuiElement(new GooElement(PIPELINE, field,
                corners, texels, goo.clock, goo.argb, quarterTexels(goo.dropX), quarterTexels(goo.dropY),
                Math.round(Mth.clamp(goo.strength, 0f, 1f) * 32767f), nearAndFocus, scissor,
                scissor == null ? area : scissor.intersection(area)));
        return true;
    }

    /** A droplet coordinate as UV1 carries it: in quarter texels, within a short's range. */
    private static int quarterTexels(float texels) {
        return Mth.clamp(Math.round(texels * 4f), Short.MIN_VALUE, Short.MAX_VALUE);
    }

    private FieldTexture texture(GpuDevice device, GooField field) {
        FieldTexture texture = textures.get(field);
        if (texture == null) {
            texture = new FieldTexture(device, field);
            textures.put(field, texture);
        }
        return texture;
    }

    /** A field's distances on the GPU: one level, filtered linearly, since the shader reads between texels. */
    private static final class FieldTexture {
        final GpuTexture texture;
        final GpuTextureView view;

        FieldTexture(GpuDevice device, GooField field) {
            int width = field.width();
            int height = field.height();
            texture = device.createTexture(() -> "Recte menu goo", GpuTexture.USAGE_COPY_DST
                    | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8, width, height, 1, 1);
            view = device.createTextureView(texture);
            int[] argb = field.encoded();
            try (NativeImage image = new NativeImage(width, height, false)) {
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) {
                        image.setPixel(x, y, argb[y * width + x]);
                    }
                }
                device.createCommandEncoder().writeToTexture(texture, image, 0, 0, 0, 0, width, height, 0, 0);
            }
        }

        void close() {
            view.close();
            texture.close();
        }
    }
}
