package cc.recte.module.impl.anim;

import cc.recte.module.impl.Emotes;
import cc.recte.module.impl.effect.Sprite;

import java.util.List;

/**
 * The props that stand in the world beside the player, Maybach Bounce's car and Crypto Mining's rock, with their
 * shadow, the dust rings they arrive and leave in, and the rock's sparks, dust and coins. They are lit once from
 * the world's light where they stand, as the meshes carry their own shading.
 */
public final class WorldProps {
    private static final int RING_SEGMENTS = 64;
    private static final float[] RING_RADII = {-1f, -0.5f, 0f, 0.5f, 1f};
    private static final float[] RING_ALPHAS = {0f, 0.22f, 1f, 0.22f, 0f};
    private static final EmoteSample SAMPLE = new EmoteSample();

    private WorldProps() {
    }

    /** Adds the local player's world prop, if its emote has one. */
    public static void build(Emotes emotes, PropFrame frame, PropScene scene) {
        EmoteProp prop = emotes.isEmoting() ? emotes.prop() : null;
        if (prop != EmoteProp.MAYBACH && prop != EmoteProp.CRYPTO_ROCK) {
            return;
        }
        float pt = frame.partialTicks;
        emotes.sample(pt, SAMPLE);
        int part = EmoteAnimation.PROP;
        float x = SAMPLE.prop(part, ModelPose.X, 0f);
        float y = SAMPLE.prop(part, ModelPose.Y, 0f);
        float z = SAMPLE.prop(part, ModelPose.Z, 0f);
        float pitch = SAMPLE.prop(part, ModelPose.X_ROT, 0f);
        float yaw = SAMPLE.prop(part, ModelPose.Y_ROT, 0f);
        float roll = SAMPLE.prop(part, ModelPose.Z_ROT, 0f);
        float scale = SAMPLE.prop(part, EmoteAnimation.SCALE, 1f) * emotes.fade(pt) * frame.avatarScale;
        float age = emotes.age(pt);
        float stopAge = emotes.stopAge(pt);
        boolean stopping = stopAge > 0f;

        float intro = Math.min(1f, age / 9f);
        float stop = Math.min(1f, stopAge / 4f);
        float puff = 0.55f + 1.9f * (stopping ? stop : intro);
        float puffAlpha = stopping ? (1f - stop) * 0.45f : intro < 1f ? (1f - intro) * (1f - intro) * 0.55f : 0f;
        if (scale < 0.001f && puffAlpha <= 0f) {
            return;
        }

        float[] base = Affine.axisY((float) Math.toRadians(180f - emotes.startYaw()));
        float[] car = Affine.multiply(base, Affine.axisY(yaw));
        float[] body = Affine.multiply(Affine.multiply(car, Affine.axisZ(roll)), Affine.axisX(pitch));
        // The car's offset grows with it as it pops in; the rock keeps its place beside the player.
        float reach = prop == EmoteProp.CRYPTO_ROCK ? frame.avatarScale : scale;
        float[] offset = Affine.rotate(base, x * reach, 0f, z * reach);
        double groundX = frame.feetX + offset[0];
        double groundY = frame.feetY + offset[1];
        double groundZ = frame.feetZ + offset[2];
        float gx = (float) (groundX - frame.cameraX);
        float gy = (float) (groundY - frame.cameraY);
        float gz = (float) (groundZ - frame.cameraZ);

        if (puffAlpha > 0f) {
            ring(scene, gx, gy + 0.02f, gz, 1.1f * puff, 0.5f + 0.4f * puff, 0xE9EDF5, puffAlpha);
            ring(scene, gx, gy + 0.03f, gz, 0.6f * puff, 0.35f, 0xFFFFFF, 0.7f * puffAlpha);
        }
        if (scale < 0.001f) {
            return;
        }
        PropMesh mesh = PropModels.worldMesh(prop);
        if (mesh == null) {
            return;
        }
        float light = (float) (0.22 + 0.78 * Math.pow(frame.light.at(groundX, groundY + 1.2, groundZ) / 15.0, 1.3));
        float shadow = Math.max(0f, Math.min(0.5f, 0.42f - 0.9f * y)) * Math.min(1f, scale);
        if (shadow > 0f) {
            boolean rock = prop == EmoteProp.CRYPTO_ROCK;
            shadow(scene, gx, gy + 0.015f, gz, car, (rock ? 0.66f : 0.86f) * scale, (rock ? 0.66f : 2.25f) * scale,
                    rock ? 0f : 0.05f * scale, 0.32f * scale, shadow);
        }
        PropScene.Vertices solid = scene.solid(prop.albedo());
        part(solid, mesh.parts().get(0), placed(gx, gy + y * scale, gz, body, scale), light);
        part(solid, mesh.parts().get(1), placed(gx, gy, gz, car, scale), light);
        if (prop == EmoteProp.CRYPTO_ROCK) {
            mining(scene, frame, gx, gy, gz, car, scale, light, age + stopAge);
        }
    }

    private static Affine placed(float x, float y, float z, float[] rotation, float scale) {
        Affine affine = new Affine();
        affine.translate(x, y, z);
        affine.rotate(rotation[0], rotation[1], rotation[2], rotation[3]);
        affine.scale(scale, scale, scale);
        return affine;
    }

    private static void part(PropScene.Vertices into, PropMesh.Part part, Affine placement, float light) {
        float[] vertices = part.vertices();
        int[] shades = part.shades();
        for (int i = 0; i < shades.length; i++) {
            int at = i * PropMesh.Part.STRIDE;
            float[] p = placement.point(vertices[at], vertices[at + 1], vertices[at + 2]);
            into.add(p[0], p[1], p[2], vertices[at + 3], vertices[at + 4], grey(Math.round(shades[i] * light)));
        }
    }

    /** The strike's spark and ring, the dust and the coin chips, timed from the emote's start through its end. */
    private static void mining(PropScene scene, PropFrame frame, float gx, float gy, float gz, float[] car,
                               float scale, float light, float age) {
        float since = CryptoRock.sinceStrike(age);
        if (since >= 0f && since < 3f) {
            float t = since / 3f;
            float[] at = Affine.rotate(car, CryptoRock.STRIKE_X * scale, CryptoRock.STRIKE_Y * scale,
                    CryptoRock.STRIKE_Z * scale);
            sprite(scene.sprites(), frame, gx + at[0], gy + at[1], gz + at[2], 0.34f * scale * (1f - t * t),
                    since * 0.7f, Sprite.STAR, argb(0xFFD27A, 1f - t));
        }
        if (since >= 0f && since < 6f) {
            float t = since / 6f;
            ring(scene, gx, gy + 0.02f, gz, (0.72f + 0.5f * t) * scale, 0.3f, 0xB9B3A8, 0.28f * (1f - t));
        }
        PropScene.Vertices rock = scene.solid(EmoteProp.CRYPTO_ROCK.albedo());
        int dustGrey = grey(Math.round(170 * light));
        for (CryptoRock.Dust dust : CryptoRock.dust(age)) {
            if (dust.scale <= 0f) {
                continue;
            }
            float[] at = Affine.rotate(car, dust.x * scale, dust.y * scale, dust.z * scale);
            float[] spin = Affine.multiply(Affine.multiply(Affine.multiply(car, Affine.axisX(dust.spin)),
                    Affine.axisY(0.7f * dust.spin)), Affine.axisZ(1.3f * dust.spin));
            Affine placement = placed(gx + at[0], gy + at[1], gz + at[2], spin, dust.scale * scale);
            float[] cube = CryptoRock.DUST_CUBE;
            for (int i = 0; i < cube.length; i += 5) {
                float[] p = placement.point(cube[i], cube[i + 1], cube[i + 2]);
                rock.add(p[0], p[1], p[2], cube[i + 3], cube[i + 4], dustGrey);
            }
        }
        PropModels.Coin coin = PropModels.coin();
        if (coin == null) {
            return;
        }
        List<CryptoRock.Chip> chips = CryptoRock.chips(age);
        float[] vertices = coin.vertices();
        int[] colors = coin.colors();
        for (CryptoRock.Chip chip : chips) {
            float[] at = Affine.rotate(car, chip.x * scale, chip.y * scale, chip.z * scale);
            float[] spin = Affine.multiply(Affine.multiply(car, Affine.axisY(chip.yaw)), Affine.axisX(chip.pitch));
            Affine placement = placed(gx + at[0], gy + at[1], gz + at[2], spin, chip.scale * scale);
            PropScene.Vertices into = scene.solid(PropModels.coinTexture(chip.kind));
            for (int i = 0; i < colors.length; i++) {
                float[] p = placement.point(vertices[i * 5], vertices[i * 5 + 1], vertices[i * 5 + 2]);
                into.add(p[0], p[1], p[2], vertices[i * 5 + 3], vertices[i * 5 + 4], colors[i]);
            }
        }
    }

    /** A flat ring on the ground: four bands across radius plus and minus width, brightest on the radius. */
    static void ring(PropScene scene, float x, float y, float z, float radius, float width, int rgb, float alpha) {
        PropScene.Vertices shapes = scene.shapes();
        for (int band = 0; band < RING_RADII.length - 1; band++) {
            float inner = Math.max(0f, radius + RING_RADII[band] * width);
            float outer = Math.max(0f, radius + RING_RADII[band + 1] * width);
            int innerColor = argb(rgb, alpha * RING_ALPHAS[band]);
            int outerColor = argb(rgb, alpha * RING_ALPHAS[band + 1]);
            for (int i = 0; i < RING_SEGMENTS; i++) {
                double a0 = 2 * Math.PI * i / RING_SEGMENTS;
                double a1 = 2 * Math.PI * (i + 1) / RING_SEGMENTS;
                float c0 = (float) Math.cos(a0);
                float s0 = (float) Math.sin(a0);
                float c1 = (float) Math.cos(a1);
                float s1 = (float) Math.sin(a1);
                shapes.add(x + c0 * inner, y, z + s0 * inner, 0f, 0f, innerColor);
                shapes.add(x + c1 * inner, y, z + s1 * inner, 0f, 0f, innerColor);
                shapes.add(x + c1 * outer, y, z + s1 * outer, 0f, 0f, outerColor);
                shapes.add(x + c0 * outer, y, z + s0 * outer, 0f, 0f, outerColor);
            }
        }
    }

    /** A soft-edged dark rectangle under the prop, turned with it. */
    private static void shadow(PropScene scene, float x, float y, float z, float[] rotation, float halfWidth,
                               float halfLength, float offsetZ, float feather, float alpha) {
        int inside = ((int) (alpha * 255)) << 24;
        float[][] inner = {{-halfWidth, offsetZ - halfLength}, {halfWidth, offsetZ - halfLength},
                {halfWidth, offsetZ + halfLength}, {-halfWidth, offsetZ + halfLength}};
        float[][] outer = {{-halfWidth - feather, offsetZ - halfLength - feather},
                {halfWidth + feather, offsetZ - halfLength - feather},
                {halfWidth + feather, offsetZ + halfLength + feather},
                {-halfWidth - feather, offsetZ + halfLength + feather}};
        PropScene.Vertices shapes = scene.shapes();
        for (float[] corner : inner) {
            corner(shapes, rotation, x, y, z, corner, inside);
        }
        for (int i = 0; i < 4; i++) {
            int next = (i + 1) % 4;
            corner(shapes, rotation, x, y, z, inner[i], inside);
            corner(shapes, rotation, x, y, z, outer[i], 0);
            corner(shapes, rotation, x, y, z, outer[next], 0);
            corner(shapes, rotation, x, y, z, inner[next], inside);
        }
    }

    private static void corner(PropScene.Vertices into, float[] rotation, float x, float y, float z, float[] corner,
                               int argb) {
        float[] p = Affine.rotate(rotation, corner[0], 0f, corner[1]);
        into.add(x + p[0], y, z + p[2], 0f, 0f, argb);
    }

    /** A camera-facing square of half size {@code half}, turned in the view plane, from an atlas cell. */
    static void sprite(PropScene.Vertices into, PropFrame frame, float x, float y, float z, float half, float angle,
                       Sprite cell, int argb) {
        float cos = (float) Math.cos(angle) * half;
        float sin = (float) Math.sin(angle) * half;
        float[][] corners = {{-1f, -1f}, {1f, -1f}, {1f, 1f}, {-1f, 1f}};
        for (float[] corner : corners) {
            float right = corner[0] * cos - corner[1] * sin;
            float up = corner[0] * sin + corner[1] * cos;
            into.add(x + frame.rightX * right + frame.upX * up, y + frame.rightY * right + frame.upY * up,
                    z + frame.rightZ * right + frame.upZ * up, corner[0] < 0 ? cell.u0 : cell.u1,
                    corner[1] < 0 ? cell.v1 : cell.v0, argb);
        }
    }

    static int argb(int rgb, float alpha) {
        return Math.round(Math.max(0f, Math.min(1f, alpha)) * 255) << 24 | rgb & 0xFFFFFF;
    }

    private static int grey(int level) {
        int clamped = Math.max(0, Math.min(255, level));
        return 0xFF000000 | clamped << 16 | clamped << 8 | clamped;
    }
}
