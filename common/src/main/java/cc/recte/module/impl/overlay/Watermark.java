package cc.recte.module.impl.overlay;

import cc.recte.platform.Texture;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * The brand in the top-left corner: a logo tile beside a pill of segments. Laid out in element units and drawn at
 * {@link #SCALE} GUI pixels per unit.
 */
public final class Watermark {
    private static final float SCALE = 0.55f;
    /** Fractions of the free space left of and above the element. */
    private static final float ANCHOR_X = 0.015f;
    private static final float ANCHOR_Y = 0.02f;
    private static final int HEIGHT = 42;
    private static final int LOGO_TILE = 42;
    private static final int LOGO = 32;
    private static final int TILE_GAP = 6;
    private static final int PILL_TOP = 6;
    private static final int PILL_HEIGHT = 30;
    private static final int PADDING = 12;
    private static final int SEGMENT_GAP = 14;
    /** Three 3-unit bars a unit apart, then a gap before the frame rate. */
    private static final int BARS_WIDTH = 17;
    private static final float TEXT_SIZE = 13;
    private static final double[] BAR_SPEEDS = {5.2, 7.1, 4.3};
    private static final double[] BAR_PHASES = {0, 1.7, 3.1};
    private static final int WHITE = 0xFFFFFFFF;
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

    public static void draw(HudCanvas canvas, int screenWidth, int screenHeight, boolean logoOnRight, Texture logo,
                            List<Segment> segments) {
        int width = width(canvas, segments);
        canvas.place(Math.round(ANCHOR_X * Math.max(0, screenWidth - Math.round(width * SCALE))),
                Math.round(ANCHOR_Y * Math.max(0, screenHeight - Math.round(HEIGHT * SCALE))), SCALE);
        int logoX = logoOnRight ? width - LOGO_TILE : 0;
        canvas.panel(logoX, 0, LOGO_TILE, HEIGHT, 11, HudCanvas.TILE);
        canvas.texture(logo, logoX + (LOGO_TILE - LOGO) / 2f, (HEIGHT - LOGO) / 2f, LOGO, LOGO, WHITE);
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

        private Segment(Kind kind, String label) {
            this.kind = kind;
            this.label = label;
        }

        public static Segment name(String name) {
            return new Segment(Kind.NAME, name);
        }

        public static Segment frameRate(int framesPerSecond) {
            return new Segment(Kind.FRAME_RATE, framesPerSecond + " fps");
        }

        public static Segment clock(LocalTime time) {
            return new Segment(Kind.CLOCK, time.format(CLOCK));
        }

        int width(HudCanvas canvas) {
            int text = canvas.textWidth(label, TEXT_SIZE);
            return kind == Kind.FRAME_RATE ? BARS_WIDTH + text : text;
        }

        void draw(HudCanvas canvas, float x) {
            switch (kind) {
                case FRAME_RATE:
                    drawBars(canvas, x);
                    text(canvas, label, x + BARS_WIDTH, WHITE);
                    break;
                case CLOCK:
                    // The colon pulses once a second; the label is always HH:mm.
                    String hours = label.substring(0, 2);
                    double pulse = 0.55 + 0.45 * Math.cos(canvas.seconds() * 2 * Math.PI);
                    text(canvas, hours, x, WHITE);
                    text(canvas, ":", x + canvas.textWidth(hours, TEXT_SIZE), Colors.scaleAlpha(WHITE, pulse));
                    text(canvas, label.substring(3), x + canvas.textWidth(label.substring(0, 3), TEXT_SIZE), WHITE);
                    break;
                default:
                    text(canvas, label, x, WHITE);
            }
        }

        /** An equalizer of three bars in the accent color, 4 to 14 units tall, each bobbing at its own rate. */
        private static void drawBars(HudCanvas canvas, float x) {
            float bottom = PILL_TOP + 22;
            for (int i = 0; i < BAR_SPEEDS.length; i++) {
                double wave = 0.5 + 0.5 * Math.sin(canvas.seconds() * BAR_SPEEDS[i] + BAR_PHASES[i]);
                int height = 4 + (int) Math.round(10 * wave);
                canvas.roundedRect(x + i * 4, bottom - height, 3, height, 1, Accent.PRIMARY);
            }
        }

        private static void text(HudCanvas canvas, String text, float x, int argb) {
            canvas.text(text, x, PILL_TOP, PILL_HEIGHT, TEXT_SIZE, argb);
        }
    }

    private enum Kind {
        NAME,
        FRAME_RATE,
        CLOCK
    }
}
