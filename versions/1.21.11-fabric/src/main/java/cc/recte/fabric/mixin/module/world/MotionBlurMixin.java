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
    private static final Identifier recte$world$STREAKS_SHADER = recte$world$id("world/motion_blur_streaks");
    @Unique
    private static final Identifier recte$world$ACCUMULATE_SHADER = recte$world$id("world/motion_blur_accumulate");
    @Unique
    private static final Identifier recte$world$PRESENT_SHADER = recte$world$id("world/motion_blur_present");
    @Unique
    private static final RenderPipeline recte$world$STREAKS = recte$world$pipeline("motion_blur_streaks",
            recte$world$STREAKS_SHADER, true, "Source", "Depth");
    @Unique
    private static final RenderPipeline recte$world$ACCUMULATE = recte$world$pipeline("motion_blur_accumulate",
            recte$world$ACCUMULATE_SHADER, true, "Source", "History", "Depth");
    @Unique
    private static final RenderPipeline recte$world$PRESENT = recte$world$pipeline("motion_blur_present",
            recte$world$PRESENT_SHADER, false, "History", "Depth");

    @Shadow
    @Final
    private Minecraft minecraft;
    @Shadow
    @Final
    private Camera mainCamera;

    @Unique
    private final float[] recte$world$uniforms = new float[24];
    @Unique
    private MappableRingBuffer recte$world$uniformBuffer;
    @Unique
    private GpuTexture recte$world$frameCopy;
    @Unique
    private GpuTextureView recte$world$frameCopyView;
    @Unique
    private final GpuTexture[] recte$world$history = new GpuTexture[2];
    @Unique
    private final GpuTextureView[] recte$world$historyViews = new GpuTextureView[2];
    @Unique
    private boolean recte$world$historyValid;

    @Shadow
    protected abstract float getFov(Camera camera, float partialTick, boolean useFovSetting);

    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/fog/FogRenderer;endFrame()V"))
    private void recte$world$motionBlur(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        MotionBlur blur = EnabledModules.get(MotionBlur.class);
        if (blur == null) {
            recte$world$closeFrameCopy();
            recte$world$closeHistory();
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
            recte$world$closeHistory();
            if (!recte$world$compiled(device, recte$world$STREAKS)) {
                return;
            }
            recte$world$ensureFrameCopy(device, main.width, main.height);
            encoder.copyTextureToTexture(color, recte$world$frameCopy, 0, 0, 0, 0, 0, main.width, main.height);
            blur.uniforms(recte$world$uniforms, tanHalfFov, main.width, main.height, false);
            recte$world$writeUniforms(encoder);
            try (RenderPass renderPass = encoder.createRenderPass(() -> "Recte motion blur", colorView,
                    OptionalInt.empty())) {
                renderPass.setPipeline(recte$world$STREAKS);
                renderPass.setUniform("MotionBlur", recte$world$uniformBuffer.currentBuffer());
                renderPass.bindTexture("Source", recte$world$frameCopyView,
                        RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
                renderPass.bindTexture("Depth", depth, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
                renderPass.draw(0, 3);
            }
            recte$world$uniformBuffer.rotate();
            return;
        }
        recte$world$closeFrameCopy();
        if (!recte$world$compiled(device, recte$world$ACCUMULATE)
                || !recte$world$compiled(device, recte$world$PRESENT)) {
            return;
        }
        if (recte$world$ensureHistory(device, main.width, main.height) || blur.restarted()) {
            recte$world$historyValid = false;
        }
        blur.uniforms(recte$world$uniforms, tanHalfFov, main.width, main.height, recte$world$historyValid);
        recte$world$writeUniforms(encoder);
        try (RenderPass renderPass = encoder.createRenderPass(() -> "Recte motion blur history",
                recte$world$historyViews[1], OptionalInt.empty())) {
            renderPass.setPipeline(recte$world$ACCUMULATE);
            renderPass.setUniform("MotionBlur", recte$world$uniformBuffer.currentBuffer());
            renderPass.bindTexture("Source", colorView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            renderPass.bindTexture("History", recte$world$historyViews[0],
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            renderPass.bindTexture("Depth", depth, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            renderPass.draw(0, 3);
        }
        recte$world$uniformBuffer.rotate();
        recte$world$swapHistory();
        recte$world$historyValid = true;
        try (RenderPass renderPass = encoder.createRenderPass(() -> "Recte motion blur present", colorView,
                OptionalInt.empty())) {
            renderPass.setPipeline(recte$world$PRESENT);
            renderPass.bindTexture("History", recte$world$historyViews[0],
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            renderPass.bindTexture("Depth", depth, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            renderPass.draw(0, 3);
        }
    }

    @Unique
    private void recte$world$writeUniforms(CommandEncoder encoder) {
        if (recte$world$uniformBuffer == null) {
            recte$world$uniformBuffer = new MappableRingBuffer(() -> "Recte motion blur",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, 96);
        }
        float[] u = recte$world$uniforms;
        try (GpuBuffer.MappedView mapped = encoder.mapBuffer(recte$world$uniformBuffer.currentBuffer(), false, true)) {
            Std140Builder builder = Std140Builder.intoBuffer(mapped.data());
            // Reproject is column-major, as std140 lays out a mat4.
            for (int i = 0; i < u.length; i += 4) {
                builder.putVec4(u[i], u[i + 1], u[i + 2], u[i + 3]);
            }
        }
    }

    @Unique
    private void recte$world$ensureFrameCopy(GpuDevice device, int width, int height) {
        if (recte$world$frameCopy != null && recte$world$frameCopy.getWidth(0) == width
                && recte$world$frameCopy.getHeight(0) == height) {
            return;
        }
        recte$world$closeFrameCopy();
        recte$world$frameCopy = device.createTexture(() -> "Recte motion blur frame",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8, width, height, 1, 1);
        recte$world$frameCopyView = device.createTextureView(recte$world$frameCopy);
    }

    /** Returns true when the history textures were created anew, so they hold no previous frame. */
    @Unique
    private boolean recte$world$ensureHistory(GpuDevice device, int width, int height) {
        if (recte$world$history[0] != null && recte$world$history[0].getWidth(0) == width
                && recte$world$history[0].getHeight(0) == height) {
            return false;
        }
        recte$world$closeHistory();
        for (int i = 0; i < 2; i++) {
            recte$world$history[i] = device.createTexture(() -> "Recte motion blur history",
                    GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8,
                    width, height, 1, 1);
            recte$world$historyViews[i] = device.createTextureView(recte$world$history[i]);
        }
        return true;
    }

    @Unique
    private void recte$world$swapHistory() {
        GpuTexture texture = recte$world$history[0];
        recte$world$history[0] = recte$world$history[1];
        recte$world$history[1] = texture;
        GpuTextureView view = recte$world$historyViews[0];
        recte$world$historyViews[0] = recte$world$historyViews[1];
        recte$world$historyViews[1] = view;
    }

    @Unique
    private void recte$world$closeFrameCopy() {
        if (recte$world$frameCopy != null) {
            recte$world$frameCopyView.close();
            recte$world$frameCopy.close();
            recte$world$frameCopyView = null;
            recte$world$frameCopy = null;
        }
    }

    @Unique
    private void recte$world$closeHistory() {
        recte$world$historyValid = false;
        for (int i = 0; i < 2; i++) {
            if (recte$world$history[i] != null) {
                recte$world$historyViews[i].close();
                recte$world$history[i].close();
                recte$world$historyViews[i] = null;
                recte$world$history[i] = null;
            }
        }
    }

    /** The device logs compile errors; a pipeline that failed to compile stays skipped until resources reload. */
    @Unique
    private static boolean recte$world$compiled(GpuDevice device, RenderPipeline pipeline) {
        return device.precompilePipeline(pipeline, (id, type) -> recte$world$shaderSource(id, type)).isValid();
    }

    @Unique
    private static String recte$world$shaderSource(Identifier id, ShaderType type) {
        if (id.equals(recte$world$STREAKS_SHADER)) {
            return MotionBlurShaders.CORE_STREAKS;
        }
        if (id.equals(recte$world$ACCUMULATE_SHADER)) {
            return MotionBlurShaders.CORE_ACCUMULATE;
        }
        if (id.equals(recte$world$PRESENT_SHADER)) {
            return MotionBlurShaders.CORE_PRESENT;
        }
        return Minecraft.getInstance().getShaderManager().getShader(id, type);
    }

    @Unique
    private static Identifier recte$world$id(String path) {
        return Identifier.fromNamespaceAndPath(Recte.MOD_ID, path);
    }

    @Unique
    private static RenderPipeline recte$world$pipeline(String name, Identifier fragment, boolean uniforms,
                                                       String... samplers) {
        RenderPipeline.Builder builder = RenderPipeline.builder()
                .withLocation(recte$world$id("pipeline/" + name))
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
