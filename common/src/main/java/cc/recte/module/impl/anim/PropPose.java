package cc.recte.module.impl.anim;

/** A model-view stack that props move. Each call works in the space the previous calls set up, like a PoseStack. */
public interface PropPose {
    void translate(float x, float y, float z);

    /** Rotates by the unit quaternion (x, y, z, w). */
    void rotate(float x, float y, float z, float w);

    void scale(float x, float y, float z);

    /** Rotates about z by roll, then y by yaw, then x by pitch, all in radians; JOML's rotationZYX. */
    default void rotateZyx(float roll, float yaw, float pitch) {
        float[] q = Affine.zyx(roll, yaw, pitch);
        rotate(q[0], q[1], q[2], q[3]);
    }
}
