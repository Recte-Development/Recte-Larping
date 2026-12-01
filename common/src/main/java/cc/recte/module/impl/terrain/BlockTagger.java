package cc.recte.module.impl.terrain;

import java.util.Arrays;

/**
 * The tags of the block a meshing thread is writing: set before the block's vertices, applied to each of them, and
 * cleared after. Coordinates share the mesh's frame (section- or chunk-relative). Foliage wins over snow.
 */
public final class BlockTagger {
    /** Snowy neighbors reach this far above a block's top and still pin its corners, in blocks. */
    public static final float PIN_REACH = 0.55f;

    private VertexTags.Kind kind = VertexTags.Kind.NONE;
    private float foliageY;
    private float treeHeight;
    private boolean upper;

    private boolean snow;
    private float snowX;
    private float snowZ;
    private float snowTop;
    private boolean snowSolid;
    /** Neighbor collision boxes beside the top face, as min x, min z, max x, max z relative to the block. */
    private float[] blockers = new float[32];
    private int blockerCount;

    public void clear() {
        kind = VertexTags.Kind.NONE;
        snow = false;
        blockerCount = 0;
    }

    /** True when the current block has a tag to apply. */
    public boolean isSet() {
        return kind != VertexTags.Kind.NONE || snow;
    }

    /** Foliage of a kind the settings sway; {@code blockY} is the block's bottom. */
    public void foliage(VertexTags.Kind kind, float blockY, float treeHeight, boolean upper) {
        this.kind = kind;
        this.foliageY = blockY;
        this.treeHeight = treeHeight;
        this.upper = upper;
    }

    /**
     * Snow on a block whose collision shape tops out at {@code top}; {@link Float#POSITIVE_INFINITY} when a sturdy
     * block covers it, which leaves only side snow. {@code solid} is false for blocks drawn in a cutout layer.
     */
    public void snow(float blockX, float blockZ, float top, boolean solid) {
        snow = true;
        snowX = blockX;
        snowZ = blockZ;
        snowTop = top;
        snowSolid = solid;
        blockerCount = 0;
    }

    /** A neighbor's collision box that rises beside the snowy top, relative to the block, in block units. */
    public void blocker(double minX, double minZ, double maxX, double maxZ) {
        if (blockerCount * 4 == blockers.length) {
            blockers = Arrays.copyOf(blockers, blockers.length * 2);
        }
        int i = blockerCount++ * 4;
        blockers[i] = (float) minX;
        blockers[i + 1] = (float) minZ;
        blockers[i + 2] = (float) maxX;
        blockers[i + 3] = (float) maxZ;
    }

    /** The color with this block's tag for a vertex at x, y, z, or the color unchanged. */
    public int tag(int color, float x, float y, float z) {
        if (kind != VertexTags.Kind.NONE) {
            int code = VertexTags.foliage(kind, foliageY, treeHeight, upper, y);
            return code < 0 ? color : VertexTags.withTag(color, code);
        }
        if (!snow) {
            return color;
        }
        int code = VertexTags.SNOW_SIDE;
        if (y >= snowTop - 0.001f) {
            code = VertexTags.SNOW_TOP;
            float localX = x - snowX;
            float localZ = z - snowZ;
            for (int i = 0; i < blockerCount * 4; i += 4) {
                if (localX >= blockers[i] - 0.001f && localX <= blockers[i + 2] + 0.001f
                        && localZ >= blockers[i + 1] - 0.001f && localZ <= blockers[i + 3] + 0.001f) {
                    code = VertexTags.SNOW_PINNED;
                    break;
                }
            }
        }
        return VertexTags.withTag(color, code);
    }

    /** True when the block has an uncovered snowy top on a solid layer, the faces {@link #snowCells} may split. */
    public boolean snowsOnTop() {
        return snow && kind == VertexTags.Kind.NONE && snowSolid && !Float.isInfinite(snowTop);
    }

    /**
     * How many cells along each edge a quad of this block is split into so drift relief can bend it: the snow
     * cells for an upward face of a solid, uncovered, sky-lit block whose top edge reaches the snow top, else 0.
     *
     * @param vertexYs the quad's four vertex heights relative to the block's bottom
     * @param skyLight the brightest sky light among its vertices, vanilla's 0..240 scale
     */
    public int snowCells(float blockY, float[] vertexYs, boolean facesDown, int skyLight) {
        if (!snow || kind != VertexTags.Kind.NONE || !snowSolid || facesDown || Float.isInfinite(snowTop)) {
            return 0;
        }
        int onTop = 0;
        for (float y : vertexYs) {
            if (Math.abs(y + blockY - snowTop) < 0.001f) {
                onTop++;
            }
        }
        return onTop >= 2 && skyLight >= 224 ? TerrainMaterials.snowCells() : 0;
    }
}
