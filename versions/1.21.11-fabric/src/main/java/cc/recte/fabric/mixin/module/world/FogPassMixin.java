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
    private static final Identifier recte$world$FRAGMENT = Identifier.fromNamespaceAndPath(Recte.MOD_ID,
            "world/distance_fog");
    @Unique
    private static final RenderPipeline recte$world$SCENE = recte$world$pipeline("distance_fog", false);
    /** For the translucent layer of Fabulous graphics, which keeps its own alpha until it is composited. */
    @Unique
    private static final RenderPipeline recte$world$LAYER = recte$world$pipeline("distance_fog_layer", true);
    @Unique
    private static Object recte$world$irisApi;
    @Unique
    private static Method recte$world$irisShaderPackInUse;
    @Unique
    private static boolean recte$world$irisWarned;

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
    private final Matrix4f recte$world$inverseViewProjection = new Matrix4f();
    @Unique
    private final float[] recte$world$parameters = new float[16];
    @Unique
    private final Vector4f recte$world$fogColor = new Vector4f();
    @Unique
    private float recte$world$cameraHeight;
    @Unique
    private float recte$world$density;
    @Unique
    private boolean recte$world$fogging;
    @Unique
    private boolean recte$world$opaqueFogged;
    @Unique
    private MappableRingBuffer recte$world$uniforms;
    @Unique
    private GpuTexture recte$world$opaqueDepth;
    @Unique
    private GpuTextureView recte$world$opaqueDepthView;

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void recte$world$prepareFog(GraphicsResourceAllocator allocator, DeltaTracker deltaTracker,
                                        boolean blockOutline, Camera camera, Matrix4f view, Matrix4f projection,
                                        Matrix4f cullProjection, GpuBufferSlice fogBuffer, Vector4f fogColor,
                                        boolean sky, CallbackInfo ci) {
        recte$world$opaqueFogged = false;
        recte$world$fogging = false;
        Fog fog = EnabledModules.get(Fog.class);
        FogType fluid = camera.getFluidInCamera();
        if (fog == null || level == null || fluid != FogType.ATMOSPHERIC && fluid != FogType.NONE
                || !fog.appliesTo(level.dimensionType().skybox() == DimensionType.Skybox.OVERWORLD)
                || recte$world$shaderPackInUse()) {
            return;
        }
        BlockPos pos = camera.blockPosition();
        recte$world$density = fog.updateFade(level.isLoaded(pos) ? level.getBrightness(LightLayer.SKY, pos) : -1,
                System.nanoTime());
        recte$world$fogging = recte$world$density > 0.001f;
        recte$world$inverseViewProjection.set(projection).mul(view).invert();
        recte$world$fogColor.set(fogColor);
        recte$world$cameraHeight = (float) (camera.position().y - level.getSeaLevel());
    }

    @Inject(method = "method_62214", at = @At(value = "INVOKE_STRING",
            target = "Lnet/minecraft/util/profiling/ProfilerFiller;push(Ljava/lang/String;)V", args = "ldc=translucent"))
    private void recte$world$fogBeforeTranslucent(CallbackInfo ci) {
        if (recte$world$fogging && recte$world$copyOpaqueDepth()) {
            recte$world$opaqueFogged = recte$world$drawFog(minecraft.getMainRenderTarget(), false);
        }
    }

    @Inject(method = "method_62214", at = @At(value = "INVOKE:LAST",
            target = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endBatch()V"))
    private void recte$world$fogAfterTranslucent(CallbackInfo ci) {
        if (!recte$world$fogging) {
            return;
        }
        RenderTarget main = minecraft.getMainRenderTarget();
        if (!recte$world$opaqueFogged) {
            // The early pass did not run, so fog everything once from the final depth.
            recte$world$drawFog(main, false);
            return;
        }
        recte$world$drawFog(targets.translucent != null ? targets.translucent.get() : main, true);
    }

    @Inject(method = "setLevel", at = @At("HEAD"))
    private void recte$world$releaseFog(ClientLevel newLevel, CallbackInfo ci) {
        if (newLevel != null) {
            return;
        }
        recte$world$closeOpaqueDepth();
        if (recte$world$uniforms != null) {
            recte$world$uniforms.close();
            recte$world$uniforms = null;
        }
    }

    @Unique
    private boolean recte$world$copyOpaqueDepth() {
        GpuTexture depth = minecraft.getMainRenderTarget().getDepthTexture();
        if (depth == null) {
            return false;
        }
        int width = depth.getWidth(0);
        int height = depth.getHeight(0);
        GpuDevice device = RenderSystem.getDevice();
        if (recte$world$opaqueDepth == null || recte$world$opaqueDepth.getWidth(0) != width
                || recte$world$opaqueDepth.getHeight(0) != height
                || recte$world$opaqueDepth.getFormat() != depth.getFormat()) {
            recte$world$closeOpaqueDepth();
            recte$world$opaqueDepth = device.createTexture(() -> "Recte fog opaque depth",
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
                    depth.getFormat(), width, height, 1, 1);
            recte$world$opaqueDepthView = device.createTextureView(recte$world$opaqueDepth);
        }
        device.createCommandEncoder().copyTextureToTexture(depth, recte$world$opaqueDepth, 0, 0, 0, 0, 0, width,
                height);
        return true;
    }

    /** Returns false when the target or the compiled pipeline is not usable; the device logs compile errors. */
    @Unique
    private boolean recte$world$drawFog(RenderTarget target, boolean translucentStep) {
        Fog fog = EnabledModules.get(Fog.class);
        GpuTextureView depth = target.getDepthTextureView();
        GpuTextureView color = target.getColorTextureView();
        RenderPipeline pipeline = target == minecraft.getMainRenderTarget() ? recte$world$SCENE : recte$world$LAYER;
        GpuDevice device = RenderSystem.getDevice();
        if (fog == null || depth == null || color == null
                || !device.precompilePipeline(pipeline, (id, type) -> recte$world$shaderSource(id, type)).isValid()) {
            return false;
        }
        SkyRenderState sky = levelRenderState.skyRenderState;
        // Skies other than the overworld's have no sun for the fog to glow toward.
        float sunAngle = sky.skybox == DimensionType.Skybox.OVERWORLD ? sky.sunAngle : (float) Math.PI;
        fog.passParameters(recte$world$parameters, recte$world$cameraHeight, recte$world$fogColor.x(),
                recte$world$fogColor.y(), recte$world$fogColor.z(), sunAngle,
                levelRenderState.weatherRenderState.intensity, recte$world$density, translucentStep);
        if (recte$world$uniforms == null) {
            recte$world$uniforms = new MappableRingBuffer(() -> "Recte distance fog",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, 128);
        }
        CommandEncoder encoder = device.createCommandEncoder();
        try (GpuBuffer.MappedView mapped = encoder.mapBuffer(recte$world$uniforms.currentBuffer(), false, true)) {
            Std140Builder uniforms = Std140Builder.intoBuffer(mapped.data())
                    .putMat4f(recte$world$inverseViewProjection);
            float[] p = recte$world$parameters;
            for (int i = 0; i < p.length; i += 4) {
                uniforms.putVec4(p[i], p[i + 1], p[i + 2], p[i + 3]);
            }
        }
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        try (RenderPass pass = encoder.createRenderPass(() -> "Recte distance fog", color, OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            pass.setUniform("DistanceFog", recte$world$uniforms.currentBuffer());
            pass.bindTexture("Depth", depth, sampler);
            pass.bindTexture("OpaqueDepth", recte$world$opaqueDepthView != null ? recte$world$opaqueDepthView : depth,
                    sampler);
            pass.draw(0, 3);
        }
        recte$world$uniforms.rotate();
        return true;
    }

    @Unique
    private void recte$world$closeOpaqueDepth() {
        if (recte$world$opaqueDepthView != null) {
            recte$world$opaqueDepthView.close();
            recte$world$opaqueDepthView = null;
        }
        if (recte$world$opaqueDepth != null) {
            recte$world$opaqueDepth.close();
            recte$world$opaqueDepth = null;
        }
    }

    @Unique
    private static String recte$world$shaderSource(Identifier id, ShaderType type) {
        return id.equals(recte$world$FRAGMENT) ? DistanceFogShaders.CORE_FRAGMENT
                : Minecraft.getInstance().getShaderManager().getShader(id, type);
    }

    @Unique
    private static RenderPipeline recte$world$pipeline(String name, boolean writeAlpha) {
        return RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "pipeline/" + name))
                .withVertexShader("core/screenquad")
                .withFragmentShader(recte$world$FRAGMENT)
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
    private static boolean recte$world$shaderPackInUse() {
        if (!FabricLoader.getInstance().isModLoaded("iris")) {
            return false;
        }
        try {
            if (recte$world$irisShaderPackInUse == null) {
                recte$world$irisApi = Class.forName("net.irisshaders.iris.api.v0.IrisApi").getMethod("getInstance")
                        .invoke(null);
                recte$world$irisShaderPackInUse = recte$world$irisApi.getClass().getMethod("isShaderPackInUse");
            }
            return (Boolean) recte$world$irisShaderPackInUse.invoke(recte$world$irisApi);
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (!recte$world$irisWarned) {
                recte$world$irisWarned = true;
                LogManager.getLogger(Recte.NAME).warn("Iris is loaded without its shader pack API; Fog stays off", e);
            }
            return true;
        }
    }
}
