package cc.recte.fabric.platform;

import cc.recte.Recte;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;

/**
 * Blurs what the frame holds under the shapes of {@link GuiGraphicsRenderer#blurBehind}. The GUI is drawn at the end
 * of the frame, so a request only records where to blur and how much. {@code GuiRendererMixin} then closes the GUI's
 * render pass right before each such shape, and {@link #blur} blurs the framebuffer around the shape into a texture
 * the size of the frame, which the shape draws from.
 */
public final class RegionBlur {
    private static final RenderPipeline BOX_BLUR = RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "pipeline/region_blur"))
            .withVertexShader("core/screenquad")
            .withFragmentShader("post/box_blur")
            .withSampler("InSampler")
            .withUniform("SamplerInfo", UniformType.UNIFORM_BUFFER)
            .withUniform("BlurConfig", UniformType.UNIFORM_BUFFER)
            .build();
    private static final int UNIFORM_SIZE = 16;
    private static final Map<GpuTextureView, Request> WAITING = new IdentityHashMap<>();
    private static final List<GpuTextureView> FRAME_VIEWS = new ArrayList<>();
    private static @Nullable TextureTarget blurred;
    private static @Nullable TextureTarget scratch;
    private static @Nullable GpuBuffer sizes;
    private static @Nullable GpuBuffer horizontal;
    private static @Nullable GpuBuffer vertical;

    /** A rectangle of the framebuffer, rows counted from the bottom as in textures, and the box radius in its pixels. */
    private record Request(int x, int y, int width, int height, int radius) {
    }

    private RegionBlur() {
    }

    /** Textures for one blurred shape: a view of the blurred frame of its own, so its draw stays separate. */
    static TextureSetup backdrop() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (blurred == null) {
            GpuDevice device = RenderSystem.getDevice();
            blurred = new TextureTarget("Recte blur", main.width, main.height, false);
            scratch = new TextureTarget("Recte blur scratch", main.width, main.height, false);
            int usage = GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST;
            sizes = device.createBuffer(() -> "Recte blur sizes", usage, UNIFORM_SIZE);
            horizontal = device.createBuffer(() -> "Recte blur horizontal", usage, UNIFORM_SIZE);
            vertical = device.createBuffer(() -> "Recte blur vertical", usage, UNIFORM_SIZE);
            writeSizes(main.width, main.height);
        } else if (blurred.width != main.width || blurred.height != main.height) {
            blurred.resize(main.width, main.height);
            scratch.resize(main.width, main.height);
            writeSizes(main.width, main.height);
        }
        GpuTextureView view = RenderSystem.getDevice().createTextureView(blurred.getColorTexture());
        FRAME_VIEWS.add(view);
        return TextureSetup.singleTexture(view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
    }

    /**
     * Blurs the frame under the shape drawn with backdrop, which covers area, by radius GUI pixels: three standard
     * deviations.
     */
    static void request(TextureSetup backdrop, ScreenRectangle area, float radius) {
        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget main = minecraft.getMainRenderTarget();
        int scale = minecraft.getWindow().getGuiScale();
        int boxRadius = BoxBlur.radius(radius * scale / 3);
        // The passes cover as much around the area as they spread, so none of the area takes in what earlier blurs
        // left in the textures outside.
        int reach = BoxBlur.PASSES * boxRadius;
        int left = Math.max(0, area.left() * scale - reach);
        int right = Math.min(main.width, area.right() * scale + reach);
        int top = Math.max(0, area.top() * scale - reach);
        int bottom = Math.min(main.height, area.bottom() * scale + reach);
        if (left < right && top < bottom) {
            Request request = new Request(left, main.height - bottom, right - left, bottom - top, boxRadius);
            WAITING.put(backdrop.texure0(), request);
        }
    }

    /** Whether a GUI draw with these textures is a blurred shape whose blur has not been made yet. */
    public static boolean isWaiting(TextureSetup textures) {
        return !WAITING.isEmpty() && WAITING.containsKey(textures.texure0());
    }

    /** Makes the blur for the shape drawn with these textures from what target holds now, outside any render pass. */
    public static void blur(TextureSetup textures, RenderTarget target) {
        Request request = WAITING.remove(textures.texure0());
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        writeDirection(horizontal, 1, 0, request.radius());
        writeDirection(vertical, 0, 1, request.radius());
        // The first pass reads the frame itself, rather than a copy: copyTextureToTexture takes the far corner of its
        // source rectangle to be the size, so it only copies rectangles that start at 0, 0.
        RenderTarget source = target;
        for (int pass = 0; pass < BoxBlur.PASSES; pass++) {
            boxBlur(encoder, source, scratch, horizontal, request);
            boxBlur(encoder, scratch, blurred, vertical, request);
            source = blurred;
        }
    }

    /** Forgets this frame's requests; any left over were for shapes that did not get drawn. */
    public static void endFrame() {
        WAITING.clear();
        FRAME_VIEWS.forEach(GpuTextureView::close);
        FRAME_VIEWS.clear();
    }

    private static void boxBlur(CommandEncoder encoder, RenderTarget in, RenderTarget out, GpuBuffer direction,
                                Request region) {
        try (RenderPass pass = encoder.createRenderPass(() -> "Recte region blur", out.getColorTextureView(),
                OptionalInt.empty())) {
            pass.setPipeline(BOX_BLUR);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("SamplerInfo", sizes);
            pass.setUniform("BlurConfig", direction);
            pass.bindTexture("InSampler", in.getColorTextureView(),
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.enableScissor(region.x(), region.y(), region.width(), region.height());
            pass.draw(0, 3);
        }
    }

    // Vanilla's box blur shader reads the output size, then the input size; all three textures are the frame's size.
    private static void writeSizes(int width, int height) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = Std140Builder.onStack(stack, UNIFORM_SIZE)
                    .putVec2(width, height)
                    .putVec2(width, height)
                    .get();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(sizes.slice(), data);
        }
    }

    private static void writeDirection(GpuBuffer direction, float x, float y, int radius) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = Std140Builder.onStack(stack, UNIFORM_SIZE).putVec2(x, y).putFloat(radius).get();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(direction.slice(), data);
        }
    }
}
