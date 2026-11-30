package cc.recte.module.impl.lyrics;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * Where the lyric lines float. A new line is placed in front of the camera, alternating left and right of the
 * crosshair and tilted by the Style; from then on it keeps its offset from the camera and its orientation, so it
 * travels with the player. The lines before it fade out where they are, more and longer with a higher Density.
 * Positions are relative to the camera.
 */
public final class LyricTrail {
    /** World units per font pixel at scale 1. */
    static final double GLYPH_SCALE = 0.01890625;
    private static final double MIN_OPACITY = 1 / 255.0;
    private static final double FADE_IN_SECONDS = 0.28;
    private static final double MAX_DISTANCE = 8;

    private final ArrayDeque<Fading> fading = new ArrayDeque<Fading>();
    private String text = "";
    private Frame current;
    private Frame anchor;
    private int length = 16;
    private int spawnCount;
    private int revision = -1;
    private double fadeIn;
    private double age;
    private double side = 1;
    private double lateral;
    private double vertical;
    private double distance = MAX_DISTANCE;
    private double maxDistance = MAX_DISTANCE;

    public void reset() {
        anchor = null;
        fadeIn = 0;
        age = 0;
        text = "";
        revision = -1;
        spawnCount = 0;
        current = null;
        maxDistance = MAX_DISTANCE;
        fading.clear();
    }

    /** The Density setting, 4 to 32. */
    public void setLength(int density) {
        length = Math.max(4, Math.min(32, density));
        trim();
    }

    /** How far ahead the next line may be placed, so it starts in front of the wall the camera faces. */
    public void setMaxDistance(double blocks) {
        maxDistance = Math.max(0.6, Math.min(MAX_DISTANCE, blocks));
    }

    private void trim() {
        int kept = 1 + (length - 4) * 3 / 28;
        while (fading.size() > kept) {
            fading.removeLast();
        }
    }

    /** Shows the first of the lines, or nothing; a new revision places the line again even if its text repeats. */
    public void show(List<String> lines, int revision) {
        String next = lines.isEmpty() ? "" : lines.get(0);
        if (text.equals(next) && this.revision == revision) {
            return;
        }
        if (current != null && current.opacity >= MIN_OPACITY) {
            fading.addFirst(new Fading(current));
        }
        trim();
        text = next;
        this.revision = revision;
        spawnCount++;
        side = spawnCount % 2 == 0 ? -1 : 1;
        lateral = side * 0.1;
        vertical = 0.17 + 0.035 * Math.sin(spawnCount * 2.399);
        distance = Math.min(7.5 + 0.6 * Math.sin(spawnCount * 1.7), maxDistance);
        fadeIn = 0;
        age = 0;
        anchor = null;
        current = null;
    }

    /**
     * Advances by {@code seconds} and returns the visible lines, fading ones first. {@code size} is the Size
     * setting, {@code tilt} the Style's tilt factor, {@code width} measures text in font pixels.
     */
    public List<Frame> frames(LyricsFrame camera, double size, double tilt, double seconds,
                              ToDoubleFunction<String> width) {
        double step = Math.max(0, Math.min(0.1, seconds));
        List<Frame> frames = new ArrayList<Frame>(5);
        double lifetime = 0.65 + length / 32.0 * 0.65;
        for (Iterator<Fading> it = fading.iterator(); it.hasNext(); ) {
            Fading line = it.next();
            line.elapsed += step;
            if (line.elapsed >= lifetime) {
                it.remove();
                continue;
            }
            double opacity = line.frame.opacity * (1 - smoothstep(line.elapsed / lifetime));
            if (opacity >= MIN_OPACITY) {
                frames.add(line.frame.withFade(opacity, line.elapsed / lifetime));
            }
        }
        if (Strings.isBlank(text)) {
            return frames;
        }
        if (anchor == null) {
            anchor = place(camera, size, tilt, width.applyAsDouble(text));
        }
        fadeIn = Math.min(1, fadeIn + step / FADE_IN_SECONDS);
        age += step;
        current = new Frame(text, anchor.x, anchor.y, anchor.z, anchor.scale, smoothstep(fadeIn), anchor.rotation,
                age, 0);
        if (current.opacity >= MIN_OPACITY) {
            frames.add(current);
        }
        return frames;
    }

    private Frame place(LyricsFrame camera, double size, double tilt, double textWidth) {
        double tanX = Math.max(0.1, Math.min(8, Math.abs(camera.tanHalfFovX)));
        double tanY = Math.max(0.1, Math.min(8, Math.abs(camera.tanHalfFovY)));
        double widthLimit = 0.7 * Math.max(0.25, Math.min(4, tanX / tanY));
        double tilted = 0.75 + Math.max(0, Math.min(2.2, tilt)) * 0.25;
        Quat view = camera.rotation();
        double[] offset = view.rotate(lateral * tanX * distance, vertical * tanY * distance, -distance);
        Quat rotation = view.rotateXyz(0.07 * Math.sin(spawnCount * 1.7), side * 0.16 * tilted, side * 0.1 * tilted);
        double scale = 0.098 * distance / 0.75625 * size;
        scale = Math.min(scale, 1.3 * widthLimit * distance / (GLYPH_SCALE * Math.max(1, textWidth)));
        scale = Math.min(scale, 0.154 * distance / 0.75625);
        return new Frame(text, offset[0], offset[1], offset[2], scale, 1, rotation, 0, 0);
    }

    static double smoothstep(double t) {
        double x = Math.max(0, Math.min(1, t));
        return x * x * (3 - 2 * x);
    }

    /** One line to draw: its text, offset from the camera, scale, opacity and orientation. */
    public static final class Frame {
        final String text;
        final double x;
        final double y;
        final double z;
        final double scale;
        final double opacity;
        final Quat rotation;
        /** Seconds since the line appeared. */
        final double age;
        /** 0 while the line is current, then rising to 1 as it fades out. */
        final double exit;

        Frame(String text, double x, double y, double z, double scale, double opacity, Quat rotation, double age,
              double exit) {
            this.text = text;
            this.x = x;
            this.y = y;
            this.z = z;
            this.scale = scale;
            this.opacity = opacity;
            this.rotation = rotation;
            this.age = age;
            this.exit = exit;
        }

        Frame withFade(double opacity, double exit) {
            return new Frame(text, x, y, z, scale, opacity, rotation, age, exit);
        }
    }

    private static final class Fading {
        final Frame frame;
        double elapsed;

        Fading(Frame frame) {
            this.frame = frame;
        }
    }
}
