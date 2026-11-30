package cc.recte.module.impl.terrain;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Random;

/**
 * Falling snow around the camera: flakes drift with a rolling wind, land on the highest motion-blocking surface of
 * their column and respawn above the camera. Columns are probed a bounded number at a time and cached for a second.
 * Ticked 20 times a second; {@link #prepareFrame} interpolates the visible flakes for drawing.
 */
public final class SnowSimulation {
    public static final int MAX_FLAKES = 3200;
    static final int MAX_COLUMNS = 8192;
    static final int COLUMN_SAMPLES_PER_TICK = 128;
    /** Ticks a probed column stays valid. */
    static final int COLUMN_LIFETIME = 20;
    private static final long SEED = 1397641047L;
    private static final double TICK = 0.05;
    /** Flakes vanish this far above a roof, in blocks. */
    private static final double LANDING = 0.16;

    private final double[] x = new double[MAX_FLAKES];
    private final double[] y = new double[MAX_FLAKES];
    private final double[] z = new double[MAX_FLAKES];
    private final double[] prevX = new double[MAX_FLAKES];
    private final double[] prevY = new double[MAX_FLAKES];
    private final double[] prevZ = new double[MAX_FLAKES];
    private final double[] phase = new double[MAX_FLAKES];
    private final double[] fallSpeed = new double[MAX_FLAKES];
    private final double[] size = new double[MAX_FLAKES];
    private final double[] renderX = new double[MAX_FLAKES];
    private final double[] renderY = new double[MAX_FLAKES];
    private final double[] renderZ = new double[MAX_FLAKES];
    private final double[] renderSize = new double[MAX_FLAKES];
    private final double[] rotation = new double[MAX_FLAKES];
    private final int[] color = new int[MAX_FLAKES];
    private final Map<Long, Column> columns = new HashMap<Long, Column>();
    private final Random random = new Random(SEED);
    private boolean centered;
    private double centerX, centerY, centerZ;
    private double radius;
    private double wind;
    private int flakeCount;
    private int visibleCount;
    private int sampleCursor;
    private long tickCount;

    /** The top of a column's highest motion-blocking block and its brightness there, 0 to 1. */
    public static final class Roof {
        /** A column whose chunk is not loaded: snow never shows there. */
        public static final Roof UNAVAILABLE = new Roof(Double.POSITIVE_INFINITY, 0);

        final double height;
        final double light;

        public Roof(double height, double light) {
            this.height = height;
            this.light = light;
        }
    }

    public interface RoofProbe {
        Roof sample(int x, int z);
    }

    private static final class Column {
        final Roof roof;
        final long tick;

        Column(Roof roof, long tick) {
            this.roof = roof;
            this.tick = tick;
        }
    }

    public void reset() {
        centered = false;
        flakeCount = 0;
        visibleCount = 0;
        sampleCursor = 0;
        tickCount = 0;
        columns.clear();
        random.setSeed(SEED);
    }

    public int flakeCount() {
        return flakeCount;
    }

    public int visibleCount() {
        return visibleCount;
    }

    /**
     * Advances one tick around the camera. Radius is clamped to 12..40 blocks, density and wind to 0..1;
     * {@code limit} is the quality's flake budget.
     */
    public void tick(double cameraX, double cameraY, double cameraZ, double radius, double density, double wind,
                     int limit, RoofProbe probe) {
        radius = Math.max(12, Math.min(40, radius));
        double dx = cameraX - centerX;
        double dy = cameraY - centerY;
        double dz = cameraZ - centerZ;
        if (!centered || dx * dx + dy * dy + dz * dz > radius * radius || this.radius != radius) {
            reset();
        }
        centered = true;
        centerX = cameraX;
        centerY = cameraY;
        centerZ = cameraZ;
        this.radius = radius;
        this.wind = Math.max(0, Math.min(1, wind));
        tickCount++;
        visibleCount = 0;
        int previous = flakeCount;
        flakeCount = (int) Math.round(Math.max(0, Math.min(MAX_FLAKES, limit)) * Math.max(0, Math.min(1, density)));
        for (int i = previous; i < flakeCount; i++) {
            respawn(i, true);
        }

        double seconds = tickCount * TICK;
        double gust = 0.65 + 0.35 * Math.sin(seconds * 0.43);
        for (int i = 0; i < flakeCount; i++) {
            prevX[i] = x[i];
            prevY[i] = y[i];
            prevZ[i] = z[i];
            x[i] += TICK * (this.wind * 2.8 * gust + Math.sin(seconds * 1.4 + phase[i]) * 0.22);
            z[i] += TICK * (this.wind * 0.9 * gust + Math.cos(seconds * 0.9 + phase[i]) * 0.16);
            y[i] -= fallSpeed[i] * TICK;
            Column column = columns.get(columnKey(floor(x[i]), floor(z[i])));
            double fx = x[i] - cameraX;
            double fz = z[i] - cameraZ;
            if (fx * fx + fz * fz > radius * radius || y[i] < cameraY - 6 || y[i] > cameraY + 20
                    || column != null && y[i] <= column.roof.height + LANDING) {
                respawn(i, false);
            }
        }

        if (columns.size() >= MAX_COLUMNS) {
            dropColumnsOlderThan(COLUMN_LIFETIME);
        }
        int sampled = 0;
        for (int visited = 0; flakeCount > 0 && visited < flakeCount && sampled < COLUMN_SAMPLES_PER_TICK; visited++) {
            int i = sampleCursor++ % flakeCount;
            int columnX = floor(x[i]);
            int columnZ = floor(z[i]);
            long key = columnKey(columnX, columnZ);
            Column column = columns.get(key);
            if ((column == null || tickCount - column.tick > COLUMN_LIFETIME) && columns.size() < MAX_COLUMNS) {
                columns.put(key, new Column(probe.sample(columnX, columnZ), tickCount));
                sampled++;
            }
        }
        if (tickCount % 20 == 0) {
            dropColumnsOlderThan(COLUMN_LIFETIME * 2);
        }
        if (sampleCursor > 320000) {
            sampleCursor %= Math.max(1, flakeCount);
        }
    }

    /**
     * Interpolates flakes for this frame and keeps those to draw: inside the radius, not at the camera, above a
     * probed roof, faded near the edge and toward the roof, shaded by the roof's light.
     */
    public void prepareFrame(double cameraX, double cameraY, double cameraZ, float partialTicks) {
        visibleCount = 0;
        double dx = cameraX - centerX;
        double dy = cameraY - centerY;
        double dz = cameraZ - centerZ;
        if (!centered || dx * dx + dy * dy + dz * dz > radius * radius) {
            return;
        }
        double t = Math.max(0, Math.min(1, partialTicks));
        double seconds = (tickCount - 1 + t) * TICK;
        for (int i = 0; i < flakeCount; i++) {
            double fx = prevX[i] + (x[i] - prevX[i]) * t;
            double fy = prevY[i] + (y[i] - prevY[i]) * t;
            double fz = prevZ[i] + (z[i] - prevZ[i]) * t;
            Column column = columns.get(columnKey(floor(fx), floor(fz)));
            if (column == null || tickCount - column.tick > COLUMN_LIFETIME || fy <= column.roof.height + LANDING) {
                continue;
            }
            double distance = Math.sqrt((fx - cameraX) * (fx - cameraX) + (fy - cameraY) * (fy - cameraY)
                    + (fz - cameraZ) * (fz - cameraZ));
            double fade = clamp((radius - distance) / (radius * 0.2)) * clamp((distance - 0.35) / 0.9)
                    * clamp((fy - column.roof.height - LANDING) / 0.4);
            int alpha = (int) Math.round(210 * fade);
            if (alpha <= 1) {
                continue;
            }
            double shade = 0.22 + 0.78 * clamp(column.roof.light);
            int n = visibleCount++;
            color[n] = alpha << 24 | (int) (232 * shade) << 16 | (int) (241 * shade) << 8 | (int) (255 * shade);
            renderX[n] = fx;
            renderY[n] = fy;
            renderZ[n] = fz;
            rotation[n] = phase[i] + seconds * (0.35 + 0.15 * fallSpeed[i]);
            renderSize[n] = size[i];
        }
    }

    public double x(int visible) {
        return renderX[visible];
    }

    public double y(int visible) {
        return renderY[visible];
    }

    public double z(int visible) {
        return renderZ[visible];
    }

    /** Half the flake's width, in blocks. */
    public double size(int visible) {
        return renderSize[visible];
    }

    /** Radians, counter-clockwise on screen. */
    public double rotation(int visible) {
        return rotation[visible];
    }

    public int argb(int visible) {
        return color[visible];
    }

    static long columnKey(int x, int z) {
        return (long) x << 32 ^ z & 0xFFFFFFFFL;
    }

    private void respawn(int i, boolean anywhere) {
        double angle = random.nextDouble() * Math.PI * 2;
        double reach = Math.sqrt(random.nextDouble()) * radius;
        x[i] = centerX + Math.cos(angle) * reach;
        z[i] = centerZ + Math.sin(angle) * reach;
        y[i] = centerY + (anywhere ? random.nextDouble() * 24 - 6 : 16 + random.nextDouble() * 2);
        phase[i] = random.nextDouble() * Math.PI * 2;
        fallSpeed[i] = 0.8 + random.nextDouble() * 1.6;
        size[i] = 0.018 + Math.pow(random.nextDouble(), 3) * 0.065;
        prevX[i] = x[i];
        prevY[i] = y[i];
        prevZ[i] = z[i];
    }

    private void dropColumnsOlderThan(int ticks) {
        Iterator<Column> it = columns.values().iterator();
        while (it.hasNext()) {
            if (tickCount - it.next().tick > ticks) {
                it.remove();
            }
        }
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }

    private static double clamp(double value) {
        return Math.max(0, Math.min(1, value));
    }
}
