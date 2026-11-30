package cc.recte.fabric.terrain;

import cc.recte.Recte;
import cc.recte.module.impl.SnowGround;
import cc.recte.module.impl.terrain.SnowSimulation;
import cc.recte.module.impl.world.EnabledModules;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

/** Draws Snow Ground's falling flakes as camera-facing crystals, depth tested against the scene. */
final class Snowfall {
    private static final RenderType FLAKES = RenderType.create(Recte.MOD_ID + "_snowflakes",
            RenderSetup.builder(RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                            .withLocation(TerrainRenderer.id("pipeline/terrain/snowflakes"))
                            .withVertexShader("core/position_tex_color")
                            .withFragmentShader(TerrainRenderer.id("terrain/snowflake"))
                            .withBlend(BlendFunction.TRANSLUCENT)
                            .withDepthWrite(false)
                            .withCull(false)
                            .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
                            .build())
                    .bufferSize(RenderType.SMALL_BUFFER_SIZE)
                    .sortOnUpload()
                    .createRenderSetup());

    private Snowfall() {
    }

    /** In the main pass's end, where vertices are relative to the camera and the model-view only rotates. */
    static void draw(MultiBufferSource consumers) {
        SnowGround snow = EnabledModules.get(SnowGround.class);
        if (snow == null || !snow.snowfallActive()) {
            return;
        }
        SnowSimulation flakes = snow.simulation();
        if (flakes.visibleCount() == 0) {
            return;
        }
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 eye = camera.position();
        Vector3fc left = camera.leftVector();
        Vector3fc up = camera.upVector();
        VertexConsumer buffer = consumers.getBuffer(FLAKES);
        for (int i = 0; i < flakes.visibleCount(); i++) {
            double cos = Math.cos(flakes.rotation(i));
            double sin = Math.sin(flakes.rotation(i));
            double size = flakes.size(i);
            float x = (float) (flakes.x(i) - eye.x);
            float y = (float) (flakes.y(i) - eye.y);
            float z = (float) (flakes.z(i) - eye.z);
            int argb = flakes.argb(i);
            for (int corner = 0; corner < 4; corner++) {
                int across = corner == 0 || corner == 3 ? -1 : 1;
                int down = corner < 2 ? -1 : 1;
                float a = (float) ((across * cos - down * sin) * size);
                float b = (float) ((across * sin + down * cos) * size);
                buffer.addVertex(x - left.x() * a + up.x() * b, y - left.y() * a + up.y() * b,
                                z - left.z() * a + up.z() * b)
                        .setUv((across + 1) * 0.5f, (down + 1) * 0.5f)
                        .setColor(argb);
            }
        }
    }
}
