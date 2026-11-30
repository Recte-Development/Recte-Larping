package cc.recte.module.impl.guiworld;

/**
 * A projective map of the GUI plane onto the screen: {@code (x, y)} goes to {@code (X / W, Y / W)} for
 * {@code (X, Y, W) = M (x, y, 1)}. W is the depth: points with W below the minimum depth are behind the viewer or
 * too close to it, and the inverse reports them as {@link #OFFSCREEN}. Versions draw through it by putting the
 * matrix into the GPU transform, which interpolates textures and colors with perspective.
 */
public final class Homography {
    /** What the inverse returns for screen points no part of the plane in front of the viewer covers. */
    public static final double OFFSCREEN = -10000.0;
    /** The smallest depth of a world panel's point, in blocks along the view, that still draws. */
    static final double PANEL_MIN_DEPTH = 0.02;
    /** The smallest relative depth of a turned menu: its near edge may not come closer than a fifth of the focus. */
    static final double MENU_MIN_DEPTH = 0.2;

    private final double m00;
    private final double m01;
    private final double m02;
    private final double m10;
    private final double m11;
    private final double m12;
    private final double m20;
    private final double m21;
    private final double m22;
    private final double minDepth;

    public Homography(double m00, double m01, double m02, double m10, double m11, double m12,
                      double m20, double m21, double m22, double minDepth) {
        this.m00 = m00;
        this.m01 = m01;
        this.m02 = m02;
        this.m10 = m10;
        this.m11 = m11;
        this.m12 = m12;
        this.m20 = m20;
        this.m21 = m21;
        this.m22 = m22;
        this.minDepth = minDepth;
    }

    /**
     * The reference's turned menu: the plane is scaled by {@code scale} around the pivot, turned by {@code angle}
     * radians around the vertical line through it, seen from {@code focal} pixels away, and moved so the pivot
     * lands on the target. Depth is relative to the focal distance, 1 at the pivot.
     */
    public static Homography turned(double pivotX, double pivotY, double targetX, double targetY, double scale,
                                    double angle, double focal) {
        double cos = Math.cos(angle);
        double a = scale * Math.sin(angle) / focal;
        double depthAtOrigin = 1.0 - a * pivotX;
        return new Homography(
                targetX * a + scale * cos, 0.0, targetX * depthAtOrigin - scale * cos * pivotX,
                targetY * a, scale, targetY * depthAtOrigin - scale * pivotY,
                a, 0.0, depthAtOrigin,
                MENU_MIN_DEPTH);
    }

    public static Homography identity() {
        return new Homography(1, 0, 0, 0, 1, 0, 0, 0, 1, MENU_MIN_DEPTH);
    }

    public double m00() {
        return m00;
    }

    public double m01() {
        return m01;
    }

    public double m02() {
        return m02;
    }

    public double m10() {
        return m10;
    }

    public double m11() {
        return m11;
    }

    public double m12() {
        return m12;
    }

    public double m20() {
        return m20;
    }

    public double m21() {
        return m21;
    }

    public double m22() {
        return m22;
    }

    public double depth(double x, double y) {
        return m20 * x + m21 * y + m22;
    }

    public boolean isInFront(double x, double y) {
        return depth(x, y) >= minDepth;
    }

    /** Where the plane point lands on screen; points behind the minimum depth are pushed out to it. */
    public double[] forward(double x, double y) {
        double w = Math.max(minDepth, depth(x, y));
        return new double[]{(m00 * x + m01 * y + m02) / w, (m10 * x + m11 * y + m12) / w};
    }

    /** The plane point that lands on the screen point, or {@link #OFFSCREEN} twice. */
    public double[] inverse(double screenX, double screenY) {
        double x = (m11 * m22 - m12 * m21) * screenX + (m02 * m21 - m01 * m22) * screenY + (m01 * m12 - m02 * m11);
        double y = (m12 * m20 - m10 * m22) * screenX + (m00 * m22 - m02 * m20) * screenY + (m02 * m10 - m00 * m12);
        double w = (m10 * m21 - m11 * m20) * screenX + (m01 * m20 - m00 * m21) * screenY + (m00 * m11 - m01 * m10);
        if (Math.abs(w) < 1.0E-12) {
            return new double[]{OFFSCREEN, OFFSCREEN};
        }
        double planeX = x / w;
        double planeY = y / w;
        if (!Double.isFinite(planeX) || !Double.isFinite(planeY) || !isInFront(planeX, planeY)) {
            return new double[]{OFFSCREEN, OFFSCREEN};
        }
        return new double[]{planeX, planeY};
    }

    /**
     * Screen bounds {left, top, right, bottom} of the plane rectangle's part in front of the minimum depth, or
     * {@link #OFFSCREEN} four times when none of it is.
     */
    public double[] bounds(double left, double top, double right, double bottom) {
        double[][] corners = {{left, top}, {left, bottom}, {right, bottom}, {right, top}};
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        boolean any = false;
        for (int i = 0; i < 4; i++) {
            double[] from = corners[i];
            double[] to = corners[(i + 1) & 3];
            double fromDepth = depth(from[0], from[1]) - minDepth;
            double toDepth = depth(to[0], to[1]) - minDepth;
            if (fromDepth >= 0) {
                double[] point = forward(from[0], from[1]);
                any = true;
                minX = Math.min(minX, point[0]);
                minY = Math.min(minY, point[1]);
                maxX = Math.max(maxX, point[0]);
                maxY = Math.max(maxY, point[1]);
            }
            if (fromDepth >= 0 != toDepth >= 0) {
                // The edge crosses the minimum depth: its crossing point bounds what is in front.
                double t = fromDepth / (fromDepth - toDepth);
                double[] point = forward(from[0] + (to[0] - from[0]) * t, from[1] + (to[1] - from[1]) * t);
                any = true;
                minX = Math.min(minX, point[0]);
                minY = Math.min(minY, point[1]);
                maxX = Math.max(maxX, point[0]);
                maxY = Math.max(maxY, point[1]);
            }
        }
        return any ? new double[]{minX, minY, maxX, maxY} : new double[]{OFFSCREEN, OFFSCREEN, OFFSCREEN, OFFSCREEN};
    }
}
