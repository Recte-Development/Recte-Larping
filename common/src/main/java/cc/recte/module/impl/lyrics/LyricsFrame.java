package cc.recte.module.impl.lyrics;

/** What the version knows about the frame being drawn. Filled by the version before {@code WorldLyrics.frame}. */
public final class LyricsFrame {
    /** The camera, in world coordinates; the mesh is relative to it. */
    public double cameraX, cameraY, cameraZ;
    /** The camera's rotation, from camera space (looking down -Z, +Y up) to world space, as a unit quaternion. */
    public double rotationX, rotationY, rotationZ, rotationW = 1;
    /** Tangents of half the horizontal and the vertical field of view. */
    public double tanHalfFovX, tanHalfFovY;
    public boolean paused;
    /** The local player exists and is alive; lyrics only show then. */
    public boolean alive;
    /** The loaded world and the local player, compared by identity to start over in a new world. */
    public Object world, player;

    /** Sets the rotation of a camera turned by Minecraft's yaw and pitch, in degrees. */
    public void rotation(float yawDegrees, float pitchDegrees) {
        Quat rotation = new Quat(0, 0, 0, 1).rotateXyz(0, Math.PI - Math.toRadians(yawDegrees), 0)
                .rotateXyz(-Math.toRadians(pitchDegrees), 0, 0);
        rotationX = rotation.x;
        rotationY = rotation.y;
        rotationZ = rotation.z;
        rotationW = rotation.w;
    }

    /** The unit vector the camera looks along, in world space, as {x, y, z}. */
    public double[] forward() {
        return rotation().rotate(0, 0, -1);
    }

    Quat rotation() {
        return new Quat(rotationX, rotationY, rotationZ, rotationW);
    }
}
