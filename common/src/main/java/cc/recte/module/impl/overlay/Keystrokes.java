package cc.recte.module.impl.overlay;

import cc.recte.platform.GameKey;
import cc.recte.theme.Theme;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** The movement keys, mouse buttons and space bar, lighting up in the accent color while held. */
public final class Keystrokes {
    private static final int KEY = 21;
    private static final int PITCH = 25;
    private static final int MOUSE_WIDTH = 33;
    private static final int SPACE_WIDTH = 71;
    private static final int SPACE_HEIGHT = 13;
    private static final float LABEL_SIZE = 10;
    private static final float CPS_SIZE = 7;
    /** From a key's middle up to the top of its label, so the label and the CPS line below it sit centered. */
    private static final float CPS_LABEL_RISE = 7.5368185f;
    private static final int SECONDARY_TEXT = 0xFFA0A0A0;
    private static final int CPS_TEXT = 0xFF8A8A94;
    private static final long SECOND = 1_000_000_000L;

    /** How lit each key is, 0 to 1, by label. */
    private final Map<String, Float> lit = new HashMap<String, Float>();
    private final ArrayDeque<Long> leftClicks = new ArrayDeque<Long>();
    private final ArrayDeque<Long> rightClicks = new ArrayDeque<Long>();
    private long lastNanos;

    public static final class Look {
        final boolean mouse;
        final boolean space;
        final boolean cps;
        final boolean arrows;
        final int padding;
        final int backgroundAlpha;

        public Look(boolean mouse, boolean space, boolean cps, boolean arrows, int padding, int backgroundAlpha) {
            this.mouse = mouse;
            this.space = space;
            this.cps = cps;
            this.arrows = arrows;
            this.padding = padding;
            this.backgroundAlpha = backgroundAlpha;
        }
    }

    /** Counts a mouse button press for clicks per second. */
    public void click(int button, long nanos) {
        if (button == 0) {
            leftClicks.addLast(nanos);
        } else if (button == 1) {
            rightClicks.addLast(nanos);
        }
    }

    public void reset() {
        lit.clear();
        leftClicks.clear();
        rightClicks.clear();
        lastNanos = 0;
    }

    /** The keys held now; empty in the editor, where every key shows released. */
    public void draw(HudCanvas canvas, Look look, Set<GameKey> down, long nanos) {
        double seconds = lastNanos == 0 ? 0 : Math.max(0, Math.min(0.1, (nanos - lastNanos) / 1e9));
        lastNanos = nanos;
        int width = 2 * look.padding + SPACE_WIDTH;
        int height = 2 * look.padding + 46 + (look.mouse ? 25 : 0) + (look.space ? 17 : 0);
        canvas.place(HudElement.KEYSTROKES, width, height);
        canvas.panel(0, 0, width, height, 8, Colors.withAlpha(0xFF0A0A0C, look.backgroundAlpha / 255.0));

        float left = look.padding;
        float top = look.padding;
        key(canvas, left + PITCH, top, KEY, KEY, look.arrows ? "↑" : "W", down.contains(GameKey.FORWARD), null,
                seconds);
        key(canvas, left, top + PITCH, KEY, KEY, look.arrows ? "←" : "A", down.contains(GameKey.LEFT), null,
                seconds);
        key(canvas, left + PITCH, top + PITCH, KEY, KEY, look.arrows ? "↓" : "S", down.contains(GameKey.BACK),
                null, seconds);
        key(canvas, left + 2 * PITCH, top + PITCH, KEY, KEY, look.arrows ? "→" : "D",
                down.contains(GameKey.RIGHT), null, seconds);
        float row = top + 2 * PITCH;
        if (look.mouse) {
            String leftCps = look.cps ? clicksPerSecond(leftClicks, nanos) + " CPS" : null;
            String rightCps = look.cps ? clicksPerSecond(rightClicks, nanos) + " CPS" : null;
            key(canvas, left, row, MOUSE_WIDTH, KEY, "LMB", down.contains(GameKey.ATTACK), leftCps, seconds);
            key(canvas, left + SPACE_WIDTH - MOUSE_WIDTH, row, MOUSE_WIDTH, KEY, "RMB", down.contains(GameKey.USE),
                    rightCps, seconds);
            row += PITCH;
        }
        if (look.space) {
            float space = key(canvas, left, row, SPACE_WIDTH, SPACE_HEIGHT, "", down.contains(GameKey.JUMP), null,
                    seconds);
            canvas.roundedRect(left + 25, row + 5, Math.round(SPACE_WIDTH * 0.3f), 2, 1,
                    Colors.lerp(CPS_TEXT, HudCanvas.WHITE, space));
        }
    }

    /** Draws one key and returns how lit it is. */
    private float key(HudCanvas canvas, float x, float y, float width, float height, String label, boolean held,
                      String cps, double seconds) {
        Float current = lit.get(label);
        float from = current == null ? 0 : current;
        double rate = held ? 34 : 12;
        float target = held ? 1 : 0;
        float a = (float) (from + (target - from) * (1 - Math.exp(-rate * seconds)));
        lit.put(label, a);
        canvas.roundedRect(x, y, width, height, 4, Colors.withAlpha(HudCanvas.WHITE, 0.055 * (1 - a)));
        if (a > 0.01) {
            canvas.outerGlow(x, y, width, height, 4, 6 * a, Colors.scaleAlpha(Theme.accent(), 0.45 * a));
            canvas.roundedRect(x, y, width, height, 4, Colors.scaleAlpha(Theme.accent(), 0.9 * a));
        }
        if (label.isEmpty()) {
            return a;
        }
        int labelColor = Colors.lerp(SECONDARY_TEXT, HudCanvas.WHITE, a);
        float labelX = x + (width - canvas.textWidth(label, LABEL_SIZE)) / 2;
        if (cps == null) {
            canvas.text(label, labelX, y, height, LABEL_SIZE, labelColor);
            return a;
        }
        float labelTop = y + height / 2 - CPS_LABEL_RISE;
        canvas.textFromTop(label, labelX, labelTop, LABEL_SIZE, labelColor);
        canvas.textFromTop(cps, x + (width - canvas.textWidth(cps, CPS_SIZE)) / 2, labelTop + 10, CPS_SIZE,
                Colors.lerp(CPS_TEXT, HudCanvas.WHITE, a));
        return a;
    }

    /** Presses in the last second; older ones are forgotten. */
    private static int clicksPerSecond(ArrayDeque<Long> clicks, long nanos) {
        while (!clicks.isEmpty() && nanos - clicks.peekFirst() > SECOND) {
            clicks.removeFirst();
        }
        return clicks.size();
    }
}
