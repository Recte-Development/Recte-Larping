package cc.recte.module.impl.effect.finisher;

import cc.recte.module.impl.effect.Colors;
import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.Sprite;

/**
 * Text in the world from the glyph sheet in the effect atlas ({@link Sprite#GLYPHS}): Recte's Inter SemiBold at
 * 64 px per em, holding only the characters KillFX's labels use. Text lies in the plane of a right and an up axis,
 * sized by its em in blocks, and is drawn over the scene in {@link Mesh.Layer#ALPHA}.
 */
final class Glyphs {
    private static final String CHARACTERS = "$%,-.0123456789DEGJKLOPRSTUY";
    /**
     * Per character, in pixels at 64 px per em: the glyph's cell x, y, width and height in the sheet, the cell's left
     * and top edges from the pen on the baseline (y down), and the advance. From the atlas build's glyph table.
     */
    private static final short[] METRICS = {
            0, 0, 41, 64, 0, -56, 42,
            42, 0, 56, 53, 4, -50, 64,
            99, 0, 16, 23, 1, -9, 20,
            116, 0, 26, 11, 2, -25, 30,
            143, 0, 15, 15, 3, -12, 20,
            159, 0, 40, 53, 1, -50, 42,
            200, 0, 25, 51, 0, -49, 27,
            226, 0, 38, 52, 1, -50, 40,
            265, 0, 39, 53, 1, -50, 41,
            305, 0, 41, 51, 1, -49, 43,
            347, 0, 37, 52, 1, -49, 39,
            385, 0, 39, 53, 1, -50, 41,
            425, 0, 37, 51, 0, -49, 37,
            463, 0, 39, 53, 1, -50, 41,
            0, 65, 39, 53, 1, -50, 41,
            40, 65, 43, 51, 2, -49, 46,
            84, 65, 36, 51, 2, -49, 39,
            121, 65, 46, 53, 1, -50, 48,
            168, 65, 35, 52, 0, -49, 37,
            204, 65, 44, 51, 2, -49, 45,
            249, 65, 34, 51, 2, -49, 36,
            284, 65, 47, 53, 1, -50, 49,
            332, 65, 39, 51, 2, -49, 41,
            372, 65, 41, 51, 2, -49, 42,
            414, 65, 41, 53, 0, -50, 42,
            456, 65, 42, 51, 0, -49, 42,
            0, 119, 43, 52, 2, -49, 47,
            44, 119, 48, 51, -1, -49, 46,
    };
    private static final float EM = 64f;
    private static final float SPACE_ADVANCE = 16f;
    /** Clear pixels around each glyph's ink in its cell. */
    private static final int PAD = 2;
    private static final float SHEET_WIDTH = 512f;
    private static final float SHEET_HEIGHT = 256f;

    private Glyphs() {
    }

    /** True if the sheet holds the character, or it is a space. */
    static boolean has(char c) {
        return c == ' ' || CHARACTERS.indexOf(c) >= 0;
    }

    /** The text's advance width, in em. */
    static float width(String text) {
        float width = 0f;
        for (int i = 0; i < text.length(); i++) {
            width += advance(text.charAt(i));
        }
        return width;
    }

    /** Draws the text centered on (x, y, z), across the unit right axis and up the unit up axis. */
    static void draw(Mesh mesh, String text, double x, double y, double z, float rightX, float rightY, float rightZ,
                     float upX, float upY, float upZ, float em, int argb) {
        layOut(mesh, text, x, y, z, rightX, rightY, rightZ, upX, upY, upZ, em, argb, false, 0f, 0f);
    }

    /**
     * As {@link #draw}, each glyph dropping in from far above and bouncing into place as {@code reveal} runs from 0
     * to 1, left to right, then falling on down and fading as {@code exit} does, each tipped by its own sway.
     */
    static void drawFalling(Mesh mesh, String text, double x, double y, double z, float rightX, float rightY,
                            float rightZ, float upX, float upY, float upZ, float em, int argb, float reveal,
                            float exit) {
        layOut(mesh, text, x, y, z, rightX, rightY, rightZ, upX, upY, upZ, em, argb, true, reveal, exit);
    }

    private static void layOut(Mesh mesh, String text, double x, double y, double z, float rightX, float rightY,
                               float rightZ, float upX, float upY, float upZ, float em, int argb, boolean falling,
                               float reveal, float exit) {
        float width = width(text);
        float inkTop = -Float.MAX_VALUE;
        float inkBottom = Float.MAX_VALUE;
        for (int i = 0; i < text.length(); i++) {
            int g = CHARACTERS.indexOf(text.charAt(i)) * 7;
            if (g >= 0) {
                inkTop = Math.max(inkTop, -(METRICS[g + 5] + PAD) / EM);
                inkBottom = Math.min(inkBottom, -(METRICS[g + 5] + METRICS[g + 3] - PAD) / EM);
            }
        }
        if (inkTop < inkBottom) {
            return;
        }
        // The baseline sits so that the ink is centered on the point.
        float baseline = -(inkTop + inkBottom) * 0.5f;
        float height = inkTop - inkBottom;
        float pen = -width * 0.5f;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            int g = CHARACTERS.indexOf(c) * 7;
            if (g < 0) {
                pen += advance(c);
                continue;
            }
            float left = pen + METRICS[g + 4] / EM;
            float right = left + METRICS[g + 2] / EM;
            float top = baseline - METRICS[g + 5] / EM;
            float bottom = top - METRICS[g + 3] / EM;
            float centerAcross = (left + right) * 0.5f;
            float centerUp = (top + bottom) * 0.5f;
            float turn = 0f;
            int color = argb;
            if (falling) {
                float along = width <= 0f ? 0f : Math.max(0f, Math.min(1f, (centerAcross + width * 0.5f) / width));
                float shown = Math.max(0f, Math.min(1f, (reveal - along * 0.55f) / 0.45f));
                float gone = Math.max(0f, Math.min(1f, (exit - along * 0.4f) / 0.6f));
                float bounce = bounce(shown);
                float sway = (float) Math.sin(along * 91.7f + 1.3f) * 0.55f;
                centerUp += height * (12f * (1f - bounce) - 14f * gone * gone);
                turn = sway * (1f - bounce) + 1.6f * sway * gone;
                float opacity = (shown <= 0f ? 0f : Finisher.smooth(shown * 5f)) * (1f - Finisher.smooth(gone * 1.15f));
                color = Colors.scaleAlpha(argb, opacity);
            }
            glyph(mesh, g, x, y, z, rightX, rightY, rightZ, upX, upY, upZ, em, centerAcross, centerUp,
                    right - left, top - bottom, turn, color);
            pen += METRICS[g + 6] / EM;
        }
    }

    /** One glyph's quad, centered across and up from the point in em, turned clockwise by {@code turn}. */
    private static void glyph(Mesh mesh, int g, double x, double y, double z, float rightX, float rightY,
                              float rightZ, float upX, float upY, float upZ, float em, float centerAcross,
                              float centerUp, float width, float height, float turn, int argb) {
        float cos = (float) Math.cos(turn);
        float sin = (float) Math.sin(turn);
        // Half the cell along the glyph's own across and up axes, turned in the text's plane.
        float acrossA = width * 0.5f * cos * em;
        float upA = -width * 0.5f * sin * em;
        float acrossB = height * 0.5f * sin * em;
        float upB = height * 0.5f * cos * em;
        double cx = x + (rightX * centerAcross + upX * centerUp) * em;
        double cy = y + (rightY * centerAcross + upY * centerUp) * em;
        double cz = z + (rightZ * centerAcross + upZ * centerUp) * em;
        double ax = rightX * acrossA + upX * upA;
        double ay = rightY * acrossA + upY * upA;
        double az = rightZ * acrossA + upZ * upA;
        double bx = rightX * acrossB + upX * upB;
        double by = rightY * acrossB + upY * upB;
        double bz = rightZ * acrossB + upZ * upB;
        float u0 = Sprite.GLYPHS.u(METRICS[g] / SHEET_WIDTH);
        float u1 = Sprite.GLYPHS.u((METRICS[g] + METRICS[g + 2]) / SHEET_WIDTH);
        float v0 = Sprite.GLYPHS.v(METRICS[g + 1] / SHEET_HEIGHT);
        float v1 = Sprite.GLYPHS.v((METRICS[g + 1] + METRICS[g + 3]) / SHEET_HEIGHT);
        mesh.texturedQuad(Mesh.Layer.ALPHA, cx - ax - bx, cy - ay - by, cz - az - bz, u0, v1,
                cx + ax - bx, cy + ay - by, cz + az - bz, u1, v1,
                cx + ax + bx, cy + ay + by, cz + az + bz, u1, v0,
                cx - ax + bx, cy - ay + by, cz - az + bz, u0, v0, argb);
    }

    private static float advance(char c) {
        int g = CHARACTERS.indexOf(c);
        return (g < 0 ? SPACE_ADVANCE : METRICS[g * 7 + 6]) / EM;
    }

    /** Falls to 1 and bounces three times, each lower, ending at rest. */
    private static float bounce(float t) {
        float x = Math.max(0f, Math.min(1f, t));
        if (x < 1f / 2.75f) {
            return 7.5625f * x * x;
        }
        if (x < 2f / 2.75f) {
            x -= 1.5f / 2.75f;
            return 7.5625f * x * x + 0.75f;
        }
        if (x < 2.5f / 2.75f) {
            x -= 2.25f / 2.75f;
            return 7.5625f * x * x + 0.9375f;
        }
        x -= 2.625f / 2.75f;
        return 7.5625f * x * x + 0.984375f;
    }
}
