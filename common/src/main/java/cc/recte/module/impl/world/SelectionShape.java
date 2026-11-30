package cc.recte.module.impl.world;

/**
 * A targeted block's selection shape as edges and boxes, stored relative to the shape's bounding box (0 to 1 on
 * each axis) so the overlay can stretch it over whatever box it is gliding through.
 */
public final class SelectionShape {
    /** Shapes with more edges or boxes keep the vanilla outline. */
    public static final int MAX_EDGES = 128;
    public static final int MAX_BOXES = 32;

    private static final double[] UNIT_BOX = {0, 0, 0, 1, 1, 1};
    private static final double[] UNIT_BOX_EDGES = {
            0, 0, 0, 1, 0, 0,
            0, 0, 1, 1, 0, 1,
            0, 1, 0, 1, 1, 0,
            0, 1, 1, 1, 1, 1,
            0, 0, 0, 0, 1, 0,
            1, 0, 0, 1, 1, 0,
            0, 0, 1, 0, 1, 1,
            1, 0, 1, 1, 1, 1,
            0, 0, 0, 0, 0, 1,
            1, 0, 0, 1, 0, 1,
            0, 1, 0, 0, 1, 1,
            1, 1, 0, 1, 1, 1
    };

    private final double[] bounds;
    private final double[] edges;
    private final double[] boxes;

    private SelectionShape(double[] bounds, double[] edges, double[] boxes) {
        this.bounds = bounds;
        this.edges = edges;
        this.boxes = boxes;
    }

    /** A single box, the only shape 1.8.9 and 1.12.2 select with. */
    public static SelectionShape box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        return new SelectionShape(new double[]{minX, minY, minZ, maxX, maxY, maxZ}, UNIT_BOX_EDGES, UNIT_BOX);
    }

    /** minX, minY, minZ, maxX, maxY, maxZ in the coordinates the shape was built in. Read only, like the others. */
    public double[] bounds() {
        return bounds;
    }

    /** Six values per edge, relative to {@link #bounds}. */
    public double[] edges() {
        return edges;
    }

    /** Six values per box, relative to {@link #bounds}. */
    public double[] boxes() {
        return boxes;
    }

    /** Collects a shape edge by edge and box by box, in the order a voxel shape reports them. */
    public static final class Builder {
        private final double[] edges = new double[MAX_EDGES * 6];
        private final double[] boxes = new double[MAX_BOXES * 6];
        private int edgeCount;
        private int boxCount;
        private boolean tooComplex;

        public void edge(double x1, double y1, double z1, double x2, double y2, double z2) {
            if (edgeCount == MAX_EDGES) {
                tooComplex = true;
                return;
            }
            put(edges, edgeCount++, x1, y1, z1, x2, y2, z2);
        }

        public void box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
            if (boxCount == MAX_BOXES) {
                tooComplex = true;
                return;
            }
            put(boxes, boxCount++, minX, minY, minZ, maxX, maxY, maxZ);
        }

        /** Null when the shape has no edges or more edges or boxes than the limits. */
        public SelectionShape build() {
            if (tooComplex || edgeCount == 0) {
                return null;
            }
            double[] bounds = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE,
                    -Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
            double[] source = boxCount > 0 ? boxes : edges;
            int count = boxCount > 0 ? boxCount : edgeCount;
            for (int i = 0; i < count * 6; i += 6) {
                for (int axis = 0; axis < 3; axis++) {
                    bounds[axis] = Math.min(bounds[axis], Math.min(source[i + axis], source[i + 3 + axis]));
                    bounds[axis + 3] = Math.max(bounds[axis + 3], Math.max(source[i + axis], source[i + 3 + axis]));
                }
            }
            return new SelectionShape(bounds, relative(edges, edgeCount, bounds), relative(boxes, boxCount, bounds));
        }

        private static void put(double[] target, int index, double a, double b, double c, double d, double e,
                                double f) {
            int i = index * 6;
            target[i] = a;
            target[i + 1] = b;
            target[i + 2] = c;
            target[i + 3] = d;
            target[i + 4] = e;
            target[i + 5] = f;
        }

        private static double[] relative(double[] values, int count, double[] bounds) {
            double[] result = new double[count * 6];
            for (int i = 0; i < result.length; i++) {
                int axis = i % 3;
                double size = bounds[axis + 3] - bounds[axis];
                // A flat shape keeps its zero-size axis in the middle of whatever box it is drawn in.
                result[i] = size < 1e-8 ? 0.5 : (values[i] - bounds[axis]) / size;
            }
            return result;
        }
    }
}
