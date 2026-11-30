package cc.recte.fabric.mixin.module.world2;

import cc.recte.Recte;
import cc.recte.module.impl.WorldColor;
import cc.recte.module.impl.world.EnabledModules;
import cc.recte.module.impl.world2.WorldColorShaders;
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
 * Draws WorldColor's grade over the finished world and hand, after vanilla's post effects and Motion Blur, right
 * before the GUI is drawn.
 */
@Mixin(GameRenderer.class)
public abstract class WorldColorPassMixin {
    @Unique
    private static final Identifier recte$world2$GRADE_SHADER =
            Identifier.fromNamespaceAndPath(Recte.MOD_ID, "world2/world_color");
    @Unique
    private static final RenderPipeline recte$world2$GRADE = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "pipeline/world2_world_color"))
            .withVertexShader("core/screenquad")
            .withFragmentShader(recte$world2$GRADE_SHADER)
            .withSampler("Source")
            .withUniform("Grade", UniformType.UNIFORM_BUFFER)
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES)
            .build();

    @Shadow
    @Final
    private Minecraft minecraft;

    @Unique
    private final float[] recte$world2$grade = new float[16];
    @Unique
    private MappableRingBuffer recte$world2$uniforms;
    @Unique
    private GpuTexture recte$world2$frameCopy;
    @Unique
    private GpuTextureView recte$world2$frameCopyView;

    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"))
    private void recte$world2$grade(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        WorldColor color = EnabledModules.get(WorldColor.class);
        if (color == null) {
            recte$world2$release();
            return;
        }
        if (!renderLevel || minecraft.level == null || !minecraft.isGameLoadFinished()) {
            return;
        }
        RenderTarget main = minecraft.getMainRenderTarget();
        GpuTexture target = main.getColorTexture();
        GpuTextureView targetView = main.getColorTextureView();
        if (target == null || targetView == null) {
            return;
        }
        GpuDevice device = RenderSystem.getDevice();
        // The device logs compile errors; a pipeline that failed stays skipped until resources reload.
        boolean compiled = device.precompilePipeline(recte$world2$GRADE,
                (id, type) -> recte$world2$shaderSource(id, type)).isValid();
        color.setGradeProblem(compiled ? "" : WorldColor.GRADE_FAILED);
        if (!compiled) {
            return;
        }
        recte$world2$ensureFrameCopy(device, main.width, main.height);
        CommandEncoder encoder = device.createCommandEncoder();
        encoder.copyTextureToTexture(target, recte$world2$frameCopy, 0, 0, 0, 0, 0, main.width, main.height);
        float[] g = recte$world2$grade;
        color.gradeUniforms(g);
        if (recte$world2$uniforms == null) {
            recte$world2$uniforms = new MappableRingBuffer(() -> "Recte world color",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, 64);
        }
        try (GpuBuffer.MappedView mapped = encoder.mapBuffer(recte$world2$uniforms.currentBuffer(), false, true)) {
            Std140Builder builder = Std140Builder.intoBuffer(mapped.data());
            for (int i = 0; i < g.length; i += 4) {
                builder.putVec4(g[i], g[i + 1], g[i + 2], g[i + 3]);
            }
        }
        try (RenderPass pass = encoder.createRenderPass(() -> "Recte world color", targetView, OptionalInt.empty())) {
            pass.setPipeline(recte$world2$GRADE);
            pass.setUniform("Grade", recte$world2$uniforms.currentBuffer());
            pass.bindTexture("Source", recte$world2$frameCopyView,
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            pass.draw(0, 3);
        }
        recte$world2$uniforms.rotate();
    }

    @Unique
    private static String recte$world2$shaderSource(Identifier id, ShaderType type) {
        return id.equals(recte$world2$GRADE_SHADER) ? WorldColorShaders.CORE_GRADE
                : Minecraft.getInstance().getShaderManager().getShader(id, type);
    }

    @Unique
    private void recte$world2$ensureFrameCopy(GpuDevice device, int width, int height) {
        if (recte$world2$frameCopy != null && recte$world2$frameCopy.getWidth(0) == width
                && recte$world2$frameCopy.getHeight(0) == height) {
            return;
        }
        recte$world2$closeFrameCopy();
        recte$world2$frameCopy = device.createTexture(() -> "Recte world color frame",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8, width, height, 1, 1);
        recte$world2$frameCopyView = device.createTextureView(recte$world2$frameCopy);
    }

    @Unique
    private void recte$world2$release() {
        recte$world2$closeFrameCopy();
        if (recte$world2$uniforms != null) {
            recte$world2$uniforms.close();
            recte$world2$uniforms = null;
        }
    }

    @Unique
    private void recte$world2$closeFrameCopy() {
        if (recte$world2$frameCopy != null) {
            recte$world2$frameCopyView.close();
            recte$world2$frameCopy.close();
            recte$world2$frameCopyView = null;
            recte$world2$frameCopy = null;
        }
    }
}
