package cc.recte.fabric.terrain;

import cc.recte.module.impl.terrain.VolumetricWater;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Draws Realistic Water's Volumetric droplets: sphere impostors into a mask target that shares the scene's depth,
 * in batches, then one composite pass that turns the mask into a liquid surface over the main target.
 */
final class Droplets {
    private static final int PER_DRAW = 512;
    /** The DropletBatch block: the droplets, then camera right, camera up and the target size. */
    private static final int BATCH_BYTES = (PER_DRAW + 3) * 16;
    private static final RenderPipeline SURFACE = RenderPipeline.builder()
            .withLocation(TerrainRenderer.id("pipeline/terrain/droplet_surface"))
            .withVertexShader(TerrainRenderer.id("terrain/droplet_surface"))
            .withFragmentShader(TerrainRenderer.id("terrain/droplet_surface"))
            .withUniform("RecteMaterial", UniformType.UNIFORM_BUFFER)
            .withUniform("DropletBatch", UniformType.UNIFORM_BUFFER)
            .withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(true)
            .withCull(false)
            .build();
    private static final RenderPipeline COMPOSITE = RenderPipeline.builder()
            .withLocation(TerrainRenderer.id("pipeline/terrain/droplet_composite"))
            .withVertexShader("core/screenquad")
            .withFragmentShader(TerrainRenderer.id("terrain/droplet_composite"))
            .withUniform("RecteMaterial", UniformType.UNIFORM_BUFFER)
            .withSampler("SceneColor")
            .withSampler("SceneDepth")
            .withSampler("DropletMask")
            .withSampler("DropletDepth")
            .withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .build();
    private static final ByteBuffer UPLOAD = ByteBuffer.allocateDirect(BATCH_BYTES).order(ByteOrder.nativeOrder());
    private static TextureTarget mask;
    private static GpuBuffer batch;

    private Droplets() {
    }

    /** After translucent terrain, with the scene copied into {@code scene}. */
    static void draw(VolumetricWater droplets, SceneCopy scene, GpuBuffer uniforms, Matrix4f view) {
        Minecraft mc = Minecraft.getInstance();
        RenderTarget main = mc.getMainRenderTarget();
        GpuDevice device = RenderSystem.getDevice();
        if (mask == null || mask.width != main.width || mask.height != main.height) {
            close();
            mask = new TextureTarget("Recte volumetric water", main.width, main.height, true);
        }
        if (batch == null) {
            for (RenderPipeline pipeline : new RenderPipeline[]{SURFACE, COMPOSITE}) {
                if (!device.precompilePipeline(pipeline).isValid()) {
                    throw new IllegalStateException("Shaders of " + pipeline.getLocation() + " did not compile");
                }
            }
            batch = device.createBuffer(() -> "Recte volumetric droplets",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, BATCH_BYTES);
        }
        CommandEncoder encoder = device.createCommandEncoder();
        encoder.clearColorAndDepthTextures(mask.getColorTexture(), 0, mask.getDepthTexture(), 1.0);
        encoder.copyTextureToTexture(main.getDepthTexture(), mask.getDepthTexture(), 0, 0, 0, 0, 0, main.width,
                main.height);
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 eye = camera.position();
        float partialTicks = camera.getPartialTickTime();
        Matrix4f toWorld = new Matrix4f(view).invert();
        Vector3f right = toWorld.transformDirection(new Vector3f(1, 0, 0));
        Vector3f up = toWorld.transformDirection(new Vector3f(0, 1, 0));
        for (int start = 0; start < droplets.count(); start += PER_DRAW) {
            int count = Math.min(PER_DRAW, droplets.count() - start);
            UPLOAD.clear();
            for (int i = start; i < start + count; i++) {
                UPLOAD.putFloat((float) (droplets.lerpX(i, partialTicks) - eye.x))
                        .putFloat((float) (droplets.lerpY(i, partialTicks) - eye.y))
                        .putFloat((float) (droplets.lerpZ(i, partialTicks) - eye.z))
                        .putFloat((float) VolumetricWater.DROPLET_RADIUS);
            }
            UPLOAD.position(PER_DRAW * 16);
            UPLOAD.putFloat(right.x).putFloat(right.y).putFloat(right.z).putFloat(0);
            UPLOAD.putFloat(up.x).putFloat(up.y).putFloat(up.z).putFloat(0);
            UPLOAD.putFloat(main.width).putFloat(main.height).putFloat(0).putFloat(0);
            UPLOAD.flip();
            encoder.writeToBuffer(batch.slice(), UPLOAD);
            try (RenderPass pass = encoder.createRenderPass(() -> "Recte volumetric surface",
                    mask.getColorTextureView(), OptionalInt.empty(), mask.getDepthTextureView(), OptionalDouble.empty())) {
                pass.setPipeline(SURFACE);
                pass.setUniform("RecteMaterial", uniforms);
                pass.setUniform("DropletBatch", batch);
                pass.draw(0, 6 * count);
            }
        }
        try (RenderPass pass = encoder.createRenderPass(() -> "Recte volumetric water", main.getColorTextureView(),
                OptionalInt.empty())) {
            pass.setPipeline(COMPOSITE);
            pass.setUniform("RecteMaterial", uniforms);
            pass.bindTexture("SceneColor", scene.colorView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.bindTexture("SceneDepth", scene.depthView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            pass.bindTexture("DropletMask", mask.getColorTextureView(),
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            pass.bindTexture("DropletDepth", mask.getDepthTextureView(),
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            pass.draw(0, 3);
        }
    }

    static void close() {
        if (mask != null) {
            mask.destroyBuffers();
            mask = null;
        }
        if (batch != null) {
            batch.close();
            batch = null;
        }
    }
}
