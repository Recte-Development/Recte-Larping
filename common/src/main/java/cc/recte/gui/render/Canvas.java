package cc.recte.gui.render;

import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Renderer;
import cc.recte.platform.Texture;
import cc.recte.theme.Colors;

import java.util.ArrayList;
import java.util.List;

/**
 * What GUI code draws with: the platform renderer and fonts for one frame, plus an opacity stack that scales every
 * color's alpha (for fades), and clips that follow the current transform. The platform renderer's own clips are in
 * screen pixels and ignore transforms; here a clip uses the same coordinates as the drawing around it.
 */
public final class Canvas implements Renderer {
    private static final String ELLIPSIS = "\u2026";
    private static final int MAX_DEPTH = 16;

    private final Renderer target;
    private final Fonts fonts;
    private final float[] opacityStack = new float[MAX_DEPTH];
    private int opacityDepth;
    private float opacity = 1f;
    private final float[] transformStack = new float[MAX_DEPTH * 4];
    private int transformDepth;
    private float scaleX = 1f;
    private float scaleY = 1f;
    private float offsetX;
    private float offsetY;
    // Translation and scale stop describing the mapping to the screen once anything rotates, so clips are refused.
    private final boolean[] rotatedStack = new boolean[MAX_DEPTH];
    private boolean rotated;

    public Canvas(Renderer target, Fonts fonts) {
        this.target = target;
        this.fonts = fonts;
    }

    /** Multiplies the alpha of everything drawn until the matching {@link #popOpacity}. */
    public void pushOpacity(double factor) {
        opacityStack[opacityDepth++] = opacity;
        opacity *= (float) Math.max(0.0, Math.min(1.0, factor));
    }

    public void popOpacity() {
        opacity = opacityStack[--opacityDepth];
    }

    private int fade(int argb) {
        return opacity >= 1f ? argb : Colors.multiplyAlpha(argb, opacity);
    }

    @Override
    public void rect(float x, float y, float width, float height, int argb) {
        target.rect(x, y, width, height, fade(argb));
    }

    @Override
    public void verticalGradient(float x, float y, float width, float height, int topArgb, int bottomArgb) {
        target.verticalGradient(x, y, width, height, fade(topArgb), fade(bottomArgb));
    }

    @Override
    public void horizontalGradient(float x, float y, float width, float height, int leftArgb, int rightArgb) {
        target.horizontalGradient(x, y, width, height, fade(leftArgb), fade(rightArgb));
    }

    @Override
    public void roundedRect(float x, float y, float width, float height, float radius, int argb) {
        target.roundedRect(x, y, width, height, radius, fade(argb));
    }

    @Override
    public void roundedOutline(float x, float y, float width, float height, float radius, float thickness, int argb) {
        target.roundedOutline(x, y, width, height, radius, thickness, fade(argb));
    }

    @Override
    public void circle(float centerX, float centerY, float radius, int argb) {
        target.circle(centerX, centerY, radius, fade(argb));
    }

    @Override
    public void texture(Texture texture, float x, float y, float width, float height, int tintArgb) {
        target.texture(texture, x, y, width, height, fade(tintArgb));
    }

    @Override
    public void texture(Texture texture, float x, float y, float width, float height,
                        float u0, float v0, float u1, float v1, int tintArgb) {
        target.texture(texture, x, y, width, height, u0, v0, u1, v1, fade(tintArgb));
    }

    @Override
    public void text(FontRole font, String text, float x, float y, int argb, boolean shadow) {
        target.text(font, text, x, y, fade(argb), shadow);
    }

    public void text(FontRole font, String text, float x, float y, int argb) {
        target.text(font, text, x, y, fade(argb), false);
    }

    /** The text with copies offset around a circle behind it, like the reference's outlined labels. */
    public void outlinedText(FontRole font, String text, float x, float y, int argb, int outlineArgb, float radius) {
        if (Colors.alpha(outlineArgb) > 0) {
            for (int i = 0; i < 8; i++) {
                double angle = i * Math.PI / 4.0;
                text(font, text, x + (float) Math.cos(angle) * radius, y + (float) Math.sin(angle) * radius,
                        outlineArgb);
            }
        }
        text(font, text, x, y, argb);
    }

    /**
     * The clip rectangle is in current local coordinates. Clips stay axis-aligned, so pushing one inside a rotated
     * transform throws {@link IllegalStateException}: clip first, then rotate.
     */
    @Override
    public void pushClip(float x, float y, float width, float height) {
        if (rotated) {
            throw new IllegalStateException("Cannot clip inside a rotated transform; push the clip before rotating");
        }
        target.pushClip(offsetX + x * scaleX, offsetY + y * scaleY, width * scaleX, height * scaleY);
    }

    @Override
    public void popClip() {
        target.popClip();
    }

    @Override
    public void pushTransform() {
        rotatedStack[transformDepth] = rotated;
        int base = transformDepth++ * 4;
        transformStack[base] = scaleX;
        transformStack[base + 1] = scaleY;
        transformStack[base + 2] = offsetX;
        transformStack[base + 3] = offsetY;
        target.pushTransform();
    }

    @Override
    public void translate(float x, float y) {
        offsetX += x * scaleX;
        offsetY += y * scaleY;
        target.translate(x, y);
    }

    @Override
    public void scale(float x, float y) {
        scaleX *= x;
        scaleY *= y;
        target.scale(x, y);
    }

    @Override
    public void player(float x, float y, float width, float height, float yaw) {
        target.player(x, y, width, height, yaw);
    }

    @Override
    public void blurBehind(float x, float y, float width, float height, float cornerRadius, float blurRadius) {
        target.blurBehind(x, y, width, height, cornerRadius, blurRadius);
    }

    /** Clockwise on screen around the current origin, until the enclosing {@link #popTransform}. */
    @Override
    public void rotate(float radians) {
        rotated = true;
        target.rotate(radians);
    }

    @Override
    public void popTransform() {
        rotated = rotatedStack[transformDepth - 1];
        int base = --transformDepth * 4;
        scaleX = transformStack[base];
        scaleY = transformStack[base + 1];
        offsetX = transformStack[base + 2];
        offsetY = transformStack[base + 3];
        target.popTransform();
    }

    public float width(FontRole font, String text) {
        return fonts.width(font, text);
    }

    public float lineHeight(FontRole font) {
        return fonts.lineHeight(font);
    }

    /** The text, or its longest prefix that fits with an ellipsis appended; empty if not even the ellipsis fits. */
    public String ellipsize(FontRole font, String text, float maxWidth) {
        if (fonts.width(font, text) <= maxWidth) {
            return text;
        }
        int end = text.length();
        while (end > 0) {
            end = text.offsetByCodePoints(end, -1);
            String candidate = text.substring(0, end) + ELLIPSIS;
            if (fonts.width(font, candidate) <= maxWidth) {
                return end == 0 ? "" : candidate;
            }
        }
        return "";
    }

    /** Greedy word wrap that keeps the text's line breaks; a word wider than the line is broken by code points. */
    public List<String> wrap(FontRole font, String text, float maxWidth) {
        List<String> lines = new ArrayList<String>();
        for (String paragraph : text.split("\n")) {
            wrapParagraph(font, paragraph, maxWidth, lines);
        }
        return lines;
    }

    private void wrapParagraph(FontRole font, String text, float maxWidth, List<String> lines) {
        StringBuilder line = new StringBuilder();
        for (String word : text.trim().split("\\s+")) {
            if (word.isEmpty()) {
                continue;
            }
            String joined = line.length() == 0 ? word : line + " " + word;
            if (fonts.width(font, joined) <= maxWidth) {
                line.setLength(0);
                line.append(joined);
                continue;
            }
            if (line.length() > 0) {
                lines.add(line.toString());
                line.setLength(0);
            }
            while (fonts.width(font, word) > maxWidth && word.codePointCount(0, word.length()) > 1) {
                int end = word.offsetByCodePoints(0, 1);
                while (end < word.length() && fonts.width(font, word.substring(0, word.offsetByCodePoints(end, 1))) <= maxWidth) {
                    end = word.offsetByCodePoints(end, 1);
                }
                lines.add(word.substring(0, end));
                word = word.substring(end);
            }
            line.append(word);
        }
        if (line.length() > 0) {
            lines.add(line.toString());
        }
    }
}
