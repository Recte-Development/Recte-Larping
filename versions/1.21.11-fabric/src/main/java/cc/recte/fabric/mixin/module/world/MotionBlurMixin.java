package cc.recte.fabric.mixin.module.world;

import cc.recte.Recte;
import cc.recte.module.impl.MotionBlur;
import cc.recte.module.impl.world.EnabledModules;
import cc.recte.module.impl.world.MotionBlurShaders;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.OptionalInt;

/**
 * Draws Motion Blur over the finished world and hand, right before the depth buffer is cleared for the GUI, so the
 * hand can still be told apart by its depth.
 */
@Mixin(GameRenderer.class)
public abstract class MotionBlurMixin {
    @Unique
    private static final Identifier recte$STREAKS_SHADER = recte$id("world/motion_blur_streaks");
    @Unique
    private static final Identifier recte$ACCUMULATE_SHADER = recte$id("world/motion_blur_accumulate");
    @Unique
    private static final Identifier recte$PRESENT_SHADER = recte$id("world/motion_blur_present");
    @Unique
    private static final RenderPipeline recte$STREAKS = recte$pipeline("motion_blur_streaks", recte$STREAKS_SHADER,
            true, "Source", "Depth");
    @Unique
    private static final RenderPipeline recte$ACCUMULATE = recte$pipeline("motion_blur_accumulate",
            recte$ACCUMULATE_SHADER, true, "Source", "History", "Depth");
    @Unique
    private static final RenderPipeline recte$PRESENT = recte$pipeline("motion_blur_present", recte$PRESENT_SHADER,
            false, "History", "Depth");

    @Shadow
    @Final
    private Minecraft minecraft;
    @Shadow
    @Final
    private Camera mainCamera;

    @Unique
    private final float[] recte$uniforms = new float[24];
    @Unique
    private MappableRingBuffer recte$uniformBuffer;
    @Unique
    private GpuTexture recte$frameCopy;
    @Unique
    private GpuTextureView recte$frameCopyView;
    @Unique
    private final GpuTexture[] recte$history = new GpuTexture[2];
    @Unique
    private final GpuTextureView[] recte$historyViews = new GpuTextureView[2];
    @Unique
    private boolean recte$historyValid;

    @Shadow
    protected abstract float getFov(Camera camera, float partialTick, boolean useFovSetting);

    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/fog/FogRenderer;endFrame()V"))
    private void recte$motionBlur(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        MotionBlur blur = EnabledModules.get(MotionBlur.class);
        if (blur == null) {
            recte$closeFrameCopy();
            recte$closeHistory();
            return;
        }
        if (!renderLevel || minecraft.level == null || !minecraft.isGameLoadFinished()) {
            blur.reset();
            return;
        }
        MotionBlur.Pass pass = blur.frame(mainCamera.yRot(), mainCamera.xRot(), mainCamera.entity(), System.nanoTime());
        if (pass == MotionBlur.Pass.NONE) {
            return;
        }
        RenderTarget main = minecraft.getMainRenderTarget();
        GpuTexture color = main.getColorTexture();
        GpuTextureView colorView = main.getColorTextureView();
        GpuTextureView depth = main.getDepthTextureView();
        if (color == null || colorView == null || depth == null) {
            return;
        }
        float fov = getFov(mainCamera, deltaTracker.getGameTimeDeltaPartialTick(true), true);
        float tanHalfFov = (float) Math.tan(Math.toRadians(fov) / 2);
        GpuDevice device = RenderSystem.getDevice();
        CommandEncoder encoder = device.createCommandEncoder();
        if (pass == MotionBlur.Pass.STREAKS) {
            recte$closeHistory();
            if (!recte$compiled(device, recte$STREAKS)) {
                return;
            }
            recte$ensureFrameCopy(device, main.width, main.height);
            encoder.copyTextureToTexture(color, recte$frameCopy, 0, 0, 0, 0, 0, main.width, main.height);
            blur.uniforms(recte$uniforms, tanHalfFov, main.width, main.height, false);
            recte$writeUniforms(encoder);
            try (RenderPass renderPass = encoder.createRenderPass(() -> "Recte motion blur", colorView,
                    OptionalInt.empty())) {
                renderPass.setPipeline(recte$STREAKS);
                renderPass.setUniform("MotionBlur", recte$uniformBuffer.currentBuffer());
                renderPass.bindTexture("Source", recte$frameCopyView,
                        RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
                renderPass.bindTexture("Depth", depth, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
                renderPass.draw(0, 3);
            }
            recte$uniformBuffer.rotate();
            return;
        }
        recte$closeFrameCopy();
        if (!recte$compiled(device, recte$ACCUMULATE) || !recte$compiled(device, recte$PRESENT)) {
            return;
        }
        if (recte$ensureHistory(device, main.width, main.height) || blur.restarted()) {
            recte$historyValid = false;
        }
        blur.uniforms(recte$uniforms, tanHalfFov, main.width, main.height, recte$historyValid);
        recte$writeUniforms(encoder);
        try (RenderPass renderPass = encoder.createRenderPass(() -> "Recte motion blur history",
                recte$historyViews[1], OptionalInt.empty())) {
            renderPass.setPipeline(recte$ACCUMULATE);
            renderPass.setUniform("MotionBlur", recte$uniformBuffer.currentBuffer());
            renderPass.bindTexture("Source", colorView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            renderPass.bindTexture("History", recte$historyViews[0],
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            renderPass.bindTexture("Depth", depth, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            renderPass.draw(0, 3);
        }
        recte$uniformBuffer.rotate();
        recte$swapHistory();
        recte$historyValid = true;
        try (RenderPass renderPass = encoder.createRenderPass(() -> "Recte motion blur present", colorView,
                OptionalInt.empty())) {
            renderPass.setPipeline(recte$PRESENT);
            renderPass.bindTexture("History", recte$historyViews[0],
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            renderPass.bindTexture("Depth", depth, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            renderPass.draw(0, 3);
        }
    }

    @Unique
    private void recte$writeUniforms(CommandEncoder encoder) {
        if (recte$uniformBuffer == null) {
            recte$uniformBuffer = new MappableRingBuffer(() -> "Recte motion blur",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, 96);
        }
        float[] u = recte$uniforms;
        try (GpuBuffer.MappedView mapped = encoder.mapBuffer(recte$uniformBuffer.currentBuffer(), false, true)) {
            Std140Builder builder = Std140Builder.intoBuffer(mapped.data());
            // Reproject is column-major, as std140 lays out a mat4.
            for (int i = 0; i < u.length; i += 4) {
                builder.putVec4(u[i], u[i + 1], u[i + 2], u[i + 3]);
            }
        }
    }

    @Unique
    private void recte$ensureFrameCopy(GpuDevice device, int width, int height) {
        if (recte$frameCopy != null && recte$frameCopy.getWidth(0) == width && recte$frameCopy.getHeight(0) == height) {
            return;
        }
        recte$closeFrameCopy();
        recte$frameCopy = device.createTexture(() -> "Recte motion blur frame",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8, width, height, 1, 1);
        recte$frameCopyView = device.createTextureView(recte$frameCopy);
    }

    /** Returns true when the history textures were created anew, so they hold no previous frame. */
    @Unique
    private boolean recte$ensureHistory(GpuDevice device, int width, int height) {
        if (recte$history[0] != null && recte$history[0].getWidth(0) == width
                && recte$history[0].getHeight(0) == height) {
            return false;
        }
        recte$closeHistory();
        for (int i = 0; i < 2; i++) {
            recte$history[i] = device.createTexture(() -> "Recte motion blur history",
                    GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8,
                    width, height, 1, 1);
            recte$historyViews[i] = device.createTextureView(recte$history[i]);
        }
        return true;
    }

    @Unique
    private void recte$swapHistory() {
        GpuTexture texture = recte$history[0];
        recte$history[0] = recte$history[1];
        recte$history[1] = texture;
        GpuTextureView view = recte$historyViews[0];
        recte$historyViews[0] = recte$historyViews[1];
        recte$historyViews[1] = view;
    }

    @Unique
    private void recte$closeFrameCopy() {
        if (recte$frameCopy != null) {
            recte$frameCopyView.close();
            recte$frameCopy.close();
            recte$frameCopyView = null;
            recte$frameCopy = null;
        }
    }

    @Unique
    private void recte$closeHistory() {
        recte$historyValid = false;
        for (int i = 0; i < 2; i++) {
            if (recte$history[i] != null) {
                recte$historyViews[i].close();
                recte$history[i].close();
                recte$historyViews[i] = null;
                recte$history[i] = null;
            }
        }
    }

    /** The device logs compile errors; a pipeline that failed to compile stays skipped until resources reload. */
    @Unique
    private static boolean recte$compiled(GpuDevice device, RenderPipeline pipeline) {
        return device.precompilePipeline(pipeline, (id, type) -> recte$shaderSource(id, type)).isValid();
    }

    @Unique
    private static String recte$shaderSource(Identifier id, ShaderType type) {
        if (id.equals(recte$STREAKS_SHADER)) {
            return MotionBlurShaders.CORE_STREAKS;
        }
        if (id.equals(recte$ACCUMULATE_SHADER)) {
            return MotionBlurShaders.CORE_ACCUMULATE;
        }
        if (id.equals(recte$PRESENT_SHADER)) {
            return MotionBlurShaders.CORE_PRESENT;
        }
        return Minecraft.getInstance().getShaderManager().getShader(id, type);
    }

    @Unique
    private static Identifier recte$id(String path) {
        return Identifier.fromNamespaceAndPath(Recte.MOD_ID, path);
    }

    @Unique
    private static RenderPipeline recte$pipeline(String name, Identifier fragment, boolean uniforms,
                                                 String... samplers) {
        RenderPipeline.Builder builder = RenderPipeline.builder()
                .withLocation(recte$id("pipeline/" + name))
                .withVertexShader("core/screenquad")
                .withFragmentShader(fragment)
                .withColorWrite(true, false)
                .withDepthWrite(false)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES);
        for (String sampler : samplers) {
            builder.withSampler(sampler);
        }
        if (uniforms) {
            builder.withUniform("MotionBlur", UniformType.UNIFORM_BUFFER);
        }
        return builder.build();
    }
}
