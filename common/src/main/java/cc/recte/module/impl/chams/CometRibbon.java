package cc.recte.module.impl.chams;

import cc.recte.theme.Colors;

import java.util.Arrays;

/**
 * A comet's trail: a strip through world points, each with its own width and color, turned to face the camera and
 * mitered where it bends. It is drawn as three layers: a wide faint haze, a brighter band, and a thin core moved
 * toward white.
 */
public final class CometRibbon {
    private static final float[] LAYER_WIDTH = {2.5f, 1.25f, 0.23f};

    private double[] points = new double[3 * 64];
    private double[] widths = new double[64];
    private int[] colors = new int[64];
    /** Half a width across the strip at each point, facing the camera. */
    private double[] offsets = new double[3 * 64];
    private int size;
    private final double[] normal = new double[3];

    public void clear() {
        size = 0;
    }

    public int size() {
        return size;
    }

    public void add(double x, double y, double z, double width, int argb) {
        if (size == widths.length) {
            points = Arrays.copyOf(points, points.length * 2);
            widths = Arrays.copyOf(widths, widths.length * 2);
            colors = Arrays.copyOf(colors, colors.length * 2);
            offsets = Arrays.copyOf(offsets, offsets.length * 2);
        }
        points[size * 3] = x;
        points[size * 3 + 1] = y;
        points[size * 3 + 2] = z;
        widths[size] = width;
        colors[size++] = argb;
    }

    public double width(int index) {
        return widths[index];
    }

    public int color(int index) {
        return colors[index];
    }

    /** Thins and fades in the first 18 % of the trail's length, from nothing at its oldest point. */
    public void fadeTail() {
        if (size < 2) {
            return;
        }
        double length = 0;
        for (int i = 1; i < size; i++) {
            length += distance(i - 1, i);
        }
        if (length < 1e-8) {
            return;
        }
        double fadeLength = length * 0.18;
        widths[0] = 0;
        colors[0] &= 0xFFFFFF;
        double along = 0;
        for (int i = 1; i < size; i++) {
            along += distance(i - 1, i);
            if (along >= fadeLength) {
                break;
            }
            double u = along / fadeLength;
            double ease = u * u * (3 - 2 * u);
            widths[i] *= ease;
            colors[i] = Colors.multiplyAlpha(colors[i], ease);
        }
    }

    /**
     * Works out each point's side vector: across the strip and the line of sight from the camera, flipped to stay on
     * the side of the one before, and through the bend at mitered length, at most twice the half width.
     */
    public void faceCamera(double cameraX, double cameraY, double cameraZ) {
        if (size < 2) {
            return;
        }
        across(0, 1, cameraX, cameraY, cameraZ, 1, 0, 0);
        double previousX = normal[0];
        double previousY = normal[1];
        double previousZ = normal[2];
        setOffset(0, previousX, previousY, previousZ, widths[0] * 0.5);
        for (int i = 1; i < size; i++) {
            double x = previousX;
            double y = previousY;
            double z = previousZ;
            if (i + 1 < size) {
                across(i, i + 1, cameraX, cameraY, cameraZ, previousX, previousY, previousZ);
                x = normal[0];
                y = normal[1];
                z = normal[2];
            }
            if (x * previousX + y * previousY + z * previousZ < 0) {
                x = -x;
                y = -y;
                z = -z;
            }
            double bendX = previousX + x;
            double bendY = previousY + y;
            double bendZ = previousZ + z;
            double bendLength = Math.sqrt(bendX * bendX + bendY * bendY + bendZ * bendZ);
            if (bendLength * bendLength < 1e-12) {
                bendX = previousX;
                bendY = previousY;
                bendZ = previousZ;
            } else {
                bendX /= bendLength;
                bendY /= bendLength;
                bendZ /= bendLength;
            }
            double miter = Math.min(2, 1 / Math.max(0.5, Math.abs(bendX * x + bendY * y + bendZ * z)));
            setOffset(i, bendX, bendY, bendZ, widths[i] * 0.5 * miter);
            previousX = x;
            previousY = y;
            previousZ = z;
        }
    }

    /**
     * Writes one layer, 0 to 2, as quads relative to the origin: the haze at 2.5 times the width and 7 % alpha, the
     * band at 1.25 times and 30 %, the core at 0.23 times and 48 % toward white.
     */
    public void emit(SpriteQuads out, int layer, double originX, double originY, double originZ, float u, float v) {
        float scale = LAYER_WIDTH[layer];
        for (int i = 1; i < size; i++) {
            int a = (i - 1) * 3;
            int b = i * 3;
            double dx = points[b] - points[a];
            double dy = points[b + 1] - points[a + 1];
            double dz = points[b + 2] - points[a + 2];
            if (dx * dx + dy * dy + dz * dz < 1e-10) {
                continue;
            }
            int colorA = layerColor(colors[i - 1], layer);
            int colorB = layerColor(colors[i], layer);
            vertex(out, a, scale, originX, originY, originZ, u, v, colorA);
            vertex(out, b, scale, originX, originY, originZ, u, v, colorB);
            vertex(out, b, -scale, originX, originY, originZ, u, v, colorB);
            vertex(out, a, -scale, originX, originY, originZ, u, v, colorA);
        }
    }

    private void vertex(SpriteQuads out, int at, float side, double originX, double originY, double originZ, float u,
                        float v, int argb) {
        out.vertex((float) (points[at] + offsets[at] * side - originX),
                (float) (points[at + 1] + offsets[at + 1] * side - originY),
                (float) (points[at + 2] + offsets[at + 2] * side - originZ), u, v, argb);
    }

    static int layerColor(int argb, int layer) {
        if (layer == 0) {
            return Colors.multiplyAlpha(argb, 0.07);
        }
        if (layer == 1) {
            return Colors.multiplyAlpha(argb, 0.3);
        }
        return Colors.lerp(argb, argb | 0xFFFFFF, 0.48);
    }

    /**
     * The unit vector across the segment from point {@code from} to {@code to} and the line of sight to it. A segment
     * pointing at the camera keeps the fallback, or the nearest vector to it across the segment.
     */
    private void across(int from, int to, double cameraX, double cameraY, double cameraZ, double fallbackX,
                        double fallbackY, double fallbackZ) {
        int a = from * 3;
        int b = to * 3;
        double dx = points[b] - points[a];
        double dy = points[b + 1] - points[a + 1];
        double dz = points[b + 2] - points[a + 2];
        double vx = cameraX - points[a];
        double vy = cameraY - points[a + 1];
        double vz = cameraZ - points[a + 2];
        if (setUnit(dy * vz - dz * vy, dz * vx - dx * vz, dx * vy - dy * vx)) {
            return;
        }
        double lengthSq = dx * dx + dy * dy + dz * dz;
        if (lengthSq < 1e-12) {
            setUnit(fallbackX, fallbackY, fallbackZ);
            return;
        }
        double length = Math.sqrt(lengthSq);
        dx /= length;
        dy /= length;
        dz /= length;
        double along = fallbackX * dx + fallbackY * dy + fallbackZ * dz;
        if (setUnit(fallbackX - dx * along, fallbackY - dy * along, fallbackZ - dz * along)) {
            return;
        }
        if (Math.abs(dy) < 0.9) {
            setUnit(-dz, 0, dx);
        } else {
            setUnit(dy, -dx, 0);
        }
    }

    /** Normalizes into {@link #normal}; false, leaving it unchanged, for a vector too short to have a direction. */
    private boolean setUnit(double x, double y, double z) {
        double lengthSq = x * x + y * y + z * z;
        if (lengthSq < 1e-12) {
            return false;
        }
        double length = Math.sqrt(lengthSq);
        normal[0] = x / length;
        normal[1] = y / length;
        normal[2] = z / length;
        return true;
    }

    private void setOffset(int index, double x, double y, double z, double length) {
        offsets[index * 3] = x * length;
        offsets[index * 3 + 1] = y * length;
        offsets[index * 3 + 2] = z * length;
    }

    private double distance(int from, int to) {
        double dx = points[to * 3] - points[from * 3];
        double dy = points[to * 3 + 1] - points[from * 3 + 1];
        double dz = points[to * 3 + 2] - points[from * 3 + 2];
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
