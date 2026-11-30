package cc.recte.module.impl.anim;

import java.util.Arrays;

/**
 * Yart's two props, built from boxes and tapered square tubes in code. Each samples one texel of its prop's
 * one-row albedo per face. Quads are four vertices of {@link Rifle#STRIDE} floats (x, y, z, u, v and the normal),
 * in blocks, with the mouthpiece toward +z.
 */
public final class YartProps {
    /** Paper, filter, ash tip; the ember glows over the tip. */
    public static final float[] YART = new Builder(8)
            .tube(2.2f, 0.3f, 1.4f, 0.33f, 1, true, false)
            .tube(1.4f, 0.33f, -2.8f, 0.5f, 0, false, false)
            .tube(-2.8f, 0.5f, -3.3f, 0.46f, 2, false, true)
            .build();
    public static final float[] YART_EMBER = new Builder(8)
            .tube(-2.85f, 0.48f + 0.06f, -3.3f - 0.06f, 0.46f + 0.06f, 4, false, true)
            .build();
    public static final float[] VAPE = new Builder(16)
            .box(-0.65f, -0.6f, -1.0f, 1.35f, 0.6f, 2.2f, 0)
            .box(0.35f, -0.68f, -0.7f, 1.2f, -0.6f, 1.9f, 1)
            .box(-0.4f, 0.6f, -0.65f, 0.55f, 0.64f, 1.0f, 2)
            .box(0.78f, 0.6f, 1.2f, 1.18f, 0.72f, 1.75f, 4)
            .box(-0.5f, -0.5f, 2.2f, 0.5f, 0.5f, 2.35f, 5)
            .box(0.78f, -0.32f, 2.2f, 1.2f, 0.32f, 2.42f, 5)
            .box(-0.2f, -0.2f, 2.35f, 0.2f, 0.2f, 3.75f, 7)
            .box(-0.48f, -0.48f, 2.36f, 0.48f, 0.48f, 3.0f, 8)
            .box(-0.56f, -0.56f, 3.75f, 0.56f, 0.56f, 4.05f, 5)
            .box(-0.26f, -0.26f, 4.05f, 0.26f, 0.26f, 4.7f, 9)
            .build();
    /** The glass tank around the coil, drawn translucent. */
    public static final float[] VAPE_TANK = new Builder(16)
            .box(-0.53f, -0.53f, 2.35f, 0.53f, 0.53f, 3.75f, 6)
            .build();
    /** The screen and fire button, which glow while drawing. */
    public static final float[] VAPE_LIGHTS = new Builder(16)
            .panel(-0.4f, 0.55f, 0.66f, -0.65f, 1.0f, 3)
            .panel(0.78f, 1.18f, 0.74f, 1.2f, 1.75f, 3)
            .build();
    public static final int EMBER_COLOR = 0xFF7824;
    public static final int VAPE_LIGHT_COLOR = 0x5AC8FF;

    private YartProps() {
    }

    /** From the right hand's pivot, turned and scaled by the prop channel. */
    public static void place(EmoteProp prop, PropPose pose, float pitch, float yaw, float roll, float scale) {
        if (prop == EmoteProp.YART) {
            pose.translate(-0.0625f, 0.64375f, -0.075f);
        } else {
            pose.translate(-0.0625f, 0.6375f, -0.025f);
        }
        pose.rotateZyx(roll, yaw, pitch);
        pose.scale(scale, scale, scale);
    }

    /**
     * In first person, from the main hand's corner of the view: lowered, then at the lips, held away while
     * exhaling, and lowered again; x, y, z in blocks, then x, y and z turns in degrees.
     */
    private static final float[][] YART_VIEW = {
            {0.42f, -1.0f, -0.6f, 20f, -14f, 0f}, {0.36f, -0.33f, -0.62f, 22f, -16f, -8f},
            {0.04f, -0.2f, -0.38f, 4f, -6f, 0f}};
    private static final float[][] VAPE_VIEW = {
            {0.42f, -1.05f, -0.62f, -90f, 12f, 0f}, {0.38f, -0.37f, -0.68f, -86f, 14f, 6f},
            {0.04f, -0.26f, -0.5f, -45f, 4f, 0f}};

    /**
     * Places a hit's prop in the first-person view at a frame, mirrored for left-handed players. False while it is
     * out of sight (before frame 3, from frame 59, or once an early end has taken it half away), when the hand's
     * own item shows instead.
     */
    public static boolean placeInView(EmoteProp prop, PropPose pose, float age, float exit, float cough,
                                      boolean rightHanded) {
        if (!isInView(age, exit)) {
            return false;
        }
        float[][] keys = prop == EmoteProp.YART ? YART_VIEW : VAPE_VIEW;
        float[] lowered = keys[0];
        float[] key = lerp(lowered, keys[2], smoothstep(3f, 10f, age));
        key = lerp(key, keys[1], smoothstep(27f, 35f, age));
        key = lerp(key, lowered, Math.max(smoothstep(50f, 58f, age), smoothstep(0f, 0.5f, exit)));
        float bob = smoothstep(10f, 13f, age) * (1f - smoothstep(24f, 27f, age)) * 0.012f
                * (1f - (float) Math.cos(0.35f * (age - 10f)));
        float side = rightHanded ? 1f : -1f;
        pose.translate(side * key[0], key[1] - 0.06f * cough, key[2] + bob - 0.03f * cough);
        float[] turn = Affine.multiply(Affine.multiply(Affine.axisY((float) Math.toRadians(side * key[4])),
                Affine.axisX((float) Math.toRadians(key[3]))), Affine.axisZ((float) Math.toRadians(side * key[5] + 180f)));
        pose.rotate(turn[0], turn[1], turn[2], turn[3]);
        return true;
    }

    /** Whether a hit's prop is up in the first-person view at a frame. */
    public static boolean isInView(float age, float exit) {
        return age >= 3f && age < 59f && exit < 0.5f;
    }

    /**
     * How far the main hand's item sinks while a hit's prop comes up or a cough shakes the view: y and z offsets in
     * blocks, or null when it stays put. {@code prop} is null without a hit.
     */
    public static float[] lowered(EmoteProp prop, float age, float exit, float cough) {
        float hide = prop == null ? 0f
                : Math.max(0f, smoothstep(0f, 3f, age) - smoothstep(59f, 63f, age) - smoothstep(0.5f, 1f, exit));
        if (hide <= 0f && cough <= 0f) {
            return null;
        }
        return new float[]{-0.75f * hide - 0.06f * cough, -0.03f * cough};
    }

    private static float[] lerp(float[] from, float[] to, float t) {
        float[] out = new float[from.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = from[i] + (to[i] - from[i]) * t;
        }
        return out;
    }

    /** How brightly the ember or the vape's lights glow, 0 to 1, at a tick of the hit animation. */
    public static float glow(EmoteProp prop, float tick) {
        if (prop == EmoteProp.YART) {
            float flicker = 0.05f * (float) Math.sin(Math.PI * 14 * tick / 64.0)
                    + 0.03f * (float) Math.sin(81.68140899333463 * tick / 64.0 + 1.0);
            float lit = smoothstep(5f, 9f, tick) * (1f - smoothstep(52f, 57f, tick));
            float draw = smoothstep(10f, 12.5f, tick) * (1f - smoothstep(24.5f, 27f, tick));
            return clamp(lit * (0.45f + 0.55f * draw + flicker));
        }
        float on = smoothstep(3f, 6f, tick) * (1f - smoothstep(50f, 55f, tick));
        float draw = smoothstep(10f, 11.5f, tick) * (1f - smoothstep(25.5f, 27f, tick));
        return clamp(on * (0.25f + 0.75f * draw));
    }

    /** The glow colour (RGB) scaled by the glow. */
    public static int glowColor(EmoteProp prop, float glow) {
        int color = prop == EmoteProp.YART ? EMBER_COLOR : VAPE_LIGHT_COLOR;
        float scale = clamp(glow);
        return Math.round((color >> 16 & 0xFF) * scale) << 16 | Math.round((color >> 8 & 0xFF) * scale) << 8
                | Math.round((color & 0xFF) * scale);
    }

    static float smoothstep(float from, float to, float value) {
        float t = clamp((value - from) / (to - from));
        return t * t * (3f - 2f * t);
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    /** Builds quads in pixels (1/16 block) that each sample the centre of one texel of an atlas a row tall. */
    private static final class Builder {
        private static final float PIXEL = 0.0625f;
        private final int atlasWidth;
        private float[] vertices = new float[256];
        private int size;

        Builder(int atlasWidth) {
            this.atlasWidth = atlasWidth;
        }

        /**
         * A square tube along z from {@code z0} (half width {@code half0}) to {@code z1} (half width
         * {@code half1}), optionally capped at either end.
         */
        Builder tube(float z0, float half0, float z1, float half1, int texel, boolean capStart, boolean capEnd) {
            z0 *= PIXEL;
            half0 *= PIXEL;
            z1 *= PIXEL;
            half1 *= PIXEL;
            float u = u(texel);
            float[][] sides = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
            for (float[] side : sides) {
                float tangentX = -side[1];
                float tangentY = side[0];
                quad(new float[][]{
                        {(side[0] + tangentX) * half0, (side[1] + tangentY) * half0, z0},
                        {(side[0] - tangentX) * half0, (side[1] - tangentY) * half0, z0},
                        {(side[0] - tangentX) * half1, (side[1] - tangentY) * half1, z1},
                        {(side[0] + tangentX) * half1, (side[1] + tangentY) * half1, z1}},
                        side[0], side[1], 0, u);
            }
            float outward = Math.signum(z0 - z1);
            if (capStart) {
                quad(new float[][]{{-half0, -half0, z0}, {half0, -half0, z0}, {half0, half0, z0},
                        {-half0, half0, z0}}, 0, 0, outward, u);
            }
            if (capEnd) {
                quad(new float[][]{{-half1, -half1, z1}, {half1, -half1, z1}, {half1, half1, z1},
                        {-half1, half1, z1}}, 0, 0, -outward, u);
            }
            return this;
        }

        Builder box(float x0, float y0, float z0, float x1, float y1, float z1, int texel) {
            x0 *= PIXEL;
            y0 *= PIXEL;
            z0 *= PIXEL;
            x1 *= PIXEL;
            y1 *= PIXEL;
            z1 *= PIXEL;
            float u = u(texel);
            quad(new float[][]{{x1, y0, z0}, {x1, y1, z0}, {x1, y1, z1}, {x1, y0, z1}}, 1, 0, 0, u);
            quad(new float[][]{{x0, y0, z0}, {x0, y1, z0}, {x0, y1, z1}, {x0, y0, z1}}, -1, 0, 0, u);
            quad(new float[][]{{x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}}, 0, 1, 0, u);
            quad(new float[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}}, 0, -1, 0, u);
            quad(new float[][]{{x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}}, 0, 0, 1, u);
            quad(new float[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}}, 0, 0, -1, u);
            return this;
        }

        /** An upward-facing rectangle at height y. */
        Builder panel(float x0, float x1, float y, float z0, float z1, int texel) {
            quad(new float[][]{{x0 * PIXEL, y * PIXEL, z0 * PIXEL}, {x1 * PIXEL, y * PIXEL, z0 * PIXEL},
                    {x1 * PIXEL, y * PIXEL, z1 * PIXEL}, {x0 * PIXEL, y * PIXEL, z1 * PIXEL}}, 0, 1, 0, u(texel));
            return this;
        }

        private float u(int texel) {
            return (texel + 0.5f) / atlasWidth;
        }

        /** Winds the corners so the face's normal points the given way. */
        private void quad(float[][] corners, float facingX, float facingY, float facingZ, float u) {
            float abX = corners[1][0] - corners[0][0];
            float abY = corners[1][1] - corners[0][1];
            float abZ = corners[1][2] - corners[0][2];
            float acX = corners[2][0] - corners[0][0];
            float acY = corners[2][1] - corners[0][1];
            float acZ = corners[2][2] - corners[0][2];
            float nx = abY * acZ - abZ * acY;
            float ny = abZ * acX - abX * acZ;
            float nz = abX * acY - abY * acX;
            if (nx * facingX + ny * facingY + nz * facingZ < 0) {
                corners = new float[][]{corners[3], corners[2], corners[1], corners[0]};
                nx = -nx;
                ny = -ny;
                nz = -nz;
            }
            float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (size + 4 * Rifle.STRIDE > vertices.length) {
                vertices = Arrays.copyOf(vertices, vertices.length * 2);
            }
            for (float[] corner : corners) {
                vertices[size++] = corner[0];
                vertices[size++] = corner[1];
                vertices[size++] = corner[2];
                vertices[size++] = u;
                vertices[size++] = 0.5f;
                vertices[size++] = nx / length;
                vertices[size++] = ny / length;
                vertices[size++] = nz / length;
            }
        }

        float[] build() {
            return Arrays.copyOf(vertices, size);
        }
    }
}
