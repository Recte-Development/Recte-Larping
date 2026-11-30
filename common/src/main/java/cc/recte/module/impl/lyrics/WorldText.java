package cc.recte.module.impl.lyrics;

import cc.recte.font.FontAtlas;
import cc.recte.font.Glyph;
import cc.recte.platform.FontRole;
import cc.recte.theme.Colors;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lays lyric lines out as glyph quads the way the reference client's world text draws them: each line is a plane of
 * Inter SemiBold at 32 font pixels per em, centered on its position and facing the way it was placed. Its letters
 * enter, move while sung and leave as the Motion setting says, over a drop shadow, and Glow adds a halo of faint
 * copies around them where the reference blurs them into its bloom pass.
 */
public final class WorldText {
    static final FontRole FONT = FontRole.TITLE;
    /** Font pixels per atlas pixel: the reference sets world text at 32 px, and {@link #FONT} is 16 px. */
    private static final float FONT_SCALE = 32f / FONT.size();
    private static final double MIN_ALPHA = 1 / 255.0;
    private static final int SHADOW = 0xFF101018;
    private static final double SHADOW_ALPHA = 0.65;
    /** Font pixels the shadow sits right of, below and behind its glyph. */
    private static final float SHADOW_OFFSET = 1;
    private static final float SHADOW_DEPTH = -0.03f;
    /** How much of its motion a letter waits, at the end of the line, before it enters or leaves. */
    private static final double REVEAL_STAGGER = 0.55;
    private static final double EXIT_STAGGER = 0.4;
    /** The reference draws glowing labels into its bloom pass at this alpha. */
    private static final double GLOW_ALPHA = 0.3;
    /** Rings of glyph copies standing in for that blur, in font pixels, and each copy's share of the glow. */
    private static final float[] GLOW_RADII = {1.6f, 3.4f};
    private static final double[] GLOW_WEIGHTS = {0.22, 0.1};
    private static final int GLOW_COPIES = 8;
    private static final int MAX_PREPARED = 256;

    public enum Motion {
        FADE,
        POP,
        WAVE
    }

    private final FontAtlas atlas = FontAtlas.of(FONT);
    private final TextMesh mesh = new TextMesh(atlas);
    private final Map<String, Prepared> prepared = new LinkedHashMap<String, Prepared>(64, 0.75f, true);
    private final float[] corners = new float[12];
    private float[] motion = new float[0];
    // The line being laid out: where it is, and the world vectors of one font pixel along its axes.
    private double originX;
    private double originY;
    private double originZ;
    private double[] right;
    private double[] down;
    private double[] back;

    /** Width of the text in font pixels. */
    public double width(String text) {
        return prepare(text).width;
    }

    /**
     * Lays the lines out, farthest first. {@code accent} is 0 for none, else the color the Gradient setting flows
     * the lyric color toward; {@code revealSeconds} is how long a line takes to enter; {@code time} drives the
     * sung motion.
     */
    public TextMesh layout(List<LyricTrail.Frame> frames, LyricsFrame camera, Motion motionKind, int color, int accent,
                    double revealSeconds, double time, boolean glow, boolean throughWalls) {
        mesh.begin(throughWalls);
        List<LyricTrail.Frame> farFirst = new ArrayList<LyricTrail.Frame>(frames);
        Collections.sort(farFirst, (a, b) -> Double.compare(distanceSq(b), distanceSq(a)));
        double[] forward = camera.forward();
        for (LyricTrail.Frame frame : farFirst) {
            line(frame, forward, motionKind, color, accent, revealSeconds, time, glow);
        }
        return mesh;
    }

    private static double distanceSq(LyricTrail.Frame frame) {
        return frame.x * frame.x + frame.y * frame.y + frame.z * frame.z;
    }

    private void line(LyricTrail.Frame frame, double[] forward, Motion motionKind, int color, int accent,
                      double revealSeconds, double time, boolean glow) {
        if (Strings.isBlank(frame.text) || !(frame.scale > 0) || Colors.alpha(color) == 0) {
            return;
        }
        Prepared text = prepare(frame.text);
        double radius = Math.hypot(text.width + 12, text.height + 8) * LyricTrail.GLYPH_SCALE * frame.scale;
        if (frame.x * forward[0] + frame.y * forward[1] + frame.z * forward[2] < -radius) {
            return;
        }
        double scale = LyricTrail.GLYPH_SCALE * Math.min(32, frame.scale);
        Quat rotation = frame.rotation.normalized();
        originX = frame.x;
        originY = frame.y;
        originZ = frame.z;
        right = rotation.rotate(scale, 0, 0);
        down = rotation.rotate(0, -scale, 0);
        back = rotation.rotate(0, 0, scale);
        int lineColor = motionKind == Motion.FADE ? Colors.multiplyAlpha(color, frame.opacity) : color;
        animate(text, motionKind, Math.min(1, frame.age / revealSeconds), frame.exit, time);
        int shadow = Colors.withAlpha(SHADOW, Colors.alpha(lineColor) / 255.0 * SHADOW_ALPHA);
        for (int i = 0; i < text.count; i++) {
            float alpha = motion[5 * i + 4];
            if (alpha >= MIN_ALPHA) {
                glyph(TextMesh.Layer.TEXT, text, i, SHADOW_OFFSET, SHADOW_OFFSET, SHADOW_DEPTH,
                        Colors.multiplyAlpha(shadow, alpha));
            }
        }
        for (int i = 0; i < text.count; i++) {
            float alpha = motion[5 * i + 4];
            if (alpha < MIN_ALPHA) {
                continue;
            }
            int tint = lineColor;
            if (Colors.alpha(accent) != 0) {
                double position = text.positions[i];
                double flow = 0.5 - 0.5 * Math.cos(position * 2.4 - time * 1.2);
                tint = Colors.lerp(tint, accent & 0xFFFFFF | tint & 0xFF000000, flow * 0.85);
            }
            tint = Colors.multiplyAlpha(tint, alpha);
            glyph(TextMesh.Layer.TEXT, text, i, 0, 0, 0, tint);
            if (glow) {
                for (int ring = 0; ring < GLOW_RADII.length; ring++) {
                    int copy = Colors.multiplyAlpha(tint, GLOW_ALPHA * GLOW_WEIGHTS[ring]);
                    for (int k = 0; k < GLOW_COPIES; k++) {
                        double angle = (k + 0.5 * ring) * 2 * Math.PI / GLOW_COPIES;
                        glyph(TextMesh.Layer.GLOW, text, i, (float) (GLOW_RADII[ring] * Math.cos(angle)),
                                (float) (GLOW_RADII[ring] * Math.sin(angle)), 0, copy);
                    }
                }
            }
        }
    }

    /**
     * Fills {@link #motion} with each glyph's offset x and y, turn and scale around its center, and alpha:
     * letters run in from left to right, each delayed by its place in the line.
     */
    private void animate(Prepared text, Motion motionKind, double reveal, double exit, double time) {
        if (motion.length < 5 * text.count) {
            motion = new float[5 * text.count];
        }
        double unit = text.lineScale;
        for (int i = 0; i < text.count; i++) {
            double t = text.positions[i];
            double shown = 1;
            double leaving = 0;
            double dx = 0;
            double dy = 0;
            double turn = 0;
            double grow = 1;
            if (motionKind != Motion.FADE) {
                shown = clamp01((reveal - t * REVEAL_STAGGER) / (1 - REVEAL_STAGGER));
                leaving = clamp01((exit - t * EXIT_STAGGER) / (1 - EXIT_STAGGER));
                double eased = 1 - Math.pow(1 - shown, 3);
                if (motionKind == Motion.POP) {
                    double overshoot = 1 + 2.2 * Math.pow(shown - 1, 3) + 1.2 * Math.pow(shown - 1, 2);
                    dy = unit * (7 * (1 - eased) + 0.7 * Math.sin(time * 2.4 - t * 6) * eased - 10 * leaving * leaving);
                    dx = unit * (t - 0.5) * 8 * leaving * leaving;
                    turn = (t - 0.5) * 0.6 * leaving;
                    grow = (0.4 + 0.6 * overshoot) * (1 - 0.3 * leaving);
                } else {
                    dx = unit * -6 * (1 - eased);
                    dy = unit * (1.4 * Math.sin(time * 3 - t * 7) * eased + 7 * leaving * leaving);
                }
            }
            motion[5 * i] = (float) dx;
            motion[5 * i + 1] = (float) dy;
            motion[5 * i + 2] = (float) turn;
            motion[5 * i + 3] = (float) grow;
            motion[5 * i + 4] = (float) (LyricTrail.smoothstep(shown) * (1 - LyricTrail.smoothstep(leaving)));
        }
    }

    /** One quad for glyph i, moved by its motion and by (ox, oy, oz) font pixels. */
    private void glyph(TextMesh.Layer layer, Prepared text, int i, float ox, float oy, float oz, int argb) {
        float x0 = text.boxes[4 * i];
        float y0 = text.boxes[4 * i + 1];
        float x1 = text.boxes[4 * i + 2];
        float y1 = text.boxes[4 * i + 3];
        float centerX = (x0 + x1) / 2;
        float centerY = (y0 + y1) / 2;
        float dx = motion[5 * i];
        float dy = motion[5 * i + 1];
        double cos = Math.cos(motion[5 * i + 2]);
        double sin = Math.sin(motion[5 * i + 2]);
        float grow = motion[5 * i + 3];
        for (int corner = 0; corner < 4; corner++) {
            double a = ((corner < 2 ? x0 : x1) - centerX) * grow;
            double b = ((corner == 0 || corner == 3 ? y0 : y1) - centerY) * grow;
            double localX = centerX + dx + a * cos - b * sin + ox;
            double localY = centerY + dy + a * sin + b * cos + oy - text.centerY;
            corners[3 * corner] = (float) (originX + right[0] * localX + down[0] * localY + back[0] * oz);
            corners[3 * corner + 1] = (float) (originY + right[1] * localX + down[1] * localY + back[1] * oz);
            corners[3 * corner + 2] = (float) (originZ + right[2] * localX + down[2] * localY + back[2] * oz);
        }
        mesh.buffer(layer).quad(text.pages[i], corners, text.uvs[4 * i], text.uvs[4 * i + 1], text.uvs[4 * i + 2],
                text.uvs[4 * i + 3], argb);
    }

    private static double clamp01(double value) {
        return Math.max(0, Math.min(1, value));
    }

    private Prepared prepare(String text) {
        Prepared cached = prepared.get(text);
        if (cached != null) {
            return cached;
        }
        float width = atlas.width(text) * FONT_SCALE;
        int codePoints = text.codePointCount(0, text.length());
        float[] boxes = new float[4 * codePoints];
        float[] uvs = new float[4 * codePoints];
        int[] pages = new int[codePoints];
        float[] positions = new float[codePoints];
        int count = 0;
        float pen = -width / 2;
        float top = Float.MAX_VALUE;
        float bottom = -Float.MAX_VALUE;
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            i += Character.charCount(codePoint);
            Glyph glyph = atlas.glyph(codePoint);
            if (glyph.width() > 0 && glyph.height() > 0) {
                float x0 = pen + glyph.xOffset() * FONT_SCALE;
                float y0 = glyph.yOffset() * FONT_SCALE;
                float x1 = x0 + glyph.width() * FONT_SCALE;
                float y1 = y0 + glyph.height() * FONT_SCALE;
                boxes[4 * count] = x0;
                boxes[4 * count + 1] = y0;
                boxes[4 * count + 2] = x1;
                boxes[4 * count + 3] = y1;
                uvs[4 * count] = glyph.u0();
                uvs[4 * count + 1] = glyph.v0();
                uvs[4 * count + 2] = glyph.u1();
                uvs[4 * count + 3] = glyph.v1();
                pages[count] = glyph.page();
                positions[count] = width <= 0 ? 0 : (float) clamp01(((x0 + x1) / 2 + width / 2) / width);
                top = Math.min(top, y0);
                bottom = Math.max(bottom, y1);
                count++;
            }
            pen += glyph.advance() * FONT_SCALE;
        }
        float height = count == 0 ? 32 : bottom - top;
        float centerY = count == 0 ? 16 : top + height / 2;
        Prepared result = new Prepared(width, height, centerY, count, Arrays.copyOf(boxes, 4 * count),
                Arrays.copyOf(uvs, 4 * count), Arrays.copyOf(pages, count), Arrays.copyOf(positions, count));
        if (prepared.size() >= MAX_PREPARED) {
            Iterator<String> eldest = prepared.keySet().iterator();
            eldest.next();
            eldest.remove();
        }
        prepared.put(text, result);
        return result;
    }

    /** A line of text laid out in font pixels, centered on x = 0 with its line top at y = 0. */
    private static final class Prepared {
        final float width;
        final float height;
        final float centerY;
        /** The reference's unit for letter motion: the line's height over 9, Minecraft's font height. */
        final float lineScale;
        final int count;
        final float[] boxes;
        final float[] uvs;
        final int[] pages;
        /** Each glyph's center along the line, 0 at the left end and 1 at the right. */
        final float[] positions;

        Prepared(float width, float height, float centerY, int count, float[] boxes, float[] uvs, int[] pages,
                 float[] positions) {
            this.width = width;
            this.height = height;
            this.centerY = centerY;
            lineScale = height / 9;
            this.count = count;
            this.boxes = boxes;
            this.uvs = uvs;
            this.pages = pages;
            this.positions = positions;
        }
    }
}
