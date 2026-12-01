package cc.recte.module.impl.guiworld;

/**
 * The world camera of the last rendered frame: column-major view and projection matrices for positions relative to
 * {@code origin}, as the version drew the world with them, and its field of view.
 */
public final class CameraFrame {
    public final double originX;
    public final double originY;
    public final double originZ;
    private final float[] view;
    private final float[] viewProjection;
    /** The vertical field of view drawn with, and the one the options set, in degrees. */
    public final double fov;
    public final double fovSetting;

    public CameraFrame(double originX, double originY, double originZ, float[] view, float[] projection, double fov,
                       double fovSetting) {
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        this.view = view.clone();
        this.viewProjection = multiply(projection, view);
        this.fov = fov;
        this.fovSetting = fovSetting;
    }

    public float[] viewProjection() {
        return viewProjection.clone();
    }

    /** World position of the eye: the view is rigid, so the eye sits at minus its rotated-back translation. */
    public double[] position() {
        double[] position = new double[3];
        for (int axis = 0; axis < 3; axis++) {
            position[axis] = -(view[axis * 4] * view[12] + view[axis * 4 + 1] * view[13] + view[axis * 4 + 2] * view[14]);
        }
        position[0] += originX;
        position[1] += originY;
        position[2] += originZ;
        return position;
    }

    /** The unit direction the eye looks along, which eye space has as minus z. */
    public double[] forward() {
        double x = -view[2];
        double y = -view[6];
        double z = -view[10];
        double length = Math.sqrt(x * x + y * y + z * z);
        return length < 1.0E-9 ? new double[]{0, 0, 1} : new double[]{x / length, y / length, z / length};
    }

    public double yaw() {
        double[] forward = forward();
        return Math.toDegrees(Math.atan2(-forward[0], forward[2]));
    }

    public double pitch() {
        return Math.toDegrees(Math.asin(Pose.clamp(-forward()[1], -1.0, 1.0)));
    }

    /**
     * Turns a size measured on screen at the drawn field of view into the size at the options' one, so zooming or
     * sprinting while a panel opens does not change how big it is made.
     */
    public double fovScale() {
        if (fov <= 1 || fov >= 179 || fovSetting <= 1 || fovSetting >= 179) {
            return 1.0;
        }
        return Math.tan(Math.toRadians(fov) / 2.0) / Math.tan(Math.toRadians(fovSetting) / 2.0);
    }

    static float[] multiply(float[] a, float[] b) {
        float[] product = new float[16];
        for (int column = 0; column < 4; column++) {
            for (int row = 0; row < 4; row++) {
                float sum = 0;
                for (int k = 0; k < 4; k++) {
                    sum += a[k * 4 + row] * b[column * 4 + k];
                }
                product[column * 4 + row] = sum;
            }
        }
        return product;
    }
}
