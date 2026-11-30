package cc.recte.module.impl.overlay;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Where the HUD elements sit. A position is a pair of fractions of the room beside the element, 0 against the left
 * or top edge and 1 against the right or bottom, so an element keeps its side of the screen through a resize.
 * Saved as text: an "id=x,y,scale" entry for each moved element and "id=scale" for one only resized, joined by ";".
 */
public final class HudLayout {
    public static final double MIN_SCALE = 0.2;
    public static final double MAX_SCALE = 4;
    /** Spacing of the editor's grid in GUI pixels, counted from the middle of the screen. */
    public static final int GRID = 8;
    /** An axis snapped to a guide stays on it until dragged further than this. */
    private static final int STICKY = 7;
    /** An axis snaps to a guide nearer than this. */
    private static final int REACH = 5;
    private static final Logger LOGGER = LogManager.getLogger(HudLayout.class);

    /** By element id; ids this version does not know are kept, so a newer version's entries survive. */
    private final Map<String, Entry> entries = new LinkedHashMap<String, Entry>();

    public static HudLayout parse(String text) {
        HudLayout layout = new HudLayout();
        if (text.isEmpty()) {
            return layout;
        }
        for (String part : text.split(";")) {
            int equals = part.indexOf('=');
            try {
                if (equals <= 0) {
                    throw new IllegalArgumentException("expected id=numbers");
                }
                layout.entries.put(part.substring(0, equals), Entry.parse(part.substring(equals + 1)));
            } catch (IllegalArgumentException e) {
                LOGGER.warn("Skipping HUD layout entry \"{}\": {}", part, e.getMessage());
            }
        }
        return layout;
    }

    public String encode() {
        StringBuilder text = new StringBuilder();
        for (Map.Entry<String, Entry> entry : entries.entrySet()) {
            if (text.length() > 0) {
                text.append(';');
            }
            text.append(entry.getKey()).append('=').append(entry.getValue().encode());
        }
        return text.toString();
    }

    /** The scale chosen for an element, before it is shrunk to fit the screen. */
    public double scale(HudElement element) {
        Entry entry = entries.get(element.id());
        return entry == null ? element.defaultScale() : entry.scale;
    }

    /** The saved horizontal fraction, or the element's default. */
    public double fractionX(HudElement element) {
        Entry entry = entries.get(element.id());
        return entry == null || !entry.hasPosition() ? element.defaultX() : entry.x;
    }

    public double fractionY(HudElement element) {
        Entry entry = entries.get(element.id());
        return entry == null || !entry.hasPosition() ? element.defaultY() : entry.y;
    }

    /** Where an element this many units wide and high sits on a screen this many GUI pixels across. */
    public Bounds place(HudElement element, int width, int height, int screenWidth, int screenHeight) {
        double scale = Math.min(fit(width, height, screenWidth, screenHeight), scale(element));
        int scaledWidth = (int) Math.round(width * scale);
        int scaledHeight = (int) Math.round(height * scale);
        Entry entry = entries.get(element.id());
        int x;
        int y;
        if (element == HudElement.CROSSHAIR && (entry == null || !entry.hasPosition())) {
            // Whole halves, so the crosshair sits on the same pixel as the screen's middle.
            x = Math.max(0, screenWidth / 2 - scaledWidth / 2);
            y = Math.max(0, screenHeight / 2 - scaledHeight / 2);
        } else {
            x = (int) Math.round(fractionX(element) * Math.max(0, screenWidth - scaledWidth));
            y = (int) Math.round(fractionY(element) * Math.max(0, screenHeight - scaledHeight));
        }
        return new Bounds(x, y, scaledWidth, scaledHeight, (float) scale, width, height);
    }

    /** Saves an element's top-left corner at a GUI point and its scale; the corner is kept on screen. */
    public void put(HudElement element, double x, double y, double scale, Bounds bounds, int screenWidth,
                    int screenHeight) {
        double saved = Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));
        double drawn = Math.min(fit(bounds.unitsWide, bounds.unitsHigh, screenWidth, screenHeight), saved);
        double roomX = Math.max(1, screenWidth - Math.round(bounds.unitsWide * drawn));
        double roomY = Math.max(1, screenHeight - Math.round(bounds.unitsHigh * drawn));
        entries.put(element.id(), new Entry(clampFraction(x / roomX), clampFraction(y / roomY), saved));
    }

    /** Saves an element's position as fractions, for the alignment presets. */
    public void align(HudElement element, double fractionX, double fractionY) {
        entries.put(element.id(), new Entry(clampFraction(fractionX), clampFraction(fractionY), scale(element)));
    }

    /** Saves a scale and keeps the element where it was saved, or at its default spot. */
    public void setScale(HudElement element, double scale) {
        Entry entry = entries.get(element.id());
        double saved = Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));
        entries.put(element.id(), entry == null ? new Entry(Double.NaN, Double.NaN, saved)
                : new Entry(entry.x, entry.y, saved));
    }

    /** Back to the default spot and scale. */
    public void reset(HudElement element) {
        entries.remove(element.id());
    }

    public void resetAll() {
        entries.clear();
    }

    /**
     * Snaps one axis of a dragged element's top-left corner to the screen's edges and middle, else to the grid,
     * and keeps it on screen. Edges and middle are guides at 0, half the length and the length.
     */
    static Snap snap(double position, int size, int length, int previousGuide, boolean toGuides, boolean toGrid) {
        int range = Math.max(0, length - size);
        if (toGuides) {
            int[] positions = {0, range / 2, range};
            int[] guides = {0, length / 2, length};
            for (int i = 0; i < positions.length; i++) {
                if (guides[i] == previousGuide && Math.abs(position - positions[i]) <= STICKY) {
                    return new Snap(positions[i], guides[i]);
                }
            }
            int nearest = -1;
            double nearestDistance = REACH;
            for (int i = 0; i < positions.length; i++) {
                double distance = Math.abs(position - positions[i]);
                if (distance < nearestDistance) {
                    nearest = i;
                    nearestDistance = distance;
                }
            }
            if (nearest >= 0) {
                return new Snap(positions[nearest], guides[nearest]);
            }
        }
        long snapped = Math.round(position);
        if (toGrid) {
            int middle = length / 2;
            snapped = middle + Math.round((position - middle) / GRID) * GRID;
        }
        return new Snap((int) Math.max(0, Math.min(range, snapped)), -1);
    }

    /** The largest scale at which an element still fits on the screen, between 0.1 and the maximum. */
    private static double fit(int width, int height, int screenWidth, int screenHeight) {
        double fit = Math.min(Math.max(1, screenWidth) / (double) width, Math.max(1, screenHeight) / (double) height);
        return Math.max(0.1, Math.min(MAX_SCALE, fit));
    }

    private static double clampFraction(double fraction) {
        return Math.max(0, Math.min(1, fraction));
    }

    /** An element's spot on the screen in GUI pixels. */
    public static final class Bounds {
        public final int x;
        public final int y;
        public final int width;
        public final int height;
        /** GUI pixels per element unit. */
        public final float scale;
        final int unitsWide;
        final int unitsHigh;

        Bounds(int x, int y, int width, int height, float scale, int unitsWide, int unitsHigh) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.scale = scale;
            this.unitsWide = unitsWide;
            this.unitsHigh = unitsHigh;
        }
    }

    /** One axis of a drag: the snapped top-left position and the guide it is on, or -1. */
    static final class Snap {
        final int position;
        final int guide;

        Snap(int position, int guide) {
            this.position = position;
            this.guide = guide;
        }
    }

    private static final class Entry {
        /** NaN while the element keeps its default spot. */
        final double x;
        final double y;
        final double scale;

        Entry(double x, double y, double scale) {
            this.x = x;
            this.y = y;
            this.scale = scale;
        }

        boolean hasPosition() {
            return !Double.isNaN(x);
        }

        static Entry parse(String numbers) {
            String[] parts = numbers.split(",", -1);
            if (parts.length != 1 && parts.length != 3) {
                throw new IllegalArgumentException("expected a scale, or x, y and a scale");
            }
            double scale = Double.parseDouble(parts[parts.length - 1]);
            if (!(scale >= MIN_SCALE && scale <= MAX_SCALE)) {
                throw new IllegalArgumentException("scale " + scale + " is outside " + MIN_SCALE + " to " + MAX_SCALE);
            }
            if (parts.length == 1) {
                return new Entry(Double.NaN, Double.NaN, scale);
            }
            double x = Double.parseDouble(parts[0]);
            double y = Double.parseDouble(parts[1]);
            if (!(x >= 0 && x <= 1 && y >= 0 && y <= 1)) {
                throw new IllegalArgumentException("position " + x + ", " + y + " is outside 0 to 1");
            }
            return new Entry(x, y, scale);
        }

        String encode() {
            String scaleText = number(scale);
            return hasPosition() ? number(x) + "," + number(y) + "," + scaleText : scaleText;
        }

        /** Four decimals are under a GUI pixel on any screen. */
        private static String number(double value) {
            return BigDecimal.valueOf(Math.round(value * 10000) / 10000.0).stripTrailingZeros().toPlainString();
        }
    }
}
