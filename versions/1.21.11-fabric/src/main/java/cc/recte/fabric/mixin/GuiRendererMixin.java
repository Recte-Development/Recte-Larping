package cc.recte.fabric.mixin;

import cc.recte.fabric.platform.RegionBlur;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.TextureSetup;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Makes each Recte blur where its shape comes among the GUI's draws: a blur needs the framebuffer as the draws before
 * it left it, so those go out in a render pass of their own first.
 */
@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin {
    @Shadow
    @Final
    private List<?> draws;

    @Shadow
    private void executeDrawRange(Supplier<String> name, RenderTarget target, GpuBufferSlice fog,
                                  GpuBufferSlice transforms, GpuBuffer indices, VertexFormat.IndexType indexType,
                                  int from, int to) {
        throw new AssertionError();
    }

    @Inject(method = "executeDrawRange", at = @At("HEAD"), cancellable = true)
    private void recte$blurBeforeBlurredShapes(Supplier<String> name, RenderTarget target, GpuBufferSlice fog,
                                                GpuBufferSlice transforms, GpuBuffer indices,
                                                VertexFormat.IndexType indexType, int from, int to,
                                                CallbackInfo ci) {
        for (int i = from; i < to; i++) {
            TextureSetup textures = ((GuiRendererDrawAccessor) draws.get(i)).recte$textureSetup();
            if (RegionBlur.isWaiting(textures)) {
                ci.cancel();
                if (i > from) {
                    executeDrawRange(name, target, fog, transforms, indices, indexType, from, i);
                }
                RegionBlur.blur(textures, target);
                // The rest may hold more blurred shapes, which this method splits off in turn.
                executeDrawRange(name, target, fog, transforms, indices, indexType, i, to);
                return;
            }
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void recte$endBlurFrame(GpuBufferSlice fog, CallbackInfo ci) {
        RegionBlur.endFrame();
    }
}
