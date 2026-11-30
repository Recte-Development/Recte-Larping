package cc.recte.module.impl.chams;

import cc.recte.theme.Colors;

/** The Crystal Chams Gem, Orb and Prism models, in blocks around the crystal's center. */
public final class CrystalModels {
    private static final int BASE_COLOR = 0xFF26222E;
    private static final int GOLD = 0xFFE9B949;
    private static final float DIAGONAL = (float) Math.sqrt(0.5);

    private CrystalModels() {
    }

    /**
     * Draws one crystal. The foot is relative to the camera; the center floats 1.2 blocks above it plus the bob.
     * {@code angle} is the spin in radians and {@code age} the crystal's age in ticks.
     */
    public static void draw(ColorQuads out, String model, float footX, float footY, float footZ, float bob,
                            float age, double angle, float scale, int tint, boolean rings, boolean base,
                            boolean glowPass) {
        Shapes shapes = new Shapes(out);
        float centerY = footY + 1.2f + bob;
        int core = Colors.lerp(tint, Colors.withAlpha(0xFFFFFFFF, (tint >>> 24) / 255.0), 0.35);
        if (!glowPass && base) {
            shapes.at(footX, footY, footZ, Shapes.Rotation.IDENTITY, 1, false)
                    .box(0, 0.125f, 0, 0.375f, 0.125f, 0.375f, BASE_COLOR);
            shapes.ring(0.27f, 0.012f, Shapes.Rotation.IDENTITY, tint);
        }
        shapes.at(footX, centerY, footZ, Shapes.Rotation.IDENTITY, scale, glowPass);
        switch (model) {
            case "Gem":
                shapes.bipyramid(0.13f, 0.24f, 0.07f, -angle * 1.7, core);
                if (!glowPass) {
                    shapes.bipyramid(0.36f, 0.6f, 0.22f, angle, Colors.multiplyAlpha(tint, 0.85));
                }
                break;
            case "Orb":
                float pulse = 0.85f + 0.15f * (float) Math.sin(age * 0.25);
                shapes.sphere(0, 0, 0, 0.15f * pulse, 0.15f * pulse, 0.15f * pulse, core);
                if (!glowPass) {
                    shapes.sphere(0, 0, 0, 0.42f, 0.42f, 0.42f, Colors.multiplyAlpha(tint, 0.7));
                    shapes.ring(0.48f, 0.03f, Shapes.Rotation.then(Shapes.Rotation.y(angle), Shapes.Rotation.x(0.35)),
                            Colors.lerp(tint, GOLD, 0.4));
                }
                break;
            default:
                prism(shapes, footX, centerY, footZ, angle, scale, tint, core, glowPass);
                break;
        }
        if (rings) {
            shapes.at(footX, centerY, footZ, Shapes.Rotation.IDENTITY, scale, glowPass);
            for (int i = 0; i < 2; i++) {
                float[] tilt = Shapes.Rotation.then(Shapes.Rotation.y(angle * (i == 0 ? 1.6 : -1.2) + i),
                        Shapes.Rotation.x(0.5 + i * 0.6));
                shapes.ring(0.62f + i * 0.1f, 0.008f, tilt, Colors.multiplyAlpha(core, 0.9));
            }
        }
    }

    /** Nested cubes on a corner, the outer one framed by twelve gold edges. */
    private static void prism(Shapes shapes, float x, float y, float z, double angle, float scale, int tint, int core,
                              boolean glowPass) {
        float[] outer = Shapes.Rotation.then(Shapes.Rotation.y(angle),
                Shapes.Rotation.axis(Math.PI / 3, DIAGONAL, 0, DIAGONAL));
        float[] inner = Shapes.Rotation.then(outer, Shapes.Rotation.then(
                Shapes.Rotation.axis(Math.PI / 3, DIAGONAL, 0, DIAGONAL), Shapes.Rotation.y(angle * 1.4)));
        shapes.at(x, y, z, inner, scale, glowPass).box(0, 0, 0, 0.126f, 0.126f, 0.126f, core);
        if (glowPass) {
            return;
        }
        shapes.box(0, 0, 0, 0.225f, 0.225f, 0.225f, Colors.multiplyAlpha(tint, 0.55));
        shapes.at(x, y, z, outer, scale, false).box(0, 0, 0, 0.3f, 0.3f, 0.3f, Colors.multiplyAlpha(tint, 0.5));
        int edge = Colors.lerp(tint, GOLD, 0.55);
        float[] center = new float[3];
        float[] half = new float[3];
        for (int axis = 0; axis < 3; axis++) {
            for (int a = -1; a <= 1; a += 2) {
                for (int b = -1; b <= 1; b += 2) {
                    center[axis] = 0;
                    center[(axis + 1) % 3] = a * 0.3f;
                    center[(axis + 2) % 3] = b * 0.3f;
                    half[0] = half[1] = half[2] = 0.022f;
                    half[axis] = 0.322f;
                    shapes.box(center[0], center[1], center[2], half[0], half[1], half[2], edge);
                }
            }
        }
    }
}
