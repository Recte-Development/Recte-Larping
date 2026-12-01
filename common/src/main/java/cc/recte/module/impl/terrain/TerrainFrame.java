package cc.recte.module.impl.terrain;

/** What a version knows about the frame it renders, for {@link MaterialBlock#update}. */
public final class TerrainFrame {
    /** Client time in seconds: client ticks plus the partial tick, over 20. */
    public double seconds;
    /** Rain strength, 0 to 1. */
    public float rain;
    /** The sun's angle in radians, 0 at noon; pi (a sun below the horizon) where the sky has no sun. */
    public float sunAngle;
    /** The sky color as 0xRRGGBB. */
    public int skyColor;
    public double cameraX, cameraY, cameraZ;
    /** Projection times the camera rotation, column-major: camera-relative world position to clip space. */
    public final float[] viewProjection = new float[16];
    public final float[] inverseViewProjection = new float[16];
    public boolean sceneCaptured;
    public boolean cameraInWater;
}
