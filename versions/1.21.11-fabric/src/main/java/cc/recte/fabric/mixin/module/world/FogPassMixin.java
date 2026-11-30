package cc.recte.fabric.mixin.module.world;

import cc.recte.Recte;
import cc.recte.module.impl.Fog;
import cc.recte.module.impl.world.DistanceFogShaders;
import cc.recte.module.impl.world.EnabledModules;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.client.renderer.state.SkyRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.material.FogType;
import org.apache.logging.log4j.LogManager;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;
import java.util.OptionalInt;

/**
 * Draws the Fog module's pass over the main target: once before translucent terrain from the opaque depth, so
 * what is behind glass and water is fogged, then over the translucent surfaces by their own depth. Method
 * {@code method_62214} is the main frame pass that {@code addMainPass} schedules.
 */
@Mixin(LevelRenderer.class)
public abstract class FogPassMixin {
    @Unique
    private static final Identifier recte$FRAGMENT = Identifier.fromNamespaceAndPath(Recte.MOD_ID, "world/distance_fog");
    @Unique
    private static final RenderPipeline recte$SCENE = recte$pipeline("distance_fog", false);
    /** For the translucent layer of Fabulous graphics, which keeps its own alpha until it is composited. */
    @Unique
    private static final RenderPipeline recte$LAYER = recte$pipeline("distance_fog_layer", true);
    @Unique
    private static Object recte$irisApi;
    @Unique
    private static Method recte$irisShaderPackInUse;
    @Unique
    private static boolean recte$irisWarned;

    @Shadow
    @Final
    private Minecraft minecraft;
    @Shadow
    private ClientLevel level;
    @Shadow
    @Final
    private LevelRenderState levelRenderState;
    @Shadow
    @Final
    private LevelTargetBundle targets;

    @Unique
    private final Matrix4f recte$inverseViewProjection = new Matrix4f();
    @Unique
    private final float[] recte$parameters = new float[16];
    @Unique
    private final Vector4f recte$fogColor = new Vector4f();
    @Unique
    private float recte$cameraHeight;
    @Unique
    private float recte$density;
    @Unique
    private boolean recte$fogging;
    @Unique
    private boolean recte$opaqueFogged;
    @Unique
    private MappableRingBuffer recte$uniforms;
    @Unique
    private GpuTexture recte$opaqueDepth;
    @Unique
    private GpuTextureView recte$opaqueDepthView;

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void recte$prepareFog(GraphicsResourceAllocator allocator, DeltaTracker deltaTracker, boolean blockOutline,
                                  Camera camera, Matrix4f view, Matrix4f projection, Matrix4f cullProjection,
                                  GpuBufferSlice fogBuffer, Vector4f fogColor, boolean sky, CallbackInfo ci) {
        recte$opaqueFogged = false;
        recte$fogging = false;
        Fog fog = EnabledModules.get(Fog.class);
        FogType fluid = camera.getFluidInCamera();
        if (fog == null || level == null || fluid != FogType.ATMOSPHERIC && fluid != FogType.NONE
                || !fog.appliesTo(level.dimensionType().skybox() == DimensionType.Skybox.OVERWORLD)
                || recte$shaderPackInUse()) {
            return;
        }
        BlockPos pos = camera.blockPosition();
        recte$density = fog.updateFade(level.isLoaded(pos) ? level.getBrightness(LightLayer.SKY, pos) : -1,
                System.nanoTime());
        recte$fogging = recte$density > 0.001f;
        recte$inverseViewProjection.set(projection).mul(view).invert();
        recte$fogColor.set(fogColor);
        recte$cameraHeight = (float) (camera.position().y - level.getSeaLevel());
    }

    @Inject(method = "method_62214", at = @At(value = "INVOKE_STRING",
            target = "Lnet/minecraft/util/profiling/ProfilerFiller;push(Ljava/lang/String;)V", args = "ldc=translucent"))
    private void recte$fogBeforeTranslucent(CallbackInfo ci) {
        if (recte$fogging && recte$copyOpaqueDepth()) {
            recte$opaqueFogged = recte$drawFog(minecraft.getMainRenderTarget(), false);
        }
    }

    @Inject(method = "method_62214", at = @At(value = "INVOKE:LAST",
            target = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endBatch()V"))
    private void recte$fogAfterTranslucent(CallbackInfo ci) {
        if (!recte$fogging) {
            return;
        }
        RenderTarget main = minecraft.getMainRenderTarget();
        if (!recte$opaqueFogged) {
            // The early pass did not run, so fog everything once from the final depth.
            recte$drawFog(main, false);
            return;
        }
        recte$drawFog(targets.translucent != null ? targets.translucent.get() : main, true);
    }

    @Inject(method = "setLevel", at = @At("HEAD"))
    private void recte$releaseFog(ClientLevel newLevel, CallbackInfo ci) {
        if (newLevel != null) {
            return;
        }
        recte$closeOpaqueDepth();
        if (recte$uniforms != null) {
            recte$uniforms.close();
            recte$uniforms = null;
        }
    }

    @Unique
    private boolean recte$copyOpaqueDepth() {
        GpuTexture depth = minecraft.getMainRenderTarget().getDepthTexture();
        if (depth == null) {
            return false;
        }
        int width = depth.getWidth(0);
        int height = depth.getHeight(0);
        GpuDevice device = RenderSystem.getDevice();
        if (recte$opaqueDepth == null || recte$opaqueDepth.getWidth(0) != width
                || recte$opaqueDepth.getHeight(0) != height || recte$opaqueDepth.getFormat() != depth.getFormat()) {
            recte$closeOpaqueDepth();
            recte$opaqueDepth = device.createTexture(() -> "Recte fog opaque depth",
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
                    depth.getFormat(), width, height, 1, 1);
            recte$opaqueDepthView = device.createTextureView(recte$opaqueDepth);
        }
        device.createCommandEncoder().copyTextureToTexture(depth, recte$opaqueDepth, 0, 0, 0, 0, 0, width, height);
        return true;
    }

    /** Returns false when the target or the compiled pipeline is not usable; the device logs compile errors. */
    @Unique
    private boolean recte$drawFog(RenderTarget target, boolean translucentStep) {
        Fog fog = EnabledModules.get(Fog.class);
        GpuTextureView depth = target.getDepthTextureView();
        GpuTextureView color = target.getColorTextureView();
        RenderPipeline pipeline = target == minecraft.getMainRenderTarget() ? recte$SCENE : recte$LAYER;
        GpuDevice device = RenderSystem.getDevice();
        if (fog == null || depth == null || color == null
                || !device.precompilePipeline(pipeline, (id, type) -> recte$shaderSource(id, type)).isValid()) {
            return false;
        }
        SkyRenderState sky = levelRenderState.skyRenderState;
        // Skies other than the overworld's have no sun for the fog to glow toward.
        float sunAngle = sky.skybox == DimensionType.Skybox.OVERWORLD ? sky.sunAngle : (float) Math.PI;
        fog.passParameters(recte$parameters, recte$cameraHeight, recte$fogColor.x(), recte$fogColor.y(),
                recte$fogColor.z(), sunAngle, levelRenderState.weatherRenderState.intensity, recte$density,
                translucentStep);
        if (recte$uniforms == null) {
            recte$uniforms = new MappableRingBuffer(() -> "Recte distance fog",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, 128);
        }
        CommandEncoder encoder = device.createCommandEncoder();
        try (GpuBuffer.MappedView mapped = encoder.mapBuffer(recte$uniforms.currentBuffer(), false, true)) {
            Std140Builder uniforms = Std140Builder.intoBuffer(mapped.data()).putMat4f(recte$inverseViewProjection);
            float[] p = recte$parameters;
            for (int i = 0; i < p.length; i += 4) {
                uniforms.putVec4(p[i], p[i + 1], p[i + 2], p[i + 3]);
            }
        }
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        try (RenderPass pass = encoder.createRenderPass(() -> "Recte distance fog", color, OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            pass.setUniform("DistanceFog", recte$uniforms.currentBuffer());
            pass.bindTexture("Depth", depth, sampler);
            pass.bindTexture("OpaqueDepth", recte$opaqueDepthView != null ? recte$opaqueDepthView : depth, sampler);
            pass.draw(0, 3);
        }
        recte$uniforms.rotate();
        return true;
    }

    @Unique
    private void recte$closeOpaqueDepth() {
        if (recte$opaqueDepthView != null) {
            recte$opaqueDepthView.close();
            recte$opaqueDepthView = null;
        }
        if (recte$opaqueDepth != null) {
            recte$opaqueDepth.close();
            recte$opaqueDepth = null;
        }
    }

    @Unique
    private static String recte$shaderSource(Identifier id, ShaderType type) {
        return id.equals(recte$FRAGMENT) ? DistanceFogShaders.CORE_FRAGMENT
                : Minecraft.getInstance().getShaderManager().getShader(id, type);
    }

    @Unique
    private static RenderPipeline recte$pipeline(String name, boolean writeAlpha) {
        return RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "pipeline/" + name))
                .withVertexShader("core/screenquad")
                .withFragmentShader(recte$FRAGMENT)
                .withSampler("Depth")
                .withSampler("OpaqueDepth")
                .withUniform("DistanceFog", UniformType.UNIFORM_BUFFER)
                .withBlend(BlendFunction.TRANSLUCENT)
                .withColorWrite(true, writeAlpha)
                .withDepthWrite(false)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES)
                .build();
    }

    /** Iris shader packs replace the world pipeline, so the fog stays out of their way. */
    @Unique
    private static boolean recte$shaderPackInUse() {
        if (!FabricLoader.getInstance().isModLoaded("iris")) {
            return false;
        }
        try {
            if (recte$irisShaderPackInUse == null) {
                recte$irisApi = Class.forName("net.irisshaders.iris.api.v0.IrisApi").getMethod("getInstance").invoke(null);
                recte$irisShaderPackInUse = recte$irisApi.getClass().getMethod("isShaderPackInUse");
            }
            return (Boolean) recte$irisShaderPackInUse.invoke(recte$irisApi);
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (!recte$irisWarned) {
                recte$irisWarned = true;
                LogManager.getLogger(Recte.NAME).warn("Iris is loaded without its shader pack API; Fog stays off", e);
            }
            return true;
        }
    }
}
