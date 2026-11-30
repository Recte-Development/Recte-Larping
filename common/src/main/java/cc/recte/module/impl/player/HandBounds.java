package cc.recte.module.impl.player;

import java.util.function.LongSupplier;

/**
 * Where each first-person hand was drawn, in GUI pixels, for {@link ChatHandEditor}. Each frame of the hands starts
 * with {@link #beginFrame}; the hand mixins then add the points of each held item or arm in view space, x to the
 * right, y up and the camera looking down negative z. A hand that has not been drawn for 250 ms has no bounds.
 */
public final class HandBounds {
    private static final long STALE_NANOS = 250_000_000L;

    private final LongSupplier nanoTime;
    private final Extents main = new Extents();
    private final Extents off = new Extents();
    private float xScale;
    private float yScale;
    private int guiWidth;
    private int guiHeight;
    private long frame;

    public HandBounds(LongSupplier nanoTime) {
        this.nanoTime = nanoTime;
    }

    /**
     * Starts a frame of the hands. The scales are the first two diagonal elements of the perspective matrix they are
     * drawn with; the bounds are measured in a GUI of the given size.
     */
    public void beginFrame(float xScale, float yScale, int guiWidth, int guiHeight) {
        this.xScale = xScale;
        this.yScale = yScale;
        this.guiWidth = guiWidth;
        this.guiHeight = guiHeight;
        frame++;
    }

    /** "Left arm" is the side of the screen the hand is drawn on. */
    public void add(boolean offhand, boolean leftArm, float x, float y, float z) {
        // At the near plane and behind it a point has no place on the screen.
        if (z > -0.01f) {
            return;
        }
        Extents extents = offhand ? off : main;
        if (extents.frame != frame) {
            extents.reset(frame, leftArm);
        }
        extents.drawnAt = nanoTime.getAsLong();
        float depth = -z;
        extents.include((xScale * x / depth + 1) / 2 * guiWidth, (1 - yScale * y / depth) / 2 * guiHeight, depth);
    }

    /** Adds a point given in the space that toView maps to view space. */
    public void add(boolean offhand, boolean leftArm, Transform toView, float x, float y, float z) {
        add(offhand, leftArm,
                toView.get(0, 0) * x + toView.get(0, 1) * y + toView.get(0, 2) * z + toView.get(0, 3),
                toView.get(1, 0) * x + toView.get(1, 1) * y + toView.get(1, 2) * z + toView.get(1, 3),
                toView.get(2, 0) * x + toView.get(2, 1) * y + toView.get(2, 2) * z + toView.get(2, 3));
    }

    /** Adds the corners of the box between the two points. */
    public void addBox(boolean offhand, boolean leftArm, Transform toView, float x1, float y1, float z1, float x2,
                       float y2, float z2) {
        for (int corner = 0; corner < 8; corner++) {
            add(offhand, leftArm, toView, (corner & 1) == 0 ? x1 : x2, (corner & 2) == 0 ? y1 : y2,
                    (corner & 4) == 0 ? z1 : z2);
        }
    }

    /** Adds the vertices of a legacy baked quad: four vertices of packed ints, each starting with its position. */
    public void addQuad(boolean offhand, boolean leftArm, Transform toView, int[] vertexData) {
        int stride = vertexData.length / 4;
        for (int i = 0; i < vertexData.length; i += stride) {
            add(offhand, leftArm, toView, Float.intBitsToFloat(vertexData[i]), Float.intBitsToFloat(vertexData[i + 1]),
                    Float.intBitsToFloat(vertexData[i + 2]));
        }
    }

    /** The hand's bounds, or null if it was not drawn in the last 250 ms. */
    public Rect get(boolean offhand) {
        Extents extents = offhand ? off : main;
        if (extents.points == 0 || nanoTime.getAsLong() - extents.drawnAt > STALE_NANOS) {
            return null;
        }
        double depth = extents.depthSum / extents.points;
        int left = (int) Math.floor(extents.minX);
        int top = (int) Math.floor(extents.minY);
        return new Rect(left, top, Math.max(1, (int) Math.ceil(extents.maxX) - left),
                Math.max(1, (int) Math.ceil(extents.maxY) - top), extents.leftArm,
                2 * depth / (xScale * guiWidth), 2 * depth / (yScale * guiHeight));
    }

    /** One hand's bounds, and how far a GUI pixel is in view space at the hand's average depth. */
    public static final class Rect {
        public final int left;
        public final int top;
        public final int width;
        public final int height;
        public final boolean leftArm;
        public final double unitsPerPixelX;
        public final double unitsPerPixelY;

        Rect(int left, int top, int width, int height, boolean leftArm, double unitsPerPixelX,
             double unitsPerPixelY) {
            this.left = left;
            this.top = top;
            this.width = width;
            this.height = height;
            this.leftArm = leftArm;
            this.unitsPerPixelX = unitsPerPixelX;
            this.unitsPerPixelY = unitsPerPixelY;
        }

        public boolean contains(float x, float y) {
            return x >= left && y >= top && x < left + width && y < top + height;
        }
    }

    private static final class Extents {
        long frame = -1;
        long drawnAt;
        boolean leftArm;
        int points;
        double minX;
        double minY;
        double maxX;
        double maxY;
        double depthSum;

        void reset(long frame, boolean leftArm) {
            this.frame = frame;
            this.leftArm = leftArm;
            points = 0;
            depthSum = 0;
            minX = minY = Double.MAX_VALUE;
            maxX = maxY = -Double.MAX_VALUE;
        }

        void include(double x, double y, float depth) {
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
            depthSum += depth;
            points++;
        }
    }
}
