package cc.recte.module.impl.misc;

import cc.recte.font.FontAtlas;
import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Renderer;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Chat text in Inter. The reference client draws chat in Inter Medium at 11 GUI pixels, its baseline 8 below the
 * line's top, and falls back to the game's font for characters Inter cannot show. A version reads a line into
 * {@link Run}s, lays them out here, and draws the Inter parts through Recte's renderer; the game-font parts keep
 * the game's own drawing. Distances are in chat units, where the game's font is 9 high.
 */
public final class ChatText {
    public static final int BOLD = 1;
    public static final int ITALIC = 2;
    public static final int UNDERLINED = 4;
    public static final int STRIKETHROUGH = 8;
    public static final int OBFUSCATED = 16;

    /** From the size Recte rasterizes Inter Medium at to the reference's 11. */
    static final float SCALE = 11 / FontRole.MEDIUM.size();
    /** The game font's baseline, 7 below the line's top, plus the reference's 1 unit shift down. */
    static final float BASELINE = 8;
    // Vanilla's chat colors, in the order of their legacy formatting codes.
    private static final int[] LEGACY_COLORS = {
            0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
            0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};
    private static final String LEGACY_CODES = "0123456789abcdefklmnor";
    // The formats of the codes k to o.
    private static final int[] LEGACY_FORMATS = {OBFUSCATED, BOLD, STRIKETHROUGH, UNDERLINED, ITALIC};
    private static final String SCRAMBLE_POOL = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";

    private final GameFont gameFont;
    // Characters of each face by their advance in half units, for obfuscated text that keeps its width.
    private final Map<FontRole, TreeMap<Integer, String>> scramblePools =
            new EnumMap<FontRole, TreeMap<Integer, String>>(FontRole.class);

    public ChatText(GameFont gameFont) {
        this.gameFont = gameFont;
    }

    /** For versions whose game font reads legacy formatting codes: measures through the platform's game font. */
    public static ChatText legacy(Fonts fonts) {
        return new ChatText((run, part) -> fonts.width(FontRole.MINECRAFT, legacyFormats(run.formats) + part));
    }

    /** The game's own font, for the parts of a line Inter does not draw. */
    public interface GameFont {
        /** Width of the text drawn in the game's font in the run's style. */
        float width(Run run, String text);
    }

    /** Text in one style, as a version reads it from a line. */
    public static final class Run {
        final String text;
        final int rgb;
        final int formats;
        final boolean gameFontOnly;
        final Object style;

        /**
         * rgb is 0xRRGGBB, or -1 for the color the whole line is drawn in; formats combines {@link #BOLD} and the
         * other format flags. gameFontOnly marks text only the game's font can draw, such as text in a style with
         * its own font. style is the version's own style object, kept for its game-font drawing and hit tests.
         */
        public Run(String text, int rgb, int formats, boolean gameFontOnly, Object style) {
            this.text = text;
            this.rgb = rgb;
            this.formats = formats;
            this.gameFontOnly = gameFontOnly;
            this.style = style;
        }

        public String text() {
            return text;
        }

        public int rgb() {
            return rgb;
        }

        public boolean has(int format) {
            return (formats & format) != 0;
        }

        public Object style() {
            return style;
        }

        public Run withRgb(int rgb) {
            return new Run(text, rgb, formats, gameFontOnly, style);
        }
    }

    /** Part of a run drawn in one font, starting x from the line's left. */
    public static final class Segment {
        final Run run;
        final String text;
        final boolean inter;
        final float x;
        final float width;

        Segment(Run run, String text, boolean inter, float x, float width) {
            this.run = run;
            this.text = text;
            this.inter = inter;
            this.x = x;
            this.width = width;
        }

        public Run run() {
            return run;
        }

        public String text() {
            return text;
        }

        /** Drawn in Inter by {@link #drawInter}; otherwise left to the game's font. */
        public boolean inter() {
            return inter;
        }

        public float x() {
            return x;
        }

        public float width() {
            return width;
        }
    }

    /** Splits each run where it changes between Inter and the game's font, and places the parts side by side. */
    public List<Segment> layout(List<Run> runs) {
        List<Segment> segments = new ArrayList<Segment>();
        float x = 0;
        for (Run run : runs) {
            String text = run.text;
            if (run.gameFontOnly) {
                float width = gameFont.width(run, text);
                segments.add(new Segment(run, text, false, x, width));
                x += width;
                continue;
            }
            FontRole face = face(run.formats);
            int start = 0;
            while (start < text.length()) {
                boolean inter = displayable(face, text.codePointAt(start));
                int end = start + Character.charCount(text.codePointAt(start));
                while (end < text.length() && displayable(face, text.codePointAt(end)) == inter) {
                    end += Character.charCount(text.codePointAt(end));
                }
                String part = text.substring(start, end);
                float width = inter ? FontAtlas.of(face).width(part) * SCALE : gameFont.width(run, part);
                segments.add(new Segment(run, part, inter, x, width));
                x += width;
                start = end;
            }
        }
        return segments;
    }

    /** Places the runs side by side, all in the game's font. */
    public List<Segment> layoutInGameFont(List<Run> runs) {
        List<Segment> segments = new ArrayList<Segment>(runs.size());
        float x = 0;
        for (Run run : runs) {
            float width = gameFont.width(run, run.text);
            segments.add(new Segment(run, run.text, false, x, width));
            x += width;
        }
        return segments;
    }

    public static float width(List<Segment> segments) {
        if (segments.isEmpty()) {
            return 0;
        }
        Segment last = segments.get(segments.size() - 1);
        return last.x + last.width;
    }

    /**
     * Draws the Inter segments of a line whose top left is (x, y): in the line's color unless a run has its own, at
     * that alpha from 0 to 1, with vanilla's shadow if asked. Italic text stays upright, since the renderer cannot
     * slant it.
     */
    public void drawInter(Renderer renderer, List<Segment> segments, float x, float y, int lineRgb, float alpha,
                          boolean shadow) {
        int a = Math.round(Math.max(0, Math.min(1, alpha)) * 255);
        if (a == 0) {
            return;
        }
        for (Segment segment : segments) {
            if (!segment.inter) {
                continue;
            }
            int rgb = segment.run.rgb >= 0 ? segment.run.rgb : lineRgb & 0xFFFFFF;
            FontRole face = face(segment.run.formats);
            String text = segment.run.has(OBFUSCATED) ? scramble(face, segment.text) : segment.text;
            float left = x + segment.x;
            if (shadow) {
                // Vanilla's shadow: one unit down and right, a quarter as bright.
                draw(renderer, face, text, segment, left + 1, y + 1, a << 24 | (rgb & 0xFCFCFC) >> 2);
            }
            draw(renderer, face, text, segment, left, y, a << 24 | rgb);
        }
    }

    private static void draw(Renderer renderer, FontRole face, String text, Segment segment, float x, float y,
                             int argb) {
        renderer.pushTransform();
        renderer.translate(x, y + BASELINE - FontAtlas.of(face).ascent() * SCALE);
        renderer.scale(SCALE, SCALE);
        renderer.text(face, text, 0, 0, argb, false);
        renderer.popTransform();
        // Where vanilla draws its lines for the game's font.
        if (segment.run.has(UNDERLINED)) {
            renderer.rect(x - 1, y + 8, segment.width + 1, 1, argb);
        }
        if (segment.run.has(STRIKETHROUGH)) {
            renderer.rect(x, y + 3.5f, segment.width, 1, argb);
        }
    }

    /**
     * Draws the game-font segments through the renderer's game font, with their formats as legacy formatting codes,
     * for versions whose game-font text has nothing a code cannot say.
     */
    public static void drawGameFont(Renderer renderer, List<Segment> segments, float x, float y, int lineRgb,
                                    float alpha, boolean shadow) {
        int a = Math.round(Math.max(0, Math.min(1, alpha)) * 255);
        if (a == 0) {
            return;
        }
        for (Segment segment : segments) {
            if (!segment.inter) {
                int rgb = segment.run.rgb >= 0 ? segment.run.rgb : lineRgb & 0xFFFFFF;
                renderer.text(FontRole.MINECRAFT, legacyFormats(segment.run.formats) + segment.text, x + segment.x,
                        y, a << 24 | rgb, shadow);
            }
        }
    }

    /** The legacy formatting codes for the format flags, as the game's font reads them after a color. */
    public static String legacyFormats(int formats) {
        StringBuilder codes = new StringBuilder();
        if ((formats & OBFUSCATED) != 0) {
            codes.append("§k");
        }
        if ((formats & BOLD) != 0) {
            codes.append("§l");
        }
        if ((formats & STRIKETHROUGH) != 0) {
            codes.append("§m");
        }
        if ((formats & UNDERLINED) != 0) {
            codes.append("§n");
        }
        if ((formats & ITALIC) != 0) {
            codes.append("§o");
        }
        return codes.toString();
    }

    /** Reads text with legacy formatting codes into runs, as the game's font draws it. */
    public static List<Run> parseLegacy(String text) {
        List<Run> runs = new ArrayList<Run>();
        LegacyStyle style = new LegacyStyle();
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < text.length()) {
                if (current.length() > 0) {
                    runs.add(new Run(current.toString(), style.rgb, style.formats, false, null));
                    current.setLength(0);
                }
                style.apply(text.charAt(++i));
                continue;
            }
            current.append(c);
        }
        if (current.length() > 0) {
            runs.add(new Run(current.toString(), style.rgb, style.formats, false, null));
        }
        return runs;
    }

    /** Width of text with legacy formatting codes, as {@link #layout} lays out what {@link #parseLegacy} reads. */
    public float legacyWidth(String text) {
        LegacyStyle style = new LegacyStyle();
        float width = 0;
        for (int i = 0; i < text.length(); ) {
            if (text.charAt(i) == '§' && i + 1 < text.length()) {
                style.apply(text.charAt(i + 1));
                i += 2;
                continue;
            }
            int codePoint = text.codePointAt(i);
            width += advance(codePoint, style.formats);
            i += Character.charCount(codePoint);
        }
        return width;
    }

    /**
     * The longest start of text with legacy formatting codes that fits in the width, codes included, as vanilla's
     * trimStringToWidth gives for its own font.
     */
    public String trimLegacy(String text, float width) {
        LegacyStyle style = new LegacyStyle();
        float used = 0;
        for (int i = 0; i < text.length(); ) {
            if (text.charAt(i) == '§' && i + 1 < text.length()) {
                style.apply(text.charAt(i + 1));
                i += 2;
                continue;
            }
            int codePoint = text.codePointAt(i);
            used += advance(codePoint, style.formats);
            if (used > width) {
                return text.substring(0, i);
            }
            i += Character.charCount(codePoint);
        }
        return text;
    }

    private float advance(int codePoint, int formats) {
        float inter = interAdvance(codePoint, (formats & BOLD) != 0);
        if (inter >= 0) {
            return inter;
        }
        String character = new String(Character.toChars(codePoint));
        return gameFont.width(new Run(character, -1, formats, false, null), character);
    }

    /** The character's advance in Inter, in the bold face if asked, or -1 when Inter cannot show it. */
    public static float interAdvance(int codePoint, boolean bold) {
        FontRole face = bold ? FontRole.SEMIBOLD : FontRole.MEDIUM;
        return displayable(face, codePoint) ? FontAtlas.of(face).glyph(codePoint).advance() * SCALE : -1;
    }

    private static FontRole face(int formats) {
        return (formats & BOLD) != 0 ? FontRole.SEMIBOLD : FontRole.MEDIUM;
    }

    /** FontAtlas gives every character it cannot display the same missing glyph, and supplementary characters too. */
    private static boolean displayable(FontRole face, int codePoint) {
        FontAtlas atlas = FontAtlas.of(face);
        return atlas.glyph(codePoint) != atlas.glyph(Character.MAX_CODE_POINT);
    }

    /** Swaps each character for a random one about as wide, as vanilla draws obfuscated text. */
    private String scramble(FontRole face, String text) {
        TreeMap<Integer, String> pools = scramblePools.get(face);
        FontAtlas atlas = FontAtlas.of(face);
        if (pools == null) {
            pools = new TreeMap<Integer, String>();
            for (int i = 0; i < SCRAMBLE_POOL.length(); i++) {
                char c = SCRAMBLE_POOL.charAt(i);
                int key = Math.round(atlas.glyph(c).advance() * 2);
                String pool = pools.get(key);
                pools.put(key, pool == null ? String.valueOf(c) : pool + c);
            }
            scramblePools.put(face, pools);
        }
        StringBuilder scrambled = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            i += Character.charCount(codePoint);
            if (Character.isWhitespace(codePoint)) {
                scrambled.appendCodePoint(codePoint);
                continue;
            }
            String pool = nearest(pools, Math.round(atlas.glyph(codePoint).advance() * 2));
            scrambled.append(pool.charAt(ThreadLocalRandom.current().nextInt(pool.length())));
        }
        return scrambled.toString();
    }

    private static String nearest(TreeMap<Integer, String> pools, int key) {
        Map.Entry<Integer, String> below = pools.floorEntry(key);
        Map.Entry<Integer, String> above = pools.ceilingEntry(key);
        if (below == null) {
            return above.getValue();
        }
        if (above == null) {
            return below.getValue();
        }
        return key - below.getKey() <= above.getKey() - key ? below.getValue() : above.getValue();
    }

    /** The color and formats legacy formatting codes have set so far. */
    private static final class LegacyStyle {
        int rgb = -1;
        int formats;

        void apply(char code) {
            int index = LEGACY_CODES.indexOf(Character.toLowerCase(code));
            if (index < 16) {
                // A color clears the formats; vanilla draws an unknown code as white.
                rgb = LEGACY_COLORS[index < 0 ? 15 : index];
                formats = 0;
            } else if (index == 21) {
                rgb = -1;
                formats = 0;
            } else {
                formats |= LEGACY_FORMATS[index - 16];
            }
        }
    }
}
