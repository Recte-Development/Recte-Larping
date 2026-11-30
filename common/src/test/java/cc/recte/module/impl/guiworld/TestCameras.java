package cc.recte.module.impl.guiworld;

/** Camera frames built the way the games build theirs: a rotation for the view, an OpenGL perspective projection. */
public final class TestCameras {
    private TestCameras() {
    }

    /** At the eye, looking along yaw and pitch, with a vertical field of view on a screen of that aspect. */
    public static CameraFrame looking(double eyeX, double eyeY, double eyeZ, double yaw, double pitch, double fov,
                                      double fovSetting, double aspect) {
        float[] view = multiply(rotation(pitch, 1, 0, 0), rotation(yaw + 180, 0, 1, 0));
        return new CameraFrame(eyeX, eyeY, eyeZ, view, perspective(fov, aspect, 0.05, 1000), fov, fovSetting);
    }

    /** Column-major rotation by degrees around a unit axis, as glRotate makes it. */
    static float[] rotation(double degrees, double x, double y, double z) {
        double radians = Math.toRadians(degrees);
        double c = Math.cos(radians);
        double s = Math.sin(radians);
        double t = 1 - c;
        return new float[]{
                (float) (t * x * x + c), (float) (t * x * y + s * z), (float) (t * x * z - s * y), 0,
                (float) (t * x * y - s * z), (float) (t * y * y + c), (float) (t * y * z + s * x), 0,
                (float) (t * x * z + s * y), (float) (t * y * z - s * x), (float) (t * z * z + c), 0,
                0, 0, 0, 1};
    }

    static float[] perspective(double fov, double aspect, double near, double far) {
        double f = 1.0 / Math.tan(Math.toRadians(fov) / 2.0);
        return new float[]{
                (float) (f / aspect), 0, 0, 0,
                0, (float) f, 0, 0,
                0, 0, (float) ((far + near) / (near - far)), -1,
                0, 0, (float) (2 * far * near / (near - far)), 0};
    }

    static float[] multiply(float[] a, float[] b) {
        return CameraFrame.multiply(a, b);
    }
}
