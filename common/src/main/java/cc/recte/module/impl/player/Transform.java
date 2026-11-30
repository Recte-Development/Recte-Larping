package cc.recte.module.impl.player;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/**
 * An affine 4x4 matrix built from the calls Minecraft's matrix stacks take, each one applied after those before it,
 * so a sequence reads the same as the GlStateManager or PoseStack calls it replaces. Rotations are in degrees and
 * counterclockwise when looking down the positive axis, as in glRotatef and Mojang's {@code Axis.XP.rotationDegrees}.
 */
public final class Transform {
    // Column-major, the layout glMultMatrix and JOML read.
    private final float[] m = new float[16];
    private FloatBuffer buffer;

    public Transform() {
        identity();
    }

    public Transform identity() {
        for (int i = 0; i < 16; i++) {
            m[i] = i % 5 == 0 ? 1 : 0;
        }
        return this;
    }

    public Transform translate(float x, float y, float z) {
        for (int row = 0; row < 4; row++) {
            m[12 + row] += m[row] * x + m[4 + row] * y + m[8 + row] * z;
        }
        return this;
    }

    public Transform scale(float x, float y, float z) {
        for (int row = 0; row < 4; row++) {
            m[row] *= x;
            m[4 + row] *= y;
            m[8 + row] *= z;
        }
        return this;
    }

    public Transform rotateX(float degrees) {
        return rotate(4, 8, degrees);
    }

    public Transform rotateY(float degrees) {
        return rotate(8, 0, degrees);
    }

    public Transform rotateZ(float degrees) {
        return rotate(0, 4, degrees);
    }

    /** Turns the two basis columns that start at {@code a} and {@code b}, b being a quarter turn ahead of a. */
    private Transform rotate(int a, int b, float degrees) {
        double radians = Math.toRadians(degrees);
        float cos = (float) Math.cos(radians);
        float sin = (float) Math.sin(radians);
        for (int row = 0; row < 4; row++) {
            float columnA = m[a + row];
            float columnB = m[b + row];
            m[a + row] = columnA * cos + columnB * sin;
            m[b + row] = columnB * cos - columnA * sin;
        }
        return this;
    }

    /** Replaces the matrix with the buffer's first 16 floats, column-major, as glGetFloat writes a matrix. */
    public Transform load(FloatBuffer columnMajor) {
        for (int i = 0; i < 16; i++) {
            m[i] = columnMajor.get(i);
        }
        return this;
    }

    /** The element at the row and column, both 0..3. */
    public float get(int row, int column) {
        return m[column * 4 + row];
    }

    /**
     * The matrix as 16 column-major floats in a direct buffer, positioned at 0, as {@code GlStateManager.multMatrix}
     * and JOML's {@code Matrix4f.set(FloatBuffer)} read it. The same buffer is refilled by every call.
     */
    public FloatBuffer buffer() {
        if (buffer == null) {
            buffer = ByteBuffer.allocateDirect(16 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        }
        buffer.clear();
        buffer.put(m);
        buffer.flip();
        return buffer;
    }
}
