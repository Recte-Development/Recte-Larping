package cc.recte.module.impl.cosmetic;

import java.util.List;
import java.util.Set;

/**
 * A box of a body shape in model space (pixels, y down, the model facing -z) that draws only some of its faces,
 * each cut from the texture where vanilla's box layout puts it. Unlike a vanilla box its sizes may be fractional.
 */
public final class ShapeCube {
    /** Named as vanilla's directions: DOWN faces -y, the top on screen, and NORTH the front. */
    public enum Face {
        DOWN, UP, WEST, NORTH, EAST, SOUTH
    }

    /** Floats per vertex in a {@link #mesh}: x, y, z, u, v, nx, ny, nz. */
    public static final int VERTEX_SIZE = 8;

    /** Each face's corners in vanilla's order. Corner bits: 1 is the box's +x side, 2 its +y side, 4 its +z side. */
    private static final int[][] CORNERS = {{5, 4, 0, 1}, {3, 2, 6, 7}, {0, 4, 6, 2}, {1, 0, 2, 3}, {5, 1, 3, 7},
            {4, 5, 7, 6}};
    private static final float[][] NORMALS = {{0, -1, 0}, {0, 1, 0}, {-1, 0, 0}, {0, 0, -1}, {1, 0, 0}, {0, 0, 1}};

    public final int u;
    public final int v;
    public final float x;
    public final float y;
    public final float z;
    public final float width;
    public final float height;
    public final float depth;
    /** Pixels the box grows by on every side; the texture layout keeps the ungrown size. */
    public final float grow;
    public final Set<Face> faces;
    public final float textureWidth;
    public final float textureHeight;

    ShapeCube(int u, int v, float x, float y, float z, float width, float height, float depth, float grow,
              Set<Face> faces, float textureWidth, float textureHeight) {
        this.u = u;
        this.v = v;
        this.x = x;
        this.y = y;
        this.z = z;
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.grow = grow;
        this.faces = faces;
        this.textureWidth = textureWidth;
        this.textureHeight = textureHeight;
    }

    /**
     * The cubes' faces as quads, {@link #VERTEX_SIZE} floats per vertex: positions in pixels, texture coordinates
     * from 0 to 1 and the outward unit normal, as vanilla's box faces have them.
     */
    public static float[] mesh(List<ShapeCube> cubes) {
        int faceCount = 0;
        for (ShapeCube cube : cubes) {
            faceCount += cube.faces.size();
        }
        float[] mesh = new float[faceCount * 4 * VERTEX_SIZE];
        int at = 0;
        for (ShapeCube cube : cubes) {
            for (Face face : Face.values()) {
                if (cube.faces.contains(face)) {
                    at = cube.writeFace(face, mesh, at);
                }
            }
        }
        return mesh;
    }

    private int writeFace(Face face, float[] mesh, int at) {
        // Vanilla's box layout: a depth-tall row with DOWN and UP after a depth-wide gap, then a height-tall row
        // with WEST, NORTH, EAST and SOUTH.
        float u0 = u;
        float u1 = u + depth;
        float u2 = u1 + width;
        float u3 = u2 + width;
        float u4 = u2 + depth;
        float u5 = u4 + width;
        float v0 = v;
        float v1 = v + depth;
        float v2 = v1 + height;
        // The face's texture rectangle: corner 0 takes (ub, va), then (ua, va), (ua, vb) and (ub, vb).
        float ua;
        float va;
        float ub;
        float vb;
        switch (face) {
            case DOWN:
                ua = u1;
                va = v0;
                ub = u2;
                vb = v1;
                break;
            case UP:
                ua = u2;
                va = v1;
                ub = u3;
                vb = v0;
                break;
            case WEST:
                ua = u0;
                va = v1;
                ub = u1;
                vb = v2;
                break;
            case NORTH:
                ua = u1;
                va = v1;
                ub = u2;
                vb = v2;
                break;
            case EAST:
                ua = u2;
                va = v1;
                ub = u4;
                vb = v2;
                break;
            case SOUTH:
                ua = u4;
                va = v1;
                ub = u5;
                vb = v2;
                break;
            default:
                throw new IllegalArgumentException(face.name());
        }
        float[] cornerU = {ub, ua, ua, ub};
        float[] cornerV = {va, va, vb, vb};
        int[] corners = CORNERS[face.ordinal()];
        float[] normal = NORMALS[face.ordinal()];
        for (int i = 0; i < 4; i++) {
            int corner = corners[i];
            mesh[at++] = (corner & 1) == 0 ? x - grow : x + width + grow;
            mesh[at++] = (corner & 2) == 0 ? y - grow : y + height + grow;
            mesh[at++] = (corner & 4) == 0 ? z - grow : z + depth + grow;
            mesh[at++] = cornerU[i] / textureWidth;
            mesh[at++] = cornerV[i] / textureHeight;
            mesh[at++] = normal[0];
            mesh[at++] = normal[1];
            mesh[at++] = normal[2];
        }
        return at;
    }
}
