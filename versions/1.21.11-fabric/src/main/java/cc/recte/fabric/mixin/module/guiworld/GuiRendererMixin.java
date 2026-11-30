package cc.recte.fabric.mixin.module.guiworld;

import cc.recte.fabric.guiworld.GuiWarps;
import cc.recte.module.impl.guiworld.Homography;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 3D UI and 3D Click UI: elements of warped strata go into meshes of their own, and those meshes are drawn with
 * their homography as the model-view matrix and their clip widened to where it lands on screen. Meshes and draws
 * are recorded in the same order, so one list of homographies, one per mesh, serves both.
 */
@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin {
    @Shadow
    private @Nullable ScreenRectangle previousScissorArea;
    @Shadow
    private @Nullable RenderPipeline previousPipeline;
    @Shadow
    private @Nullable TextureSetup previousTextureSetup;
    @Shadow
    private @Nullable BufferBuilder bufferBuilder;
    @Unique
    private final List<Homography> recte$guiworld$meshWarps = new ArrayList<Homography>();
    @Unique
    private final Map<Homography, GpuBufferSlice> recte$guiworld$transforms = new IdentityHashMap<Homography, GpuBufferSlice>();
    @Unique
    private Homography recte$guiworld$meshWarp;
    @Unique
    private Homography recte$guiworld$drawWarp;
    @Unique
    private Homography recte$guiworld$passWarp;
    @Unique
    private GpuBufferSlice recte$guiworld$flatTransform;
    @Unique
    private int recte$guiworld$drawIndex;

    @Shadow
    protected abstract void recordMesh(BufferBuilder bufferBuilder, RenderPipeline pipeline, TextureSetup textureSetup,
                                       @Nullable ScreenRectangle scissorArea);

    @Inject(method = "prepare", at = @At("HEAD"))
    private void recte$guiworld$startFrame(CallbackInfo ci) {
        recte$guiworld$meshWarps.clear();
        recte$guiworld$transforms.clear();
    }

    @Inject(method = "addElementsToMeshes", at = @At("HEAD"))
    private void recte$guiworld$startMeshes(CallbackInfo ci) {
        recte$guiworld$meshWarp = null;
    }

    /** A change of homography ends the mesh, as a change of pipeline, texture or clip does. */
    @Inject(method = "addElementToMesh", at = @At("HEAD"))
    private void recte$guiworld$splitMeshes(GuiElementRenderState element, CallbackInfo ci) {
        Homography warp = GuiWarps.walked();
        if (warp == recte$guiworld$meshWarp) {
            return;
        }
        if (bufferBuilder != null) {
            recordMesh(bufferBuilder, previousPipeline, previousTextureSetup, previousScissorArea);
            bufferBuilder = null;
        }
        previousPipeline = null;
        recte$guiworld$meshWarp = warp;
    }

    @Inject(method = "recordMesh", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private void recte$guiworld$noteMeshWarp(BufferBuilder bufferBuilder, RenderPipeline pipeline,
                                             TextureSetup textureSetup, @Nullable ScreenRectangle scissorArea,
                                             CallbackInfo ci) {
        recte$guiworld$meshWarps.add(recte$guiworld$meshWarp);
    }

    /** The dynamic transforms are written before any render pass opens, as vanilla writes its own. */
    @Inject(method = "draw", at = @At("HEAD"))
    private void recte$guiworld$writeTransforms(GpuBufferSlice fog, CallbackInfo ci) {
        for (Homography warp : recte$guiworld$meshWarps) {
            if (warp != null && !recte$guiworld$transforms.containsKey(warp)) {
                recte$guiworld$transforms.put(warp, RenderSystem.getDynamicUniforms().writeTransform(
                        GuiWarps.modelView(warp), new Vector4f(1, 1, 1, 1), new Vector3f(), new Matrix4f()));
            }
        }
    }

    @Inject(method = "executeDrawRange", at = @At("HEAD"))
    private void recte$guiworld$startRange(Supplier<String> label, RenderTarget target, GpuBufferSlice fog,
                                           GpuBufferSlice transforms, GpuBuffer indices, VertexFormat.IndexType indexType,
                                           int first, int end, CallbackInfo ci) {
        recte$guiworld$drawIndex = first;
        recte$guiworld$passWarp = null;
        recte$guiworld$flatTransform = transforms;
    }

    @Inject(method = "executeDraw", at = @At("HEAD"))
    private void recte$guiworld$transformDraw(@Coerce Object draw,
                                              RenderPass pass, GpuBuffer indices, VertexFormat.IndexType indexType,
                                              CallbackInfo ci) {
        int index = recte$guiworld$drawIndex++;
        Homography warp = index < recte$guiworld$meshWarps.size() ? recte$guiworld$meshWarps.get(index) : null;
        recte$guiworld$drawWarp = warp;
        if (warp != recte$guiworld$passWarp) {
            pass.setUniform("DynamicTransforms",
                    warp == null ? recte$guiworld$flatTransform : recte$guiworld$transforms.get(warp));
            recte$guiworld$passWarp = warp;
        }
    }

    @ModifyVariable(method = "executeDraw", at = @At(value = "STORE", ordinal = 0))
    private ScreenRectangle recte$guiworld$warpScissor(ScreenRectangle scissor) {
        return scissor == null || recte$guiworld$drawWarp == null ? scissor
                : GuiWarps.scissor(recte$guiworld$drawWarp, scissor);
    }
}
