package cc.recte.module.impl.terrain;

import cc.recte.Recte;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Realistic Water's Volumetric option: water the player pours, or that spreads from poured water, becomes a pool of
 * droplets that settle, slosh and get pushed around by the player, while the real fluid stays in the world for
 * swimming and drowning. Its blocks are tagged so the water shader hides them. A particle simulation: gravity,
 * block collision, and a short-range pressure that keeps droplets about {@link #SPACING} apart, on a hashed grid.
 */
public final class VolumetricWater {
    public static final int MAX_DROPLETS = 4096;
    public static final double DROPLET_RADIUS = 0.064;
    private static final Logger LOGGER = LogManager.getLogger(Recte.NAME);
    private static final int GRID = 16384;
    private static final int MAX_NEIGHBORS = 48;
    private static final int MAX_CACHED_SHAPES = 8192;
    private static final int MAX_PENDING_POURS = 128;
    private static final int POUR_WINDOW_TICKS = 20;
    /** A pour fills its block with a 10 x 10 x 10 lattice. */
    private static final int POUR_SIDE = 10;
    private static final double SPACING = 0.1;
    private static final double CELL = 0.18;
    private static final double SUBSTEP = 0.025;
    private static final double SHELL = 0.0352;

    private final double[] x = new double[MAX_DROPLETS];
    private final double[] y = new double[MAX_DROPLETS];
    private final double[] z = new double[MAX_DROPLETS];
    private final double[] prevX = new double[MAX_DROPLETS];
    private final double[] prevY = new double[MAX_DROPLETS];
    private final double[] prevZ = new double[MAX_DROPLETS];
    private final double[] velX = new double[MAX_DROPLETS];
    private final double[] velY = new double[MAX_DROPLETS];
    private final double[] velZ = new double[MAX_DROPLETS];
    private final double[] startX = new double[MAX_DROPLETS];
    private final double[] startY = new double[MAX_DROPLETS];
    private final double[] startZ = new double[MAX_DROPLETS];
    private final double[] forceX = new double[MAX_DROPLETS];
    private final double[] forceY = new double[MAX_DROPLETS];
    private final double[] forceZ = new double[MAX_DROPLETS];
    private final int[] gridHeads = new int[GRID];
    private final int[] gridNext = new int[MAX_DROPLETS];
    private final int[] cellX = new int[MAX_DROPLETS];
    private final int[] cellY = new int[MAX_DROPLETS];
    private final int[] cellZ = new int[MAX_DROPLETS];
    /** Read by chunk builder threads. */
    private final Set<Long> volumetricBlocks = ConcurrentHashMap.newKeySet();
    private final Map<Long, double[]> shapes = new HashMap<Long, double[]>();
    private final Map<Long, Long> pendingPours = new HashMap<Long, Long>();
    private final double[] box = new double[6];
    private final double[] motion = new double[3];
    private final ShapeCollector collector = new ShapeCollector();
    private Object level;
    private int count;
    private long ticks;
    private boolean capacityWarned;

    /** What happened to a block, from the version's view of the old and new states and the player. */
    public static final class Change {
        public boolean oldAir;
        public boolean oldWater;
        public boolean oldSource;
        public boolean newAir;
        public boolean newWater;
        public boolean newSource;
        /** One of the six neighbors holds water now. */
        public boolean waterBeside;
        /** The player is using a bucket on this block or the face in front of it. */
        public boolean bucketPour;
    }

    public int count() {
        return count;
    }

    /** Whether the block's water is shown as droplets; safe to call from chunk builder threads. */
    public boolean isVolumetric(int bx, int by, int bz) {
        return !volumetricBlocks.isEmpty() && volumetricBlocks.contains(key(bx, by, bz));
    }

    public double lerpX(int i, float partialTicks) {
        return prevX[i] + (x[i] - prevX[i]) * partialTicks;
    }

    public double lerpY(int i, float partialTicks) {
        return prevY[i] + (y[i] - prevY[i]) * partialTicks;
    }

    public double lerpZ(int i, float partialTicks) {
        return prevZ[i] + (z[i] - prevZ[i]) * partialTicks;
    }

    /**
     * A block within seven blocks of the player changed. Removing a block next to water pours that water;
     * water that appears where the player just broke a block, poured from a bucket, or spreads from droplet water
     * joins the droplets.
     */
    public void onBlockChange(TerrainWorld world, int bx, int by, int bz, Change change) {
        syncLevel(world.level());
        long key = key(bx, by, bz);
        if (!change.oldAir && !change.oldWater && change.newAir) {
            if (pendingPours.size() < MAX_PENDING_POURS) {
                pendingPours.put(key, ticks + POUR_WINDOW_TICKS);
            }
            if (change.waterBeside) {
                spawn(world, bx, by, bz, false);
            }
        }
        if (change.newWater && (!change.oldWater || change.newSource && !change.oldSource)) {
            if (change.newSource && change.bucketPour) {
                spawn(world, bx, by, bz, true);
            } else if (pendingPours.containsKey(key)) {
                spawn(world, bx, by, bz, false);
            } else if (besideVolumetric(bx, by, bz)) {
                markVolumetric(world, key, bx, by, bz);
            }
        }
        if (!change.newWater) {
            volumetricBlocks.remove(key);
        }
    }

    /** One client tick: two substeps of motion, pressure and collision. */
    public void tick(TerrainWorld world) {
        syncLevel(world.level());
        ticks++;
        Iterator<Long> pours = pendingPours.values().iterator();
        while (pours.hasNext()) {
            if (pours.next() < ticks) {
                pours.remove();
            }
        }
        if (count == 0) {
            return;
        }
        System.arraycopy(x, 0, prevX, 0, count);
        System.arraycopy(y, 0, prevY, 0, count);
        System.arraycopy(z, 0, prevZ, 0, count);
        shapes.clear();
        world.playerBox(box);
        world.playerMotion(motion);
        for (int i = 0; i < 2; i++) {
            step(world, SUBSTEP);
        }
    }

    /** Forgets every droplet; returns true when blocks were hidden, so meshes must be rebuilt. */
    public boolean reset() {
        boolean hadBlocks = !volumetricBlocks.isEmpty();
        count = 0;
        ticks = 0;
        capacityWarned = false;
        volumetricBlocks.clear();
        shapes.clear();
        pendingPours.clear();
        level = null;
        return hadBlocks;
    }

    private void syncLevel(Object current) {
        if (level != current) {
            reset();
            level = current;
        }
    }

    private boolean besideVolumetric(int bx, int by, int bz) {
        return volumetricBlocks.contains(key(bx + 1, by, bz)) || volumetricBlocks.contains(key(bx - 1, by, bz))
                || volumetricBlocks.contains(key(bx, by + 1, bz)) || volumetricBlocks.contains(key(bx, by - 1, bz))
                || volumetricBlocks.contains(key(bx, by, bz + 1)) || volumetricBlocks.contains(key(bx, by, bz - 1));
    }

    private void markVolumetric(TerrainWorld world, long key, int bx, int by, int bz) {
        if (volumetricBlocks.size() < MAX_DROPLETS && volumetricBlocks.add(key)) {
            world.remesh(bx, by, bz);
        }
    }

    private void spawn(TerrainWorld world, int bx, int by, int bz, boolean force) {
        long key = key(bx, by, bz);
        if (!force && volumetricBlocks.contains(key)) {
            return;
        }
        int lattice = POUR_SIDE * POUR_SIDE * POUR_SIDE;
        if (count + lattice > MAX_DROPLETS) {
            if (!capacityWarned) {
                capacityWarned = true;
                LOGGER.info("Volumetric water holds its maximum of {} droplets; further pours stay ordinary water",
                        MAX_DROPLETS);
            }
            return;
        }
        for (int layer = 0; layer < POUR_SIDE; layer++) {
            for (int row = 0; row < POUR_SIDE; row++) {
                for (int column = 0; column < POUR_SIDE; column++) {
                    int i = count++;
                    // A small per-droplet offset, so the lattice does not stay perfectly balanced.
                    double jitter = ((column * 7 + layer * 13 + row * 17) % 11 - 5) * 5.0E-4;
                    x[i] = prevX[i] = bx + (column + 0.5) * SPACING + jitter;
                    y[i] = prevY[i] = by + (layer + 0.5) * SPACING - jitter;
                    z[i] = prevZ[i] = bz + (row + 0.5) * SPACING;
                    velX[i] = velY[i] = velZ[i] = 0;
                }
            }
        }
        markVolumetric(world, key, bx, by, bz);
    }

    private void step(TerrainWorld world, double dt) {
        for (int i = 0; i < count; i++) {
            startX[i] = x[i];
            startY[i] = y[i];
            startZ[i] = z[i];
            if (!world.isLoaded(floor(x[i]), floor(y[i]), floor(z[i]))) {
                velX[i] = velY[i] = velZ[i] = 0;
                continue;
            }
            velY[i] = Math.max(-6, velY[i] - 9.8 * dt);
            double fromX = x[i];
            double fromY = y[i];
            double fromZ = z[i];
            x[i] += velX[i] * dt;
            y[i] += velY[i] * dt;
            z[i] += velZ[i] * dt;
            collide(world, i, fromX, fromY, fromZ);
        }
        for (int pass = 0; pass < 2; pass++) {
            buildGrid();
            Arrays.fill(forceX, 0, count, 0);
            Arrays.fill(forceY, 0, count, 0);
            Arrays.fill(forceZ, 0, count, 0);
            for (int i = 0; i < count; i++) {
                accumulatePressure(i);
            }
            for (int i = 0; i < count; i++) {
                double fromX = x[i];
                double fromY = y[i];
                double fromZ = z[i];
                x[i] += clamp(forceX[i], -0.015, 0.015);
                y[i] += clamp(forceY[i], -0.015, 0.015);
                z[i] += clamp(forceZ[i], -0.015, 0.015);
                collide(world, i, fromX, fromY, fromZ);
            }
        }
        int minY = world.minY();
        for (int i = 0; i < count; i++) {
            velX[i] = (x[i] - startX[i]) / dt;
            velY[i] = (y[i] - startY[i]) / dt;
            velZ[i] = (z[i] - startZ[i]) / dt;
            if (x[i] > box[0] - DROPLET_RADIUS && x[i] < box[3] + DROPLET_RADIUS && y[i] > box[1] - DROPLET_RADIUS
                    && y[i] < box[4] + DROPLET_RADIUS && z[i] > box[2] - DROPLET_RADIUS
                    && z[i] < box[5] + DROPLET_RADIUS) {
                velX[i] += motion[0] * 3;
                velZ[i] += motion[2] * 3;
                velY[i] += Math.max(0, motion[1]) * 2;
            }
            velX[i] = clamp(velX[i] * 0.99, -6, 6);
            velY[i] = clamp(velY[i] * 0.99, -6, 6);
            velZ[i] = clamp(velZ[i] * 0.99, -6, 6);
            double sum = x[i] + y[i] + z[i];
            if (Double.isNaN(sum) || Double.isInfinite(sum) || y[i] < minY - 8) {
                remove(i--);
            }
        }
    }

    /** Pushes droplets closer than the spacing apart and pulls those a little further toward each other. */
    private void accumulatePressure(int i) {
        int neighbors = 0;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int cx = cellX[i] + dx;
                    int cy = cellY[i] + dy;
                    int cz = cellZ[i] + dz;
                    for (int j = gridHeads[hash(cx, cy, cz)]; j >= 0; j = gridNext[j]) {
                        if (j == i || cellX[j] != cx || cellY[j] != cy || cellZ[j] != cz) {
                            continue;
                        }
                        double ox = x[i] - x[j];
                        double oy = y[i] - y[j];
                        double oz = z[i] - z[j];
                        double squared = ox * ox + oy * oy + oz * oz;
                        if (squared <= 1.0E-10 || squared > 0.0289) {
                            continue;
                        }
                        if (++neighbors > MAX_NEIGHBORS) {
                            return;
                        }
                        double distance = Math.sqrt(squared);
                        double push = distance < SPACING ? (SPACING - distance) * 0.22
                                : -(distance - SPACING) * 0.014 * (1 - distance / 0.17);
                        double scale = push / distance;
                        forceX[i] += ox * scale;
                        forceY[i] += oy * scale;
                        forceZ[i] += oz * scale;
                    }
                }
            }
        }
    }

    private void buildGrid() {
        Arrays.fill(gridHeads, -1);
        for (int i = 0; i < count; i++) {
            cellX[i] = (int) Math.floor(x[i] / CELL);
            cellY[i] = (int) Math.floor(y[i] / CELL);
            cellZ[i] = (int) Math.floor(z[i] / CELL);
            int slot = hash(cellX[i], cellY[i], cellZ[i]);
            gridNext[i] = gridHeads[slot];
            gridHeads[slot] = i;
        }
    }

    /** Moves a droplet out of any collision box it entered, damping its velocity. */
    private void collide(TerrainWorld world, int i, double fromX, double fromY, double fromZ) {
        int bx = floor(x[i]);
        int by = floor(y[i]);
        int bz = floor(z[i]);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    double[] boxes = shape(world, bx + dx, by + dy, bz + dz);
                    if (boxes == null) {
                        x[i] = fromX;
                        y[i] = fromY;
                        z[i] = fromZ;
                        velX[i] = velY[i] = velZ[i] = 0;
                        return;
                    }
                    for (int b = 0; b < boxes.length; b += 6) {
                        pushOut(i, fromX, fromY, fromZ, boxes[b] - SHELL, boxes[b + 1] - SHELL,
                                boxes[b + 2] - SHELL, boxes[b + 3] + SHELL, boxes[b + 4] + SHELL,
                                boxes[b + 5] + SHELL);
                    }
                }
            }
        }
    }

    /**
     * Leaves through the face the droplet came in by, so one landing beside the seam between two floor blocks is
     * not pushed sideways into the next block and on through the floor; through the nearest face when it started
     * inside.
     */
    private void pushOut(int i, double fromX, double fromY, double fromZ,
                         double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        if (x[i] <= minX || x[i] >= maxX || y[i] <= minY || y[i] >= maxY || z[i] <= minZ || z[i] >= maxZ) {
            return;
        }
        int face = fromY >= maxY ? 3 : fromY <= minY ? 2 : fromX <= minX ? 0 : fromX >= maxX ? 1
                : fromZ <= minZ ? 4 : fromZ >= maxZ ? 5 : nearestFace(i, minX, minY, minZ, maxX, maxY, maxZ);
        switch (face) {
            case 0:
                x[i] = minX - 1.0E-4;
                velX[i] = Math.min(0, velX[i]) * 0.15;
                break;
            case 1:
                x[i] = maxX + 1.0E-4;
                velX[i] = Math.max(0, velX[i]) * 0.15;
                break;
            case 2:
                y[i] = minY - 1.0E-4;
                velY[i] = Math.min(0, velY[i]) * 0.08;
                break;
            case 3:
                y[i] = maxY + 1.0E-4;
                velY[i] = Math.max(0, velY[i]) * 0.08;
                velX[i] *= 0.97;
                velZ[i] *= 0.97;
                break;
            case 4:
                z[i] = minZ - 1.0E-4;
                velZ[i] = Math.min(0, velZ[i]) * 0.15;
                break;
            default:
                z[i] = maxZ + 1.0E-4;
                velZ[i] = Math.max(0, velZ[i]) * 0.15;
        }
    }

    private int nearestFace(int i, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        int face = 0;
        double nearest = x[i] - minX;
        if (maxX - x[i] < nearest) {
            nearest = maxX - x[i];
            face = 1;
        }
        if (y[i] - minY < nearest) {
            nearest = y[i] - minY;
            face = 2;
        }
        if (maxY - y[i] < nearest) {
            nearest = maxY - y[i];
            face = 3;
        }
        if (z[i] - minZ < nearest) {
            nearest = z[i] - minZ;
            face = 4;
        }
        if (maxZ - z[i] < nearest) {
            face = 5;
        }
        return face;
    }

    /** The block's collision boxes in world coordinates, cached for the tick; null when it cannot be read. */
    private double[] shape(TerrainWorld world, int bx, int by, int bz) {
        long key = key(bx, by, bz);
        double[] boxes = shapes.get(key);
        if (boxes != null) {
            return boxes;
        }
        if (shapes.size() >= MAX_CACHED_SHAPES || !world.isLoaded(bx, by, bz)) {
            return null;
        }
        collector.size = 0;
        world.collisionBoxes(bx, by, bz, collector);
        boxes = Arrays.copyOf(collector.boxes, collector.size);
        shapes.put(key, boxes);
        return boxes;
    }

    private void remove(int i) {
        int last = --count;
        x[i] = x[last];
        y[i] = y[last];
        z[i] = z[last];
        prevX[i] = prevX[last];
        prevY[i] = prevY[last];
        prevZ[i] = prevZ[last];
        velX[i] = velX[last];
        velY[i] = velY[last];
        velZ[i] = velZ[last];
    }

    private static int hash(int cx, int cy, int cz) {
        return (cx * 73856093 ^ cy * 19349663 ^ cz * 83492791) & (GRID - 1);
    }

    /** Packs a block position like Minecraft's BlockPos.asLong: 26 bits of x and z, 12 of y. */
    static long key(int bx, int by, int bz) {
        return ((long) bx & 0x3FFFFFFL) << 38 | ((long) bz & 0x3FFFFFFL) << 12 | (long) by & 0xFFFL;
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static final class ShapeCollector implements TerrainWorld.BoxConsumer {
        double[] boxes = new double[24];
        int size;

        @Override
        public void box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
            if (size + 6 > boxes.length) {
                boxes = Arrays.copyOf(boxes, boxes.length * 2);
            }
            boxes[size++] = minX;
            boxes[size++] = minY;
            boxes[size++] = minZ;
            boxes[size++] = maxX;
            boxes[size++] = maxY;
            boxes[size++] = maxZ;
        }
    }
}
