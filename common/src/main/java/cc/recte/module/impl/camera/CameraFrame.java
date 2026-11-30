package cc.recte.module.impl.camera;

/**
 * The camera of the frame being drawn. Each version's world-render hook fills one for Waypoints, which draws the
 * world markers from it at once and projects the HUD labels with it later in the same frame.
 */
public final class CameraFrame {
    /** World position that {@link #viewProjection} takes points relative to. */
    public double originX, originY, originZ;
    /** The eye, in world coordinates. */
    public double cameraX, cameraY, cameraZ;
    /** Unit vector along the view direction, in world space. */
    public double forwardX, forwardY, forwardZ;
    /** Projection times model-view, column-major as OpenGL keeps them: a point minus the origin to clip space. */
    public final float[] viewProjection = new float[16];
    /** The level's lowest block y, and one above its highest. */
    public int minY, maxY;

    public double distance(double x, double y, double z) {
        double dx = x - cameraX;
        double dy = y - cameraY;
        double dz = z - cameraZ;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /**
     * Writes where a world point shows on a screen of the given size, top left origin, to out[0] and out[1], and
     * returns true; returns false for points behind the near plane or past the screen's edges. The far plane is
     * not checked, since the point lands on the HUD rather than in the world.
     */
    public boolean project(double x, double y, double z, float width, float height, float[] out) {
        float[] m = viewProjection;
        double rx = x - originX;
        double ry = y - originY;
        double rz = z - originZ;
        double clipX = m[0] * rx + m[4] * ry + m[8] * rz + m[12];
        double clipY = m[1] * rx + m[5] * ry + m[9] * rz + m[13];
        double clipZ = m[2] * rx + m[6] * ry + m[10] * rz + m[14];
        double clipW = m[3] * rx + m[7] * ry + m[11] * rz + m[15];
        if (!(clipW > 1e-4) || clipZ < -clipW || Math.abs(clipX) > clipW || Math.abs(clipY) > clipW) {
            return false;
        }
        out[0] = (float) ((clipX / clipW + 1) * width * 0.5);
        out[1] = (float) ((1 - clipY / clipW) * height * 0.5);
        return true;
    }
}
