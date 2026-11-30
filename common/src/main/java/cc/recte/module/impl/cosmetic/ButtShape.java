package cc.recte.module.impl.cosmetic;

import cc.recte.module.impl.cosmetic.ShapeCube.Face;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * The butt: per cheek a stepped dome of four boxes on the body's back face, 0.5 pixels above its bottom, turned 8
 * degrees outward. It is built at twice the model's resolution in space and texture, so every face maps half-pixel
 * cells of one 4 by 4 pixel patch at the top of the leg's back and stays continuous with it; each face is its own
 * cube with its own texture origin. A cheek part draws at {@link #scale} of its half-pixel coordinates.
 */
public final class ButtShape {
    /** Where each cheek sits, in the body's frame. */
    public static final float PIVOT_Y = 11.5f;
    public static final float PIVOT_Z = 2f;
    /** The left cheek turns outward about y by this, the right one by minus it. */
    public static final float YAW = (float) Math.toRadians(8.0);
    /** The left cheek's boxes as x0, x1, y0, y1, z0, z1 in half pixels; the right cheek mirrors x. */
    private static final int[][] ROWS = {{1, 9, 2, 6, -1, 2}, {3, 7, 0, 8, -1, 2}, {2, 8, 1, 7, 1, 4},
            {3, 7, 2, 6, 3, 5}};
    private static final Face[] BASE_FACES = {Face.SOUTH, Face.NORTH, Face.WEST, Face.EAST, Face.DOWN, Face.UP};
    /** The boxes stacked behind the first two start inside them, so they draw no front face. */
    private static final Face[] STACKED_FACES = {Face.SOUTH, Face.WEST, Face.EAST, Face.DOWN, Face.UP};
    /** The rows span 0 to 8 half pixels in y; moved up by this they centre on the pivot. */
    private static final int CENTRE_Y = 4;
    /** The texture patch's size in half pixels. */
    private static final int PATCH = 8;
    private static final float CAPE_MARGIN = 0.35f;

    /** What a pair of cheeks is cut from: a texture patch per side, and how far it grows, in half pixels. */
    public enum Profile {
        /** The top of each leg's back face. */
        SKIN(0f, 24, 40, 56, 104, 64),
        /** The top of each pants layer's back face. */
        PANTS(0.5f, 24, 72, 24, 104, 64),
        /** The top of the leggings' leg back face, shared by both sides. */
        LEGGINGS(1f, 24, 40, 24, 40, 32),
        /** The chestplate body's back face, its right and left halves. */
        CHESTPLATE(2f, 72, 48, 64, 48, 32);

        final float grow;
        final int rightU;
        final int rightV;
        final int leftU;
        final int leftV;
        final int textureHeight;

        Profile(float grow, int rightU, int rightV, int leftU, int leftV, int textureHeight) {
            this.grow = grow;
            this.rightU = rightU;
            this.rightV = rightV;
            this.leftU = leftU;
            this.leftV = leftV;
            this.textureHeight = textureHeight;
        }
    }

    private ButtShape() {
    }

    /** One cheek's cubes in half pixels, in its own frame. */
    public static List<ShapeCube> cheek(Profile profile, boolean right) {
        int u = right ? profile.rightU : profile.leftU;
        int v = right ? profile.rightV : profile.leftV;
        List<ShapeCube> cubes = new ArrayList<ShapeCube>();
        for (int row = 0; row < ROWS.length; row++) {
            int[] box = ROWS[row];
            int minX = right ? -box[1] : box[0];
            int maxX = right ? -box[0] : box[1];
            int width = box[1] - box[0];
            int height = box[3] - box[2];
            int depth = box[5] - box[4];
            // The back face runs across the patch as the leg's back face runs across the leg, so the texture
            // continues from one to the other.
            int backU = u + (right ? -1 : 9) - maxX;
            int backV = v + box[2];
            for (Face face : row < 2 ? BASE_FACES : STACKED_FACES) {
                int faceU;
                int faceV;
                switch (face) {
                    case SOUTH:
                        faceU = backU - 2 * depth - width;
                        faceV = backV - depth;
                        break;
                    case NORTH:
                        faceU = backU - depth;
                        faceV = backV - depth;
                        break;
                    case WEST:
                        faceU = clamp(backU + width, u, u + PATCH - depth);
                        faceV = backV - depth;
                        break;
                    case EAST:
                        faceU = clamp(backU - depth, u, u + PATCH - depth) - depth - width;
                        faceV = backV - depth;
                        break;
                    case DOWN:
                        faceU = backU - depth;
                        faceV = clamp(backV, v, v + PATCH - depth);
                        break;
                    case UP:
                        faceU = backU - depth - width;
                        faceV = clamp(v + box[3], v, v + PATCH - depth);
                        break;
                    default:
                        throw new IllegalArgumentException(face.name());
                }
                cubes.add(new ShapeCube(faceU, faceV, minX, box[2] - CENTRE_Y, box[4], width, height, depth,
                        profile.grow, EnumSet.of(face), 128f, 2f * profile.textureHeight));
            }
        }
        return cubes;
    }

    /** A cheek part's scale for the butt size. */
    public static float scale(float size) {
        return 0.5f * size;
    }

    /** The cheeks' y offset in the body for a frame. */
    public static float offsetY(float[] motion) {
        return -motion[JigglePhysics.BUTT_BOUNCE];
    }

    /** The cheeks' z offset in the body for a frame: they sway freely forward, less far back. */
    public static float offsetZ(float[] motion, float size) {
        return Math.min(-motion[JigglePhysics.BUTT_SWAY], 0.45f * size);
    }

    /** A cheek's x rotation for a frame, following part of its leg's. */
    public static float pitch(float[] motion, float legPitch) {
        return motion[JigglePhysics.LEG_FOLLOW] * legPitch;
    }

    /**
     * The pitch in degrees a cape hanging from (hingeY, hingeZ) in the body's frame needs to pass behind the butt's
     * back corners, allowing for its thickness. The butt counts with its outermost layer for the equipment worn and
     * each cheek turned as far as the legs swing; walkPosition and walkSpeed are vanilla's interpolated walk animation
     * values.
     */
    public static float capeClearance(float size, boolean chestItem, boolean legsItem, float[] motion,
                                      float walkPosition, float walkSpeed, float hingeY, float hingeZ) {
        float grow = chestItem ? Profile.CHESTPLATE.grow : legsItem ? Profile.LEGGINGS.grow : Profile.PANTS.grow;
        float legSwing = Math.abs((float) Math.cos(walkPosition * 0.6662f)) * 1.4f * Math.min(1.0f, walkSpeed);
        float turn = motion[JigglePhysics.LEG_FOLLOW] * legSwing;
        float scale = scale(size);
        float yawSin = (float) Math.sin(YAW);
        float yawCos = (float) Math.cos(YAW);
        double best = 0.0;
        // The right cheek's back corners at both turns cover the mirrored left cheek too.
        for (int[] box : ROWS) {
            for (float pitch : new float[] {turn, -turn}) {
                float pitchCos = (float) Math.cos(pitch);
                float pitchSin = (float) Math.sin(pitch);
                for (float cornerX : new float[] {-(box[1] + grow), -(box[0] - grow)}) {
                    for (float cornerY : new float[] {box[2] - grow - CENTRE_Y, box[3] + grow - CENTRE_Y}) {
                        float x = cornerX * scale;
                        float y = cornerY * scale;
                        float z = (box[5] + grow) * scale;
                        float pitchedY = y * pitchCos - z * pitchSin;
                        float pitchedZ = y * pitchSin + z * pitchCos;
                        float turnedZ = x * yawSin + pitchedZ * yawCos;
                        float bodyY = PIVOT_Y - motion[JigglePhysics.BUTT_BOUNCE] + pitchedY;
                        float bodyZ = PIVOT_Z - motion[JigglePhysics.BUTT_SWAY] + turnedZ;
                        best = Math.max(best,
                                Math.toDegrees(Math.atan2(bodyZ - hingeZ + CAPE_MARGIN, bodyY - hingeY)));
                    }
                }
            }
        }
        return (float) best;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
