package cc.recte.fabric.world;

import cc.recte.Recte;
import cc.recte.module.impl.BlockOverlay;
import cc.recte.module.impl.world.BloomShaders;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import java.util.OptionalInt;

/**
 * Block Overlay's bloom: the glow ribbons go into a cleared target the size of the main one, depth tested against
 * the main depth so walls hide them, and {@link BloomShaders}' passes blur that target and add it over the scene.
 */
public final class OverlayBloom {
    private static final Identifier BLUR_HORIZONTAL = id("world/bloom_blur_horizontal");
    private static final Identifier BLUR_VERTICAL = id("world/bloom_blur_vertical");
    private static final Identifier COMPOSITE = id("world/bloom_composite");
    private static final RenderType GLOW = RenderType.create(Recte.MOD_ID + "_block_overlay_glow",
            RenderSetup.builder(RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                            .withLocation(id("pipeline/block_overlay_glow"))
                            .withBlend(BlendFunction.LIGHTNING)
                            .withCull(false)
                            .build())
                    .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
                    .createRenderSetup());
    private static final RenderPipeline HORIZONTAL = pass("block_overlay_bloom_horizontal", BLUR_HORIZONTAL, null);
    private static final RenderPipeline VERTICAL = pass("block_overlay_bloom_vertical", BLUR_VERTICAL, null);
    private static final RenderPipeline ADD = pass("block_overlay_bloom_add", COMPOSITE, BlendFunction.ADDITIVE);

    private static Target glow;
    /** Per blur level, the horizontal pass's target and then the vertical pass's, which holds the level. */
    private static final Target[][] levels = new Target[BloomShaders.LEVELS][2];

    private OverlayBloom() {
    }

    /** Draws the bloom of the overlay's current box, seen from the camera position of this frame. */
    public static void draw(BlockOverlay overlay, Vec3 camera) {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        GpuTextureView color = main.getColorTextureView();
        GpuDevice device = RenderSystem.getDevice();
        if (color == null || main.getDepthTextureView() == null || !compiled(device, HORIZONTAL)
                || !compiled(device, VERTICAL) || !compiled(device, ADD)) {
            return;
        }
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,
                DefaultVertexFormat.POSITION_COLOR);
        overlay.emitGlow((x, y, z, argb) -> builder.addVertex((float) (x - camera.x), (float) (y - camera.y),
                (float) (z - camera.z)).setColor(argb), camera.x, camera.y, camera.z);
        MeshData mesh = builder.build();
        if (mesh == null) {
            return;
        }
        resize(device, main.width, main.height);
        CommandEncoder encoder = device.createCommandEncoder();
        encoder.clearColorTexture(glow.texture, 0);
        // The glow keeps the main target's depth attachment, so it is depth tested like the outline itself.
        GpuTextureView output = RenderSystem.outputColorTextureOverride;
        RenderSystem.outputColorTextureOverride = glow.view;
        try {
            GLOW.draw(mesh);
        } finally {
            RenderSystem.outputColorTextureOverride = output;
        }
        Target source = glow;
        for (Target[] level : levels) {
            blit(encoder, HORIZONTAL, source, level[0].view);
            blit(encoder, VERTICAL, level[0], level[1].view);
            blit(encoder, ADD, level[1], color);
            source = level[1];
        }
    }

    public static void release() {
        if (glow == null) {
            return;
        }
        glow.close();
        glow = null;
        for (Target[] level : levels) {
            level[0].close();
            level[1].close();
            level[0] = null;
            level[1] = null;
        }
    }

    private static void resize(GpuDevice device, int width, int height) {
        if (glow != null && glow.texture.getWidth(0) == width && glow.texture.getHeight(0) == height) {
            return;
        }
        release();
        glow = new Target(device, width, height);
        for (int i = 0; i < levels.length; i++) {
            int divisor = BloomShaders.DOWNSAMPLE << i;
            int levelWidth = Math.max(1, width / divisor);
            int levelHeight = Math.max(1, height / divisor);
            levels[i][0] = new Target(device, levelWidth, levelHeight);
            levels[i][1] = new Target(device, levelWidth, levelHeight);
        }
    }

    private static void blit(CommandEncoder encoder, RenderPipeline pipeline, Target source, GpuTextureView output) {
        try (RenderPass pass = encoder.createRenderPass(() -> "Recte block overlay bloom", output,
                OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            pass.bindTexture("Source", source.view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.draw(0, 3);
        }
    }

    /** The device logs compile errors; a pipeline that failed to compile stays skipped until resources reload. */
    private static boolean compiled(GpuDevice device, RenderPipeline pipeline) {
        return device.precompilePipeline(pipeline, OverlayBloom::shaderSource).isValid();
    }

    private static String shaderSource(Identifier id, ShaderType type) {
        if (id.equals(BLUR_HORIZONTAL)) {
            return BloomShaders.CORE_BLUR_HORIZONTAL;
        }
        if (id.equals(BLUR_VERTICAL)) {
            return BloomShaders.CORE_BLUR_VERTICAL;
        }
        if (id.equals(COMPOSITE)) {
            return BloomShaders.CORE_COMPOSITE;
        }
        return Minecraft.getInstance().getShaderManager().getShader(id, type);
    }

    private static RenderPipeline pass(String name, Identifier fragment, BlendFunction blend) {
        RenderPipeline.Builder builder = RenderPipeline.builder()
                .withLocation(id("pipeline/" + name))
                .withVertexShader("core/screenquad")
                .withFragmentShader(fragment)
                .withSampler("Source")
                .withDepthWrite(false)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES);
        if (blend != null) {
            builder.withBlend(blend).withColorWrite(true, false);
        }
        return builder.build();
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Recte.MOD_ID, path);
    }

    private static final class Target {
        final GpuTexture texture;
        final GpuTextureView view;

        Target(GpuDevice device, int width, int height) {
            texture = device.createTexture(() -> "Recte block overlay bloom",
                    GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8,
                    width, height, 1, 1);
            view = device.createTextureView(texture);
        }

        void close() {
            view.close();
            texture.close();
        }
    }
}
