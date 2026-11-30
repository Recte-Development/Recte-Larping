package cc.recte.module.impl.anim;

/**
 * The head, body, arms and legs of a humanoid model, which versions copy out of their model parts, let emotes and
 * walk styles change, and copy back. Per part: pivot x, y and z in model pixels, then the x, y and z rotations in
 * radians, the way Minecraft's model parts store them.
 */
public final class ModelPose {
    public static final int HEAD = 0;
    public static final int BODY = 1;
    public static final int RIGHT_ARM = 2;
    public static final int LEFT_ARM = 3;
    public static final int RIGHT_LEG = 4;
    public static final int LEFT_LEG = 5;
    static final int PARTS = 6;
    /** Arms and legs, the parts that bend, in the order of bend arrays: right arm, left arm, right leg, left leg. */
    public static final int LIMBS = 4;

    public static final int X = 0;
    public static final int Y = 1;
    public static final int Z = 2;
    public static final int X_ROT = 3;
    public static final int Y_ROT = 4;
    public static final int Z_ROT = 5;
    static final int AXES = 6;

    private final float[] values = new float[PARTS * AXES];

    public void read(int part, float x, float y, float z, float xRot, float yRot, float zRot) {
        int base = part * AXES;
        values[base + X] = x;
        values[base + Y] = y;
        values[base + Z] = z;
        values[base + X_ROT] = xRot;
        values[base + Y_ROT] = yRot;
        values[base + Z_ROT] = zRot;
    }

    public float get(int part, int axis) {
        return values[part * AXES + axis];
    }

    public void set(int part, int axis, float value) {
        values[part * AXES + axis] = value;
    }

    public void copyFrom(ModelPose other) {
        System.arraycopy(other.values, 0, values, 0, values.length);
    }
}
