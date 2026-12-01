package cc.recte.fabric.mixin.module.world2;

import cc.recte.Recte;
import cc.recte.module.impl.WorldColor;
import cc.recte.module.impl.world.EnabledModules;
import cc.recte.module.impl.world2.WorldColorShaders;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;

/**
 * WorldColor's ambient tint: while it is on, the lightmap is drawn with a copy of vanilla's lightmap shader that
 * multiplies every light contribution by the tint ({@link WorldColorShaders#CORE_LIGHTMAP}).
 */
@Mixin(LightTexture.class)
public abstract class WorldColorLightmapMixin {
    @Unique
    private static final Identifier recte$world2$TINT_SHADER =
            Identifier.fromNamespaceAndPath(Recte.MOD_ID, "world2/lightmap_tint");
    /** Vanilla's lightmap pipeline with the tinted shader and its tint uniform. */
    @Unique
    private static final RenderPipeline recte$world2$TINTED = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "pipeline/world2_lightmap_tint"))
            .withVertexShader("core/screenquad")
            .withFragmentShader(recte$world2$TINT_SHADER)
            .withUniform("LightmapInfo", UniformType.UNIFORM_BUFFER)
            .withUniform("RecteLightTint", UniformType.UNIFORM_BUFFER)
            .withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES)
            .withDepthWrite(false)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .build();

    @Shadow
    private boolean updateLightTexture;

    @Unique
    private final float[] recte$world2$lightTint = {1, 1, 1};
    @Unique
    private final float[] recte$world2$nextLightTint = new float[3];
    /** The tint as a uniform, written before vanilla opens its render pass; null while lighting is native. */
    @Unique
    private GpuBuffer recte$world2$tintBuffer;

    /** Takes the current tint; a changed one redraws the lightmap now rather than at the next tick. */
    @Inject(method = "updateLightTexture", at = @At("HEAD"))
    private void recte$world2$readTint(float partialTick, CallbackInfo ci) {
        WorldColor color = EnabledModules.get(WorldColor.class);
        float[] next = recte$world2$nextLightTint;
        boolean tinted = color != null && color.lightTint(next);
        if (!tinted) {
            Arrays.fill(next, 1);
        }
        GpuDevice device = RenderSystem.getDevice();
        if (tinted && !device.precompilePipeline(recte$world2$TINTED,
                (id, type) -> recte$world2$shaderSource(id, type)).isValid()) {
            // The device logged why; native lighting stays until resources reload.
            Arrays.fill(next, 1);
            tinted = false;
        }
        if (!Arrays.equals(next, recte$world2$lightTint) || tinted != (recte$world2$tintBuffer != null)) {
            System.arraycopy(next, 0, recte$world2$lightTint, 0, 3);
            updateLightTexture = true;
        }
        if (!tinted) {
            if (recte$world2$tintBuffer != null) {
                recte$world2$tintBuffer.close();
                recte$world2$tintBuffer = null;
            }
            return;
        }
        if (recte$world2$tintBuffer == null) {
            recte$world2$tintBuffer = device.createBuffer(() -> "Recte light tint",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 16);
        }
        if (updateLightTexture) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                float[] t = recte$world2$lightTint;
                device.createCommandEncoder().writeToBuffer(recte$world2$tintBuffer.slice(),
                        Std140Builder.onStack(stack, 16).putVec4(t[0], t[1], t[2], 0).get());
            }
        }
    }

    @WrapOperation(method = "updateLightTexture", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderPass;setPipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;)V"))
    private void recte$world2$tintedPipeline(RenderPass pass, RenderPipeline pipeline, Operation<Void> original) {
        if (recte$world2$tintBuffer == null) {
            original.call(pass, pipeline);
            return;
        }
        original.call(pass, recte$world2$TINTED);
        pass.setUniform("RecteLightTint", recte$world2$tintBuffer);
    }

    @Unique
    private static String recte$world2$shaderSource(Identifier id, ShaderType type) {
        return id.equals(recte$world2$TINT_SHADER) ? WorldColorShaders.CORE_LIGHTMAP
                : Minecraft.getInstance().getShaderManager().getShader(id, type);
    }
}
