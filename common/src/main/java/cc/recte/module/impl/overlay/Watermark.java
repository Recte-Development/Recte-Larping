package cc.recte.module.impl.overlay;

import cc.recte.platform.Texture;
import cc.recte.theme.Theme;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** The logo tile beside a pill of segments: the player, the server, the frame rate and the time. */
public final class Watermark {
    private static final int HEIGHT = 42;
    private static final int LOGO_TILE = 42;
    private static final int LOGO = 32;
    private static final int TILE_GAP = 6;
    private static final int PILL_TOP = 6;
    private static final int PILL_HEIGHT = 30;
    private static final int PADDING = 12;
    private static final int SEGMENT_GAP = 14;
    /** The player's face and the gap after it. */
    private static final int FACE_WIDTH = 22;
    private static final int FACE = 16;
    /** Three 3-unit bars a unit apart, then a gap before the frame rate. */
    private static final int BARS_WIDTH = 17;
    private static final float TEXT_SIZE = 13;
    /** Longest player name and server address, in units; about ten ems. */
    private static final int MAX_NAME_WIDTH = 130;
    private static final int MAX_SERVER_WIDTH = 154;
    private static final double[] BAR_SPEEDS = {5.2, 7.1, 4.3};
    private static final double[] BAR_PHASES = {0, 1.7, 3.1};
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    private Watermark() {
    }

    /** Units wide; just the logo tile without segments. */
    static int width(HudCanvas canvas, List<Segment> segments) {
        if (segments.isEmpty()) {
            return LOGO_TILE;
        }
        int width = LOGO_TILE + TILE_GAP + 2 * PADDING + (segments.size() - 1) * SEGMENT_GAP;
        for (Segment segment : segments) {
            width += segment.width(canvas);
        }
        return width;
    }

    public static void draw(HudCanvas canvas, boolean logoOnRight, Texture logo, List<Segment> segments) {
        int width = width(canvas, segments);
        canvas.place(HudElement.WATERMARK, width, HEIGHT);
        int logoX = logoOnRight ? width - LOGO_TILE : 0;
        canvas.panel(logoX, 0, LOGO_TILE, HEIGHT, 11, HudCanvas.TILE);
        canvas.texture(logo, logoX + (LOGO_TILE - LOGO) / 2f, (HEIGHT - LOGO) / 2f, LOGO, LOGO, HudCanvas.WHITE);
        if (segments.isEmpty()) {
            return;
        }
        int pillX = logoOnRight ? 0 : LOGO_TILE + TILE_GAP;
        canvas.panel(pillX, PILL_TOP, width - LOGO_TILE - TILE_GAP, PILL_HEIGHT, 8, HudCanvas.TILE);
        float x = pillX + PADDING;
        for (Segment segment : segments) {
            segment.draw(canvas, x);
            x += segment.width(canvas) + SEGMENT_GAP;
        }
    }

    public static final class Segment {
        private final Kind kind;
        private final String label;
        /** The player's skin for the user segment; null without a player. */
        private final Texture skin;

        private Segment(Kind kind, String label, Texture skin) {
            this.kind = kind;
            this.label = label;
            this.skin = skin;
        }

        /** The player's face and name; the face is left out without a skin. */
        public static Segment user(String name, Texture skin) {
            return new Segment(Kind.USER, name, skin);
        }

        /** The server address, or "singleplayer". */
        public static Segment server(String address) {
            return new Segment(Kind.SERVER, address, null);
        }

        public static Segment frameRate(int framesPerSecond) {
            return new Segment(Kind.FRAME_RATE, framesPerSecond + " fps", null);
        }

        public static Segment clock(LocalTime time) {
            return new Segment(Kind.CLOCK, time.format(CLOCK), null);
        }

        int width(HudCanvas canvas) {
            int text = canvas.textWidth(shownLabel(canvas), TEXT_SIZE);
            switch (kind) {
                case USER:
                    return FACE_WIDTH + text;
                case FRAME_RATE:
                    return BARS_WIDTH + text;
                default:
                    return text;
            }
        }

        private String shownLabel(HudCanvas canvas) {
            switch (kind) {
                case USER:
                    return canvas.ellipsize(label, TEXT_SIZE, MAX_NAME_WIDTH);
                case SERVER:
                    return canvas.ellipsize(label, TEXT_SIZE, MAX_SERVER_WIDTH);
                default:
                    return label;
            }
        }

        void draw(HudCanvas canvas, float x) {
            switch (kind) {
                case USER:
                    if (skin != null) {
                        canvas.face(skin, x, PILL_TOP + 7, FACE);
                    }
                    text(canvas, shownLabel(canvas), x + FACE_WIDTH, HudCanvas.WHITE);
                    break;
                case FRAME_RATE:
                    drawBars(canvas, x);
                    text(canvas, label, x + BARS_WIDTH, HudCanvas.WHITE);
                    break;
                case CLOCK:
                    // The colon pulses once a second; the label is always HH:mm.
                    String hours = label.substring(0, 2);
                    double pulse = 0.55 + 0.45 * Math.cos(canvas.seconds() * 2 * Math.PI);
                    text(canvas, hours, x, HudCanvas.WHITE);
                    text(canvas, ":", x + canvas.textWidth(hours, TEXT_SIZE), Colors.scaleAlpha(HudCanvas.WHITE, pulse));
                    text(canvas, label.substring(3), x + canvas.textWidth(label.substring(0, 3), TEXT_SIZE),
                            HudCanvas.WHITE);
                    break;
                default:
                    text(canvas, shownLabel(canvas), x, HudCanvas.WHITE);
            }
        }

        /** An equalizer of three bars in the accent color, 4 to 14 units tall, each bobbing at its own rate. */
        private static void drawBars(HudCanvas canvas, float x) {
            float bottom = PILL_TOP + 22;
            for (int i = 0; i < BAR_SPEEDS.length; i++) {
                double wave = 0.5 + 0.5 * Math.sin(canvas.seconds() * BAR_SPEEDS[i] + BAR_PHASES[i]);
                int height = 4 + (int) Math.round(10 * wave);
                canvas.roundedRect(x + i * 4, bottom - height, 3, height, 1, Theme.accent());
            }
        }

        private static void text(HudCanvas canvas, String text, float x, int argb) {
            canvas.text(text, x, PILL_TOP, PILL_HEIGHT, TEXT_SIZE, argb);
        }
    }

    private enum Kind {
        USER,
        SERVER,
        FRAME_RATE,
        CLOCK
    }
}
