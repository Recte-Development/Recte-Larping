package cc.recte.module.impl.overlay;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The player's horizontal speed over the last two seconds as a smooth curve, with the latest speed above it. */
public final class SpeedGraph {
    static final int WIDTH = 172;
    static final int HEIGHT = 72;
    private static final int HISTORY = 120;
    /** Samples on the graph: the last two seconds. */
    private static final int SHOWN = 40;
    /** More than this many blocks per second is a teleport, which starts the history over. */
    private static final double TELEPORT_SPEED = 16 * 20;
    private static final int HEADER_HEIGHT = 30;
    private static final int RADIUS = 12;
    private static final int GRAPH_LEFT = 12;
    private static final int GRAPH_WIDTH = 148;
    private static final int GRAPH_BOTTOM = 63;
    private static final int GRAPH_HEIGHT = 25;
    private static final float TEXT_SIZE = 13;
    private static final float UNIT_SIZE = 10.4f;
    private static final String UNIT = " bps";
    /** The axis never shows less than this many blocks per second. */
    private static final double MIN_SCALE = 6;
    private static final int DARK_INK = 0xFF181B20;
    private static final int LIGHT_INK = 0xFFF0F1F3;

    private final ArrayDeque<Double> history = new ArrayDeque<Double>();
    private double scale = MIN_SCALE;
    private long lastNanos;

    public static final class Look {
        final int header;
        final int background;
        final int line;
        final boolean card;

        /** Header and background colors are used only without the card background. */
        public Look(int header, int background, int line, boolean card) {
            this.header = header;
            this.background = background;
            this.line = line;
            this.card = card;
        }
    }

    /** Records one tick's speed in blocks per second. */
    public void sample(double speed) {
        if (speed > TELEPORT_SPEED) {
            history.clear();
            return;
        }
        history.addLast(speed);
        if (history.size() > HISTORY) {
            history.removeFirst();
        }
    }

    public void reset() {
        history.clear();
        scale = MIN_SCALE;
        lastNanos = 0;
    }

    /** Draws the recorded speeds, or a gentle wave in the editor. */
    public void draw(HudCanvas canvas, Look look, long nanos, boolean preview) {
        List<Double> values = preview ? previewValues() : recent();
        double max = 0;
        for (double value : values) {
            max = Math.max(max, value);
        }
        double target = Math.max(MIN_SCALE, 1.15 * max);
        double seconds = lastNanos == 0 ? 1 : Math.max(0, Math.min(0.25, (nanos - lastNanos) / 1e9));
        lastNanos = nanos;
        scale += (target - scale) * (1 - Math.exp(-6 * seconds));
        double shownScale = preview ? target : Math.max(scale, max);
        double latest = preview ? 4.3 : values.isEmpty() ? 0 : values.get(values.size() - 1);

        canvas.place(HudElement.SPEED, WIDTH, HEIGHT);
        int header = look.card ? HudCanvas.TILE : look.header;
        canvas.pushClip(0, HEADER_HEIGHT, WIDTH, HEIGHT - HEADER_HEIGHT);
        canvas.roundedRect(0, 0, WIDTH, HEIGHT, RADIUS, look.card ? HudCanvas.BODY : look.background);
        canvas.popClip();
        canvas.pushClip(0, 0, WIDTH, HEADER_HEIGHT);
        canvas.roundedRect(0, 0, WIDTH, HEIGHT, RADIUS, header);
        canvas.popClip();
        canvas.glow(0, 0, WIDTH, HEIGHT, RADIUS);
        canvas.sweep(0, 0, WIDTH, HEIGHT, RADIUS);
        if (look.card) {
            canvas.roundedRect(2, HEADER_HEIGHT, WIDTH - 4, 1, 0.5f, HudCanvas.DIVIDER);
        }
        int ink = luminance(header) > 150 ? DARK_INK : LIGHT_INK;
        canvas.text("Speed", 12, 0, HEADER_HEIGHT, TEXT_SIZE, ink);
        String number = String.format(Locale.ROOT, "%.2f", latest);
        float unitX = 160 - canvas.textWidth(UNIT, UNIT_SIZE);
        canvas.text(number, unitX - canvas.textWidth(number, TEXT_SIZE), 0, HEADER_HEIGHT, TEXT_SIZE, ink);
        // Shifted so both sizes share the number's baseline.
        canvas.text(UNIT, unitX, 0.3645f * (TEXT_SIZE - UNIT_SIZE), HEADER_HEIGHT, UNIT_SIZE, Colors.scaleAlpha(ink, 0.55));

        float middle = Math.round(graphY(shownScale / 2, shownScale));
        for (int dash = 0; dash < GRAPH_WIDTH; dash += 6) {
            canvas.rect(GRAPH_LEFT + dash, middle, 3, 1, Colors.scaleAlpha(look.line, 0.1));
        }
        canvas.rect(GRAPH_LEFT, GRAPH_BOTTOM, GRAPH_WIDTH, 1, Colors.scaleAlpha(look.line, 0.16));
        if (values.size() < 2) {
            return;
        }
        int intervals = values.size() - 1;
        int area = Colors.scaleAlpha(look.line, 0.26);
        for (int column = 0; column <= GRAPH_WIDTH; column++) {
            float top = graphY(curve(values, (double) column * intervals / GRAPH_WIDTH), shownScale);
            canvas.verticalGradient(GRAPH_LEFT + column, top, 1, GRAPH_BOTTOM - top, area, area & 0xFFFFFF);
        }
        float previousX = GRAPH_LEFT;
        float previousY = graphY(values.get(0), shownScale);
        for (int step = 1; step <= intervals * 4; step++) {
            double position = step / 4.0;
            float x = (float) (GRAPH_LEFT + position * GRAPH_WIDTH / intervals);
            float y = graphY(curve(values, position), shownScale);
            canvas.line(previousX, previousY, x, y, 1.5f, look.line);
            previousX = x;
            previousY = y;
        }
        canvas.roundedRect(previousX - 3.5f, previousY - 3.5f, 7, 7, 3.5f, Colors.scaleAlpha(look.line, 0.25));
        canvas.roundedRect(previousX - 2, previousY - 2, 4, 4, 2, look.line);
    }

    private List<Double> recent() {
        List<Double> all = new ArrayList<Double>(history);
        return all.subList(Math.max(0, all.size() - SHOWN), all.size());
    }

    private static List<Double> previewValues() {
        List<Double> values = new ArrayList<Double>();
        for (int i = 0; i < SHOWN; i++) {
            values.add((Math.sin(i * 0.18) + 1) * 2.2);
        }
        return values;
    }

    private static float graphY(double speed, double scale) {
        return (float) (GRAPH_BOTTOM - Math.max(0, Math.min(1, speed / Math.max(0.01, scale))) * GRAPH_HEIGHT);
    }

    /**
     * The curve through the samples at a fractional index: Hermite pieces whose tangents are the harmonic mean of
     * the slopes beside each sample, flat at peaks, so the curve never overshoots the samples it joins.
     */
    static double curve(List<Double> values, double position) {
        int last = values.size() - 1;
        int index = Math.max(0, Math.min(last - 1, (int) Math.floor(position)));
        double t = Math.max(0, Math.min(1, position - index));
        double from = values.get(index);
        double to = values.get(index + 1);
        double fromTangent = tangent(values, index);
        double toTangent = tangent(values, index + 1);
        double t2 = t * t;
        double t3 = t2 * t;
        double value = (2 * t3 - 3 * t2 + 1) * from + (t3 - 2 * t2 + t) * fromTangent + (-2 * t3 + 3 * t2) * to
                + (t3 - t2) * toTangent;
        return Math.max(Math.min(from, to), Math.min(Math.max(from, to), value));
    }

    private static double tangent(List<Double> values, int index) {
        int last = values.size() - 1;
        if (index == 0) {
            return values.get(1) - values.get(0);
        }
        if (index == last) {
            return values.get(last) - values.get(last - 1);
        }
        double before = values.get(index) - values.get(index - 1);
        double after = values.get(index + 1) - values.get(index);
        if (before * after <= 0) {
            return 0;
        }
        return 2 * before * after / (before + after);
    }

    private static double luminance(int argb) {
        return 0.2126 * (argb >>> 16 & 0xFF) + 0.7152 * (argb >>> 8 & 0xFF) + 0.0722 * (argb & 0xFF);
    }
}
