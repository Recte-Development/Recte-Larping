package cc.recte.module.impl.guiworld;

/**
 * A world position with a yaw and pitch in degrees, in Minecraft's convention: yaw 0 faces south (+z) and grows
 * clockwise seen from above, positive pitch looks down. For a world panel it is the panel's center, facing away
 * from the viewer it was placed for.
 */
public final class Pose {
    /** Panels are never placed steeper than this, so they stay readable when opened looking straight up or down. */
    static final double MAX_PITCH = 70.0;

    public final double x;
    public final double y;
    public final double z;
    public final double yaw;
    public final double pitch;

    public Pose(double x, double y, double z, double yaw, double pitch) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    /** {@code distance} ahead of the position along the view, with the pitch limited to {@link #MAX_PITCH}. */
    public static Pose ahead(double x, double y, double z, double yaw, double pitch, double distance) {
        double limited = clamp(pitch, -MAX_PITCH, MAX_PITCH);
        double[] forward = forward(yaw, limited);
        return new Pose(x + forward[0] * distance, y + forward[1] * distance, z + forward[2] * distance, yaw, limited);
    }

    /** At the point, facing away from the viewer, pitch limited to {@link #MAX_PITCH}. */
    public static Pose facingAway(double x, double y, double z, double viewerX, double viewerY, double viewerZ) {
        double dx = x - viewerX;
        double dy = y - viewerY;
        double dz = z - viewerZ;
        double yaw = Math.toDegrees(Math.atan2(-dx, dz));
        double pitch = Math.toDegrees(Math.atan2(-dy, Math.hypot(dx, dz)));
        return new Pose(x, y, z, yaw, clamp(pitch, -MAX_PITCH, MAX_PITCH));
    }

    /**
     * The panel pose that puts its point at {@code (right, up)} on the viewer's ray, {@code distance} away, while
     * the panel faces away from the viewer: what dragging the panel by that point needs.
     */
    public static Pose holding(double viewerX, double viewerY, double viewerZ, double[] ray, double distance,
                               double right, double up) {
        double heldX = viewerX + ray[0] * distance;
        double heldY = viewerY + ray[1] * distance;
        double heldZ = viewerZ + ray[2] * distance;
        Pose pose = facingAway(heldX, heldY, heldZ, viewerX, viewerY, viewerZ);
        // The facing depends on the center, which depends on the facing; a few rounds settle it.
        for (int i = 0; i < 5; i++) {
            double[] held = pose.point(right, up);
            pose = facingAway(heldX - (held[0] - pose.x), heldY - (held[1] - pose.y), heldZ - (held[2] - pose.z),
                    viewerX, viewerY, viewerZ);
        }
        double[] held = pose.point(right, up);
        return new Pose(heldX - (held[0] - pose.x), heldY - (held[1] - pose.y), heldZ - (held[2] - pose.z), pose.yaw,
                pose.pitch);
    }

    public Pose movedBy(double dx, double dy, double dz) {
        return new Pose(x + dx, y + dy, z + dz, yaw, pitch);
    }

    public static double[] forward(double yaw, double pitch) {
        double yawRadians = Math.toRadians(yaw);
        double pitchRadians = Math.toRadians(pitch);
        return new double[]{-Math.sin(yawRadians) * Math.cos(pitchRadians), -Math.sin(pitchRadians),
                Math.cos(yawRadians) * Math.cos(pitchRadians)};
    }

    public double[] forward() {
        return forward(yaw, pitch);
    }

    /** Horizontal, to the right of someone looking along {@link #forward}. */
    public double[] right() {
        double yawRadians = Math.toRadians(yaw);
        return new double[]{-Math.cos(yawRadians), 0.0, -Math.sin(yawRadians)};
    }

    public double[] up() {
        double[] right = right();
        double[] forward = forward();
        return new double[]{right[1] * forward[2] - right[2] * forward[1], right[2] * forward[0] - right[0] * forward[2],
                right[0] * forward[1] - right[1] * forward[0]};
    }

    /** The world point {@code right} blocks to the right of the center and {@code up} blocks above it. */
    public double[] point(double right, double up) {
        double[] r = right();
        double[] u = up();
        return new double[]{x + r[0] * right + u[0] * up, y + r[1] * right + u[1] * up, z + r[2] * right + u[2] * up};
    }

    /** True when the viewer is behind the panel's front, so it sees the panel's face. */
    public boolean facesViewerAt(double viewerX, double viewerY, double viewerZ) {
        double[] forward = forward();
        return forward[0] * (x - viewerX) + forward[1] * (y - viewerY) + forward[2] * (z - viewerZ) > 0.0;
    }

    public double distanceTo(double otherX, double otherY, double otherZ) {
        double dx = x - otherX;
        double dy = y - otherY;
        double dz = z - otherZ;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /**
     * How the panel's GUI plane lands on screen: GUI point {@code (u, v)} sits {@code (u - centerU) * blocksPerPixel}
     * blocks right of the center and {@code (centerV - v) * blocksPerPixel} above it. {@code viewProjection} is the
     * world view and projection matrix, column-major, for positions relative to the origin; the result maps to GUI
     * pixels of a {@code width} by {@code height} screen.
     */
    public Homography projection(double blocksPerPixel, double centerU, double centerV, double originX,
                                 double originY, double originZ, float[] viewProjection, double width, double height) {
        double[] right = right();
        double[] up = up();
        double ux = right[0] * blocksPerPixel;
        double uy = right[1] * blocksPerPixel;
        double uz = right[2] * blocksPerPixel;
        double vx = -up[0] * blocksPerPixel;
        double vy = -up[1] * blocksPerPixel;
        double vz = -up[2] * blocksPerPixel;
        double ox = x - originX - ux * centerU - vx * centerV;
        double oy = y - originY - uy * centerU - vy * centerV;
        double oz = z - originZ - uz * centerU - vz * centerV;
        double[] u = clipRow(viewProjection, ux, uy, uz, 0.0);
        double[] v = clipRow(viewProjection, vx, vy, vz, 0.0);
        double[] o = clipRow(viewProjection, ox, oy, oz, 1.0);
        double halfWidth = width / 2.0;
        double halfHeight = height / 2.0;
        return new Homography(
                halfWidth * (u[0] + u[2]), halfWidth * (v[0] + v[2]), halfWidth * (o[0] + o[2]),
                halfHeight * (u[2] - u[1]), halfHeight * (v[2] - v[1]), halfHeight * (o[2] - o[1]),
                u[2], v[2], o[2],
                Homography.PANEL_MIN_DEPTH);
    }

    /** Clip-space x, y and w of the column-major matrix applied to {@code (x, y, z, w)}. */
    private static double[] clipRow(float[] m, double x, double y, double z, double w) {
        return new double[]{
                m[0] * x + m[4] * y + m[8] * z + m[12] * w,
                m[1] * x + m[5] * y + m[9] * z + m[13] * w,
                m[3] * x + m[7] * y + m[11] * z + m[15] * w};
    }

    static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
