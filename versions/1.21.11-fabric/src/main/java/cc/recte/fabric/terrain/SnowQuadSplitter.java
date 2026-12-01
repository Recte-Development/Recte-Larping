package cc.recte.fabric.terrain;

import cc.recte.module.impl.terrain.BlockTagger;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Wraps a chunk layer's buffer for one snowy block and splits its sky-lit top faces into a grid of smaller quads,
 * so drift relief bends them between block corners. Every other call passes straight through.
 */
final class SnowQuadSplitter implements VertexConsumer {
    private final VertexConsumer output;
    private final BlockTagger tagger;
    private final float blockY;
    private final float[] heights = new float[4];

    SnowQuadSplitter(VertexConsumer output, BlockTagger tagger, float blockY) {
        this.output = output;
        this.tagger = tagger;
        this.blockY = blockY;
    }

    @Override
    public void putBulkData(PoseStack.Pose pose, BakedQuad quad, float[] brightness, float red, float green,
                            float blue, float alpha, int[] lightmap, int overlay) {
        int sky = 0;
        for (int i = 0; i < 4; i++) {
            heights[i] = quad.position(i).y();
            sky = Math.max(sky, lightmap[i] >>> 16 & 0xFFFF);
        }
        int cells = tagger.snowCells(blockY, heights, quad.direction() == Direction.DOWN, sky);
        if (cells == 0) {
            output.putBulkData(pose, quad, brightness, red, green, blue, alpha, lightmap, overlay);
            return;
        }
        Vector3fc p0 = quad.position0();
        Vector3fc p1 = quad.position1();
        Vector3fc p2 = quad.position2();
        Vector3fc p3 = quad.position3();
        int across = spansHorizontally(p0, p1) ? cells : 1;
        int along = spansHorizontally(p0, p3) ? cells : 1;
        float[] cellBrightness = new float[4];
        int[] cellLight = new int[4];
        Vector3f[] corners = new Vector3f[4];
        long[] uvs = new long[4];
        for (int v = 0; v < along; v++) {
            for (int u = 0; u < across; u++) {
                float s0 = (float) u / across;
                float s1 = (float) (u + 1) / across;
                float t0 = (float) v / along;
                float t1 = (float) (v + 1) / along;
                float[] s = {s0, s1, s1, s0};
                float[] t = {t0, t0, t1, t1};
                for (int k = 0; k < 4; k++) {
                    corners[k] = new Vector3f(lerp(p0.x(), p1.x(), p2.x(), p3.x(), s[k], t[k]),
                            lerp(p0.y(), p1.y(), p2.y(), p3.y(), s[k], t[k]),
                            lerp(p0.z(), p1.z(), p2.z(), p3.z(), s[k], t[k]));
                    uvs[k] = UVPair.pack(uv(quad, s[k], t[k], true), uv(quad, s[k], t[k], false));
                    cellBrightness[k] = lerp(brightness[0], brightness[1], brightness[2], brightness[3], s[k], t[k]);
                    cellLight[k] = light(lightmap, s[k], t[k]);
                }
                BakedQuad cell = new BakedQuad(corners[0], corners[1], corners[2], corners[3], uvs[0], uvs[1], uvs[2],
                        uvs[3], quad.tintIndex(), quad.direction(), quad.sprite(), quad.shade(), quad.lightEmission());
                output.putBulkData(pose, cell, cellBrightness, red, green, blue, alpha, cellLight, overlay);
            }
        }
    }

    private static boolean spansHorizontally(Vector3fc a, Vector3fc b) {
        return Math.abs(a.x() - b.x()) + Math.abs(a.z() - b.z()) > 1.0E-5f;
    }

    /** Interpolates over the quad's two triangles, split along the 0-2 diagonal like its rendering. */
    private static float lerp(float a, float b, float c, float d, float s, float t) {
        return s >= t ? a + (b - a) * (s - t) + (c - a) * t : a + (c - a) * s + (d - a) * (t - s);
    }

    private static float uv(BakedQuad quad, float s, float t, boolean u) {
        float[] values = new float[4];
        for (int i = 0; i < 4; i++) {
            long packed = quad.packedUV(i);
            values[i] = u ? UVPair.unpackU(packed) : UVPair.unpackV(packed);
        }
        return lerp(values[0], values[1], values[2], values[3], s, t);
    }

    /** Interpolates the block and sky halves of packed light separately. */
    private static int light(int[] lightmap, float s, float t) {
        int packed = 0;
        for (int shift = 0; shift <= 16; shift += 16) {
            float value = lerp(lightmap[0] >>> shift & 0xFFFF, lightmap[1] >>> shift & 0xFFFF,
                    lightmap[2] >>> shift & 0xFFFF, lightmap[3] >>> shift & 0xFFFF, s, t);
            packed |= Math.max(0, Math.min(240, Math.round(value))) << shift;
        }
        return packed;
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        output.addVertex(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer setColor(int red, int green, int blue, int alpha) {
        output.setColor(red, green, blue, alpha);
        return this;
    }

    @Override
    public VertexConsumer setColor(int argb) {
        output.setColor(argb);
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        output.setUv(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        output.setUv1(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        output.setUv2(u, v);
        return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        output.setNormal(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer setLineWidth(float width) {
        output.setLineWidth(width);
        return this;
    }

    @Override
    public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light,
                          float normalX, float normalY, float normalZ) {
        output.addVertex(x, y, z, color, u, v, overlay, light, normalX, normalY, normalZ);
    }
}
