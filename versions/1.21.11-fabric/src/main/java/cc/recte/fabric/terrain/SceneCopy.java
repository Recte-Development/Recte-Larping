package cc.recte.fabric.terrain;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;

/** A copy of the main target's color and depth, for passes that read the scene while drawing over it. */
final class SceneCopy {
    GpuTextureView colorView;
    GpuTextureView depthView;
    /** Copied during the current frame. */
    boolean captured;
    private GpuTexture color;
    private GpuTexture depth;

    void copy(RenderTarget target) {
        GpuTexture sourceColor = target.getColorTexture();
        GpuTexture sourceDepth = target.getDepthTexture();
        if (sourceColor == null || sourceDepth == null) {
            throw new IllegalStateException("The main render target has no color or depth texture to copy");
        }
        int width = target.width;
        int height = target.height;
        GpuDevice device = RenderSystem.getDevice();
        if (color == null || color.getWidth(0) != width || color.getHeight(0) != height
                || color.getFormat() != sourceColor.getFormat() || depth.getFormat() != sourceDepth.getFormat()) {
            close();
            int usage = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING;
            color = device.createTexture(() -> "Recte terrain scene color", usage, sourceColor.getFormat(), width,
                    height, 1, 1);
            depth = device.createTexture(() -> "Recte terrain scene depth", usage, sourceDepth.getFormat(), width,
                    height, 1, 1);
            colorView = device.createTextureView(color);
            depthView = device.createTextureView(depth);
        }
        CommandEncoder encoder = device.createCommandEncoder();
        encoder.copyTextureToTexture(sourceColor, color, 0, 0, 0, 0, 0, width, height);
        encoder.copyTextureToTexture(sourceDepth, depth, 0, 0, 0, 0, 0, width, height);
        captured = true;
    }

    void close() {
        captured = false;
        if (colorView != null) {
            colorView.close();
            depthView.close();
            color.close();
            depth.close();
            colorView = null;
            depthView = null;
            color = null;
            depth = null;
        }
    }
}
