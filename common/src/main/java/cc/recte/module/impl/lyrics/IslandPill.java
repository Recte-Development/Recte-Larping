package cc.recte.module.impl.lyrics;

import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Shapes;
import cc.recte.platform.FontRole;
import cc.recte.platform.Texture;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The Island Lyrics pill: a small dot while nothing plays, growing into a pill with the song or the current lyric,
 * a spinning logo on the left and equalizer bars on the right, moved by springs. Drawn in element units: the
 * element is {@link #WIDTH} by {@link #HEIGHT} and the pill is centered in it. The layout and spring motion are
 * adapted from Lyrics Cord 2.1.0 by polishtraps85, under the MIT license (see assets/recte/lyrics/NOTICE.txt).
 */
public final class IslandPill {
    public static final int WIDTH = 300;
    public static final int HEIGHT = 20;
    private static final int IDLE_WIDTH = 44;
    private static final int IDLE_HEIGHT = 14;
    private static final FontRole FONT = FontRole.MEDIUM;
    private static final float FONT_SIZE = 10;
    private static final float LOGO_SIZE = 13;
    private static final long SWAP_NANOS = 380_000_000L;
    private static final long WORD_SWAP_NANOS = 150_000_000L;
    private static final long TEXT_NANOS = 520_000_000L;
    private static final long WORD_TEXT_NANOS = 200_000_000L;
    /** Logo turns per second while playing. */
    private static final double SPIN_SPEED = 1.6;
    private static final int SONG_COLOR = 0xFFB8B8C2;
    private static final int FILL = 0xF00C0C12;
    private static final int SHADOW = 0x30000000;
    private static final Line PREVIEW = new Line(Kind.LYRIC, "Island Lyrics preview line", "sample", true, 0);

    private final Spring width = new Spring(IDLE_WIDTH, 170, 19);
    private final Spring height = new Spring(IDLE_HEIGHT, 170, 19);
    private final Spring scroll = new Spring(0, 90, 18);
    private final Spring visibility = new Spring(0, 120, 20);
    private Line current = Line.IDLE;
    private Line previous = Line.IDLE;
    private long changedAt;
    private long lastFrame;
    private double logoAngle;

    public enum Display {
        LINE("Line"),
        WORD("Word"),
        KARAOKE("Karaoke");

        private final String label;

        Display(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        /** Line for a label no display has. */
        public static Display byLabel(String label) {
            for (Display display : values()) {
                if (display.label.equals(label)) {
                    return display;
                }
            }
            return LINE;
        }
    }

    /** The module's settings a frame is drawn with. */
    public static final class Style {
        final Display display;
        final double offsetSeconds;
        final boolean song;
        final boolean logo;
        final boolean equalizer;
        final int color;

        public Style(Display display, double offsetSeconds, boolean song, boolean logo, boolean equalizer, int color) {
            this.display = display;
            this.offsetSeconds = offsetSeconds;
            this.song = song;
            this.logo = logo;
            this.equalizer = equalizer;
            this.color = color;
        }
    }

    /** What the pill shows for a snapshot: nothing, the song, or the lyric being sung. */
    static Line line(LyricsService.Snapshot snapshot, long nanos, Style style) {
        MediaSession session = snapshot == null ? null : snapshot.playback();
        if (session == null || nanos - session.observedAt() > LyricLines.STALE_NANOS) {
            return Line.IDLE;
        }
        String key = session.key();
        TimedLyrics timed = snapshot.lyrics() == null ? null : snapshot.lyrics().timed();
        double position = Math.max(0, session.positionAt(nanos) + style.offsetSeconds);
        if (timed != null && session.isPlaying()) {
            int index = timed.cueAt(position);
            String text = timed.textAt(index, position);
            if (!Strings.isBlank(text)) {
                TimedLyrics.Cue cue = timed.cues().get(index);
                double next = index + 1 < timed.cues().size() ? timed.cues().get(index + 1).seconds()
                        : session.duration();
                double lineSeconds = Math.max(0.2, Math.min(TimedLyrics.MAX_LINE_SECONDS, next - cue.seconds()));
                double progress = Math.max(0, Math.min(1, (position - cue.seconds()) / lineSeconds));
                String lineKey = "l" + key + '\u001f' + index;
                if (style.display == Display.LINE) {
                    return new Line(Kind.LYRIC, text, lineKey, true, progress);
                }
                List<TimedLyrics.Word> words = cue.words(Math.min(next, cue.seconds() + TimedLyrics.MAX_LINE_SECONDS));
                int sung = TimedLyrics.wordAt(words, position);
                List<String> texts = new ArrayList<String>(words.size());
                for (TimedLyrics.Word word : words) {
                    texts.add(word.text());
                }
                if (style.display == Display.KARAOKE) {
                    return new Line(Kind.LYRIC, text, lineKey, true, progress, texts, sung, text);
                }
                return new Line(Kind.LYRIC, texts.get(sung), lineKey + '\u001f' + sung, true, 0, texts, sung, null);
            }
        }
        if (!style.song) {
            return Line.IDLE;
        }
        String song = Strings.isBlank(session.artist()) ? session.title()
                : session.title() + "  \u00b7  " + session.artist();
        return new Line(Kind.SONG, song, "s" + key, session.isPlaying(), 0);
    }

    /** False once the pill has shrunk away with nothing left to show. */
    public boolean isVisible(LyricsService.Snapshot snapshot, long nanos, Style style) {
        return line(snapshot, nanos, style).kind != Kind.IDLE || visibility.position >= 0.02f;
    }

    public void reset() {
        current = Line.IDLE;
        previous = Line.IDLE;
        width.snapTo(IDLE_WIDTH);
        height.snapTo(IDLE_HEIGHT);
        scroll.snapTo(0);
        visibility.snapTo(0);
        changedAt = 0;
        lastFrame = 0;
        logoAngle = 0;
    }

    /** Advances the springs to now and draws the pill for the snapshot, in an element at (x, y). */
    public void draw(Canvas canvas, float x, float y, Texture logo, LyricsService.Snapshot snapshot, long nanos,
                     Style style) {
        float seconds = lastFrame == 0 ? 0 : Math.min(0.05f, (nanos - lastFrame) / 1e9f);
        lastFrame = nanos;
        Line next = line(snapshot, nanos, style);
        if (!next.key.equals(current.key)) {
            previous = current;
            changedAt = nanos;
            if (next.kind == Kind.LYRIC) {
                scroll.snapTo(0);
            }
        }
        current = next;
        if (current.playing) {
            logoAngle = (logoAngle + seconds * SPIN_SPEED * Math.PI * 2) % (Math.PI * 2);
        }
        boolean idle = current.kind == Kind.IDLE;
        float shown = visibility.step(idle ? 0 : 1, seconds);
        float pillWidth = width.step(idle ? IDLE_WIDTH : targetWidth(canvas, current, style), seconds);
        float pillHeight = height.step(idle ? IDLE_HEIGHT : HEIGHT, seconds);
        if (shown < 0.02f) {
            return;
        }
        boolean wordSwap = style.display == Display.WORD && current.kind == Kind.LYRIC;
        float swap = easeOut(clamp01((nanos - changedAt) / (float) (wordSwap ? WORD_SWAP_NANOS : SWAP_NANOS)));
        float scrolled = 0;
        if (current.kind == Kind.LYRIC) {
            float overflow = textWidth(canvas, current.text) - (Math.round(pillWidth) - 50);
            scrolled = scroll.step(overflow <= 0 ? 0
                    : (float) Math.max(0, Math.min(overflow, current.progress * (overflow + 30) - 15)), seconds);
        }
        float reveal = clamp01((nanos - changedAt) / (float) (wordSwap ? WORD_TEXT_NANOS : TEXT_NANOS));
        pill(canvas, x, y, logo, Math.max(12, Math.round(pillWidth)), Math.max(8, Math.round(pillHeight)), shown, swap,
                reveal, scrolled, nanos, style);
    }

    /** The pill with a sample line, for placing it while nothing plays. */
    public void drawPreview(Canvas canvas, float x, float y, Texture logo, long nanos, Style style) {
        Line shownLine = current;
        current = PREVIEW;
        try {
            pill(canvas, x, y, logo, Math.round(targetWidth(canvas, PREVIEW, style)), HEIGHT, 1, 1, 1, 0, nanos, style);
        } finally {
            current = shownLine;
        }
    }

    private float targetWidth(Canvas canvas, Line line, Style style) {
        int padding = 62 - (style.logo ? 0 : 11) - (style.equalizer ? 0 : 14);
        float minimum = style.display == Display.WORD && line.kind == Kind.LYRIC ? 70 : 110;
        float text = 0;
        if (line.measure != null) {
            text = textWidth(canvas, line.measure);
        } else {
            for (String word : line.words) {
                text = Math.max(text, textWidth(canvas, word));
            }
        }
        return Math.max(minimum, Math.min(Math.max(minimum, WIDTH), text + padding));
    }

    private void pill(Canvas canvas, float x, float y, Texture logo, int pillWidth, int pillHeight, float shown,
                      float swap, float reveal, float scrolled, long nanos, Style style) {
        float left = x + (WIDTH - pillWidth) / 2;
        float top = y + (HEIGHT - pillHeight) / 2;
        float radius = pillHeight / 2;
        canvas.pushOpacity(shown);
        Shapes.glow(canvas, left, top, pillWidth, pillHeight, radius, 3, SHADOW, SHADOW);
        canvas.roundedRect(left, top, pillWidth, pillHeight, radius, FILL);
        canvas.pushClip(left + 2, top, pillWidth - 4, pillHeight);
        if (swap < 1 && previous.kind != Kind.IDLE) {
            canvas.pushOpacity((1 - swap) * 0.5);
            int shift = Math.round(swap * 3);
            line(canvas, previous, left - shift, top, pillWidth, pillHeight, logo, nanos, 0, 1, style);
            line(canvas, previous, left + shift, top, pillWidth, pillHeight, logo, nanos, 0, 1, style);
            canvas.popOpacity();
        }
        canvas.pushOpacity(swap);
        if (current.kind == Kind.IDLE) {
            double pulse = 0.5 + 0.5 * Math.sin(nanos / 9e8);
            canvas.circle(left + pillWidth / 2f, top + pillHeight / 2f, 2.2f,
                    Colors.multiplyAlpha(Theme.accent(), 0.55 + 0.35 * pulse));
        } else {
            line(canvas, current, left, top, pillWidth, pillHeight, logo, nanos, scrolled, reveal, style);
        }
        canvas.popOpacity();
        canvas.popClip();
        canvas.popOpacity();
    }

    private void line(Canvas canvas, Line line, float left, float top, int pillWidth, int pillHeight, Texture logo,
                      long nanos, float scrolled, float reveal, Style style) {
        float middle = top + pillHeight / 2f;
        if (style.logo) {
            logo(canvas, logo, left + 12, middle);
        }
        if (style.equalizer) {
            bars(canvas, left + pillWidth - 22, middle, line.playing, nanos);
        }
        float textLeft = left + (style.logo ? 23 : 12);
        float textSpace = pillWidth - (style.logo ? 23 : 12) - (style.equalizer ? 27 : 13);
        float textTop = top + (pillHeight - lineHeight(canvas)) / 2;
        if (line.kind != Kind.LYRIC) {
            text(canvas, ellipsize(canvas, line.text, textSpace), textLeft, textTop, SONG_COLOR);
            return;
        }
        int color = style.color | 0xFF000000;
        canvas.pushClip(textLeft - 1, top, textSpace + 2, pillHeight);
        if (line.sung >= 0 && style.display == Display.KARAOKE) {
            karaoke(canvas, line, textLeft - scrolled, textTop, color);
        } else {
            float textX = line.sung >= 0 ? textLeft + (textSpace - textWidth(canvas, line.text)) / 2
                    : textLeft - scrolled;
            if (reveal < 1) {
                revealLetters(canvas, line.text, textX, textTop, reveal, color);
            } else {
                text(canvas, line.text, textX, textTop, color);
            }
        }
        canvas.popClip();
    }

    /** The line's words, those sung so far lit. */
    private void karaoke(Canvas canvas, Line line, float x, float y, int color) {
        float space = textWidth(canvas, " ");
        float pen = 0;
        for (int i = 0; i < line.words.size(); i++) {
            String word = line.words.get(i);
            text(canvas, word, x + pen, y, i <= line.sung ? color : Colors.multiplyAlpha(color, 0.38));
            pen += textWidth(canvas, word) + space;
        }
    }

    /** Letters fading in and rising into place from left to right as reveal runs from 0 to 1. */
    private void revealLetters(Canvas canvas, String text, float x, float y, float reveal, int color) {
        float total = Math.max(1, textWidth(canvas, text));
        float pen = 0;
        for (int i = 0; i < text.length(); ) {
            int codePoint = text.codePointAt(i);
            i += Character.charCount(codePoint);
            String letter = new String(Character.toChars(codePoint));
            float letterWidth = textWidth(canvas, letter);
            float shown = clamp01((reveal - (pen + letterWidth / 2) / total * 0.5f) / 0.5f);
            if (shown > 0 && !Character.isWhitespace(codePoint)) {
                canvas.pushOpacity(shown);
                text(canvas, letter, x + pen, y + 4 * (1 - easeOut(shown)), color);
                canvas.popOpacity();
            }
            pen += letterWidth;
        }
    }

    private void logo(Canvas canvas, Texture logo, float centerX, float centerY) {
        canvas.pushTransform();
        canvas.translate(centerX, centerY);
        canvas.rotate((float) logoAngle);
        canvas.texture(logo, -LOGO_SIZE / 2, -LOGO_SIZE / 2, LOGO_SIZE, LOGO_SIZE, 0xFFFFFFFF);
        canvas.popTransform();
    }

    private static void bars(Canvas canvas, float x, float middle, boolean playing, long nanos) {
        double seconds = nanos / 1e9;
        int color = Colors.multiplyAlpha(Theme.accent(), 0.95);
        for (int i = 0; i < 4; i++) {
            float barHeight = playing
                    ? (float) (3 + 5 * Math.abs(Math.sin(seconds * (2.6 + i * 1.1) + i * 1.7)))
                    : 2.5f;
            canvas.roundedRect(x + i * 3.5f, middle - barHeight / 2, 2, Math.max(2, Math.round(barHeight)), 1, color);
        }
    }

    private static void text(Canvas canvas, String text, float x, float y, int argb) {
        float scale = FONT_SIZE / FONT.size();
        canvas.pushTransform();
        canvas.scale(scale, scale);
        canvas.text(FONT, text, x / scale, y / scale, argb);
        canvas.popTransform();
    }

    private static float textWidth(Canvas canvas, String text) {
        return canvas.width(FONT, text) * FONT_SIZE / FONT.size();
    }

    private static float lineHeight(Canvas canvas) {
        return canvas.lineHeight(FONT) * FONT_SIZE / FONT.size();
    }

    private static String ellipsize(Canvas canvas, String text, float width) {
        return canvas.ellipsize(FONT, text, width * FONT.size() / FONT_SIZE);
    }

    private static float easeOut(float t) {
        float rest = 1 - t;
        return 1 - rest * rest * rest;
    }

    private static float clamp01(float value) {
        return Math.max(0, Math.min(1, value));
    }

    enum Kind {
        IDLE,
        SONG,
        LYRIC
    }

    /** One state of the pill; a new key starts the swap animation. */
    static final class Line {
        static final Line IDLE = new Line(Kind.IDLE, "", "i", false, 0);

        final Kind kind;
        final String text;
        final String key;
        final boolean playing;
        /** How far through the line the song is, 0 to 1, for scrolling a long line along. */
        final double progress;
        /** With Word and Karaoke: the line's words, and the index of the one being sung. */
        final List<String> words;
        final int sung;
        /** The text the pill is sized for; null to size it for the widest word. */
        final String measure;

        Line(Kind kind, String text, String key, boolean playing, double progress) {
            this(kind, text, key, playing, progress, Collections.<String>emptyList(), -1, text);
        }

        Line(Kind kind, String text, String key, boolean playing, double progress, List<String> words, int sung,
             String measure) {
            this.kind = kind;
            this.text = text;
            this.key = key;
            this.playing = playing;
            this.progress = progress;
            this.words = words;
            this.sung = sung;
            this.measure = measure;
        }
    }

    /** A damped spring, stepped in slices of at most 8 ms so it stays stable at low frame rates. */
    private static final class Spring {
        float position;
        float velocity;
        final float stiffness;
        final float damping;

        Spring(float position, float stiffness, float damping) {
            this.position = position;
            this.stiffness = stiffness;
            this.damping = damping;
        }

        float step(float target, float seconds) {
            int slices = Math.max(1, (int) Math.ceil(seconds / 0.008f));
            float slice = seconds / slices;
            for (int i = 0; i < slices; i++) {
                velocity += (stiffness * (target - position) - damping * velocity) * slice;
                position += velocity * slice;
            }
            return position;
        }

        void snapTo(float value) {
            position = value;
            velocity = 0;
        }
    }
}
