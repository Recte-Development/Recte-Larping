package cc.recte.module.impl.cosmetic;

import cc.recte.module.impl.cosmetic.ShapeCube.Face;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * The boobs at one size. Each breast is a box hanging from the chest front 2 pixels below the shoulders and running
 * down it, pitched so its lower edge stands out, deep enough to reach back into the body. It is two cubes of the
 * same size, one showing the front and sides and one the underside, each cut from where that face continues the
 * body's texture. Model pixels and radians.
 */
public final class ChestShape {
    /** Where each breast hangs, in its carrier's frame. */
    public static final float PIVOT_Y = 2f;
    public static final float PIVOT_Z = -2f;
    /** The body's front texture column at x = 0: its front strip starts at u 20, for x = -4. */
    private static final int FRONT_U = 24;
    private static final float MAX_SPLAY = (float) Math.toRadians(6.0);
    private static final float MAX_PITCH_CHANGE = 0.12f;
    private static final float OVERLAP = 0.05f;
    private static final Set<Face> FRONT_AND_SIDES = EnumSet.of(Face.NORTH, Face.WEST, Face.EAST);
    private static final Set<Face> UNDERSIDE = EnumSet.of(Face.UP);

    /** A model part that carries breasts, with the texture they are cut from. */
    public enum Carrier {
        /** The player model's body: a breast each side. */
        SKIN(0f, 20, 64, true),
        /** The jacket layer over the body. */
        JACKET(0.25f, 36, 64, true),
        /** A chestplate's body: one plate over both breasts. */
        CHESTPLATE(1f, 20, 32, false);

        final float grow;
        final int textureV;
        final int textureHeight;
        final boolean pair;

        Carrier(float grow, int textureV, int textureHeight, boolean pair) {
            this.grow = grow;
            this.textureV = textureV;
            this.textureHeight = textureHeight;
            this.pair = pair;
        }
    }

    public final float size;
    /** Each breast's length down the chest. */
    public final float slope;
    /** How far the lower edge stands out from the chest at rest. */
    public final float protrusion;
    /** The rest pitch; breasts turn by minus this about x. */
    public final float tilt;
    /** The texture layout's depth, a whole number of pixels. */
    public final int depth;
    /** The z scale that makes the drawn depth deep enough to meet the chest at full lift. */
    public final float depthScale;
    /** How far each breast turns outward about y. */
    public final float splay;
    /** How far a bounce may raise the lower edge, and how far it may fall back, keeping the back inside the body. */
    public final float lift;
    public final float droop;

    /** Size runs from 0.5 to 2.5. */
    public ChestShape(float size) {
        this.size = size;
        slope = 5.0f * (float) Math.pow(size, 0.45);
        protrusion = 1.7f * (float) Math.pow(size, 0.73);
        tilt = (float) Math.asin(Math.min(1.0f, protrusion / slope));
        splay = MAX_SPLAY * Math.min(1.0f, size);
        // The deepest box whose outer back corner, turned by the splay, stays inside the body's back face: the body
        // is 4 deep and reaches out to x 4, both grown 0.25 by the jacket, less margins.
        float maxDepth = (4.19f - 4.25f * (float) Math.sin(splay)) / (float) Math.cos(splay)
                - 0.25f * (float) Math.sqrt(2.0);
        float spare = Math.max(0.0f, maxDepth / (float) Math.cos(tilt) - OVERLAP - slope * (float) Math.tan(tilt));
        lift = clamp((float) Math.atan(Math.tan(tilt) + spare / (2.0f * slope)) - tilt, 0.0f, MAX_PITCH_CHANGE);
        float drawnDepth = slope * (float) Math.tan(tilt + lift) + OVERLAP;
        droop = drawnDepth <= maxDepth ? MAX_PITCH_CHANGE
                : clamp(tilt - (float) Math.acos(maxDepth / drawnDepth), 0.0f, MAX_PITCH_CHANGE);
        depth = Math.max(1, (int) Math.ceil(drawnDepth - 1.0e-4f));
        depthScale = drawnDepth / depth;
    }

    /** The carrier's breasts, right then left, or its one plate. */
    public List<Breast> breasts(Carrier carrier) {
        if (!carrier.pair) {
            return Collections.singletonList(new Breast(0f, cubes(-4, 8, carrier)));
        }
        return Arrays.asList(new Breast(splay, cubes(-4, 4, carrier)), new Breast(-splay, cubes(0, 4, carrier)));
    }

    /** A breast's x rotation for a frame: its rest pitch, changed by the chest's bounce and sway within limits. */
    public float pitch(float[] motion) {
        float change = -(motion[JigglePhysics.CHEST_BOUNCE] * 0.05f + motion[JigglePhysics.CHEST_SWAY] * 0.2f);
        return -tilt + clamp(change, -lift, droop);
    }

    /** The breasts' y offset in their carrier for a frame: up as the chest bounces up. */
    public static float offsetY(float[] motion) {
        return -motion[JigglePhysics.CHEST_BOUNCE];
    }

    /** The front strip continues the body's from 2 pixels below the neck; the underside repeats its last rows. */
    private List<ShapeCube> cubes(int x0, int width, Carrier carrier) {
        int frontV = carrier.textureV + 2;
        ShapeCube front = new ShapeCube(FRONT_U + x0 - depth, frontV - depth, x0, 0f, 0f, width, slope, depth,
                carrier.grow, FRONT_AND_SIDES, 64f, carrier.textureHeight);
        ShapeCube underside = new ShapeCube(FRONT_U + x0 - depth - width, Math.round(frontV + slope) - depth, x0, 0f,
                0f, width, slope, depth, carrier.grow, UNDERSIDE, 64f, carrier.textureHeight);
        return Arrays.asList(front, underside);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    /** One breast: its cubes in its own frame, which turns outward by the yaw. */
    public static final class Breast {
        public final float yaw;
        public final List<ShapeCube> cubes;

        Breast(float yaw, List<ShapeCube> cubes) {
            this.yaw = yaw;
            this.cubes = cubes;
        }
    }
}
