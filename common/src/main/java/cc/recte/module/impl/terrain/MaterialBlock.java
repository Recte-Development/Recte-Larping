package cc.recte.module.impl.terrain;

import cc.recte.module.impl.RealisticWater;
import cc.recte.module.impl.SnowGround;
import cc.recte.module.impl.WavingFoliage;
import cc.recte.module.impl.WetGround;
import cc.recte.module.impl.world.EnabledModules;

import java.util.Arrays;

/**
 * The terrain shaders' parameters for one frame, as 68 vec4s in the order of the {@code RecteMaterial} uniform
 * block (std140 on 1.21.11, plain uniforms on 1.8.9 and 1.12.2):
 * <pre>
 * 0  WindTime              foliage time (scaled by Speed), Strength, Gusts 0..1, seconds
 * 1  Water                 Intensity, Waves, world reflections, module on
 * 2  WaterFlags            Foam, Caustics, Underwater, depth zero-to-one (always 0: these versions use -1..1)
 * 3  Wet                   puddle coverage, shine, raindrop strength (0 off, 1 plus rain), flooded
 * 4  Modes                 Wet Ground on, its world reflections, scene captured this frame, camera in water
 * 5  Sun                   direction toward the sun (x, y, 0), how visible it is
 * 6  Sky                   sky color, rain 0..1
 * 7  Camera                camera x and z modulo 8192, camera y, Wet Ground wetness
 * 8  Snow                  Coverage, Depth, Sparkle, quality 0..2
 * 9  ViewProjection        mat4: camera-relative world position to clip space
 * 13 InverseViewProjection mat4
 * 17 SnowTrailInfo         footstep count
 * 18 SnowTrailBounds       footsteps' camera-relative min x, min z, max x, max z
 * 19 SnowTracks[48]        camera-relative footstep and its strength
 * 67 CameraWorld           camera position
 * </pre>
 * Percent settings are passed as 0..1. Matrices are column-major.
 */
public final class MaterialBlock {
    public static final int VEC4S = 68;
    public static final int FLOATS = VEC4S * 4;
    public static final int BYTES = FLOATS * 4;
    /** The block's members in order, for programs that take them as separate uniforms. */
    public static final String[] MEMBERS = {"WindTime", "Water", "WaterFlags", "Wet", "Modes", "Sun", "Sky", "Camera",
            "Snow", "ViewProjection", "InverseViewProjection", "SnowTrailInfo", "SnowTrailBounds", "SnowTracks",
            "CameraWorld"};
    /** How many vec4s each member spans: 4 for a matrix, 48 for the footstep array. */
    public static final int[] MEMBER_VEC4S = {1, 1, 1, 1, 1, 1, 1, 1, 1, 4, 4, 1, 1, SnowTrail.TRACKS, 1};
    static final int WIND_TIME = 0;
    static final int WATER = 4;
    static final int WATER_FLAGS = 8;
    static final int WET = 12;
    static final int MODES = 16;
    static final int SUN = 20;
    static final int SKY = 24;
    static final int CAMERA = 28;
    static final int SNOW = 32;
    static final int VIEW_PROJECTION = 36;
    static final int INVERSE_VIEW_PROJECTION = 52;
    static final int SNOW_TRAIL = 68;
    static final int CAMERA_WORLD = 268;
    /** Frames further apart than this do not move the wind further, in seconds. */
    private static final double MAX_FRAME_STEP = 0.1;

    private final float[] values = new float[FLOATS];
    private double foliageTime;
    private double lastSeconds = Double.NaN;

    /** The current values, in block order; read them, do not keep them. */
    public float[] values() {
        return values;
    }

    /** Restarts the wind, for a new world. */
    public void reset() {
        foliageTime = 0;
        lastSeconds = Double.NaN;
    }

    /** Fills every value for this frame from the frame and the enabled terrain modules. */
    public void update(TerrainFrame frame) {
        WavingFoliage foliage = EnabledModules.get(WavingFoliage.class);
        RealisticWater water = EnabledModules.get(RealisticWater.class);
        WetGround wet = EnabledModules.get(WetGround.class);
        SnowGround snow = EnabledModules.get(SnowGround.class);
        double seconds = frame.seconds;
        double step = Double.isNaN(lastSeconds) ? 0 : Math.max(0, Math.min(MAX_FRAME_STEP, seconds - lastSeconds));
        foliageTime += step * (foliage != null ? foliage.speed() : 1);
        lastSeconds = seconds;

        float rain = clamp(frame.rain);
        float puddles = wet != null ? wet.puddles() : 0;
        float shine = wet != null ? wet.shine() : 0;
        float wetness = wet != null ? wet.wetness() : 0;
        if (wet != null && wet.wetterInRain()) {
            puddles = Math.min(1, puddles + rain * 0.35f);
            shine = Math.min(1, shine + rain * 0.25f);
            wetness = Math.min(1, wetness + rain * 0.25f);
        }
        float sunX = (float) -Math.sin(frame.sunAngle);
        float sunY = (float) Math.cos(frame.sunAngle);
        float sunVisible = clamp(sunY * 1.8f + 0.15f) * (1 - rain * 0.9f);

        put(WIND_TIME, (float) foliageTime, foliage != null ? foliage.strength() : 0,
                foliage != null ? foliage.gusts() : 0, (float) seconds);
        put(WATER, water != null ? water.intensity() : 0, water != null ? water.waves() : 0,
                flag(water != null && water.worldReflections()), flag(water != null));
        put(WATER_FLAGS, flag(water != null && water.foam()), flag(water != null && water.caustics()),
                flag(water != null && water.underwater()), 0);
        put(WET, puddles, shine, wet != null && wet.raindrops() ? 1 + rain : 0, flag(wet != null && wet.flooded()));
        put(MODES, flag(wet != null), flag(wet != null && wet.worldReflections()), flag(frame.sceneCaptured),
                flag(frame.cameraInWater));
        put(SUN, sunX, sunY, 0, sunVisible);
        put(SKY, (frame.skyColor >> 16 & 0xFF) / 255f, (frame.skyColor >> 8 & 0xFF) / 255f,
                (frame.skyColor & 0xFF) / 255f, rain);
        put(CAMERA, (float) (frame.cameraX % 8192), (float) frame.cameraY, (float) (frame.cameraZ % 8192), wetness);
        put(SNOW, snow != null ? snow.coverage() : 0, snow != null ? snow.depth() : 0,
                snow != null ? snow.sparkle() : 0, snow != null ? snow.qualityLevel() : 0);
        System.arraycopy(frame.viewProjection, 0, values, VIEW_PROJECTION, 16);
        System.arraycopy(frame.inverseViewProjection, 0, values, INVERSE_VIEW_PROJECTION, 16);
        if (snow != null) {
            snow.writeTrail(values, SNOW_TRAIL, frame.cameraX, frame.cameraY, frame.cameraZ, frame.seconds);
        } else {
            Arrays.fill(values, SNOW_TRAIL, SNOW_TRAIL + SnowTrail.FLOATS, 0f);
        }
        put(CAMERA_WORLD, (float) frame.cameraX, (float) frame.cameraY, (float) frame.cameraZ, 0);
    }

    /** Marks whether the scene color and depth were copied this frame, for passes that read them. */
    public void setSceneCaptured(boolean captured) {
        values[MODES + 2] = flag(captured);
    }

    private void put(int index, float a, float b, float c, float d) {
        values[index] = a;
        values[index + 1] = b;
        values[index + 2] = c;
        values[index + 3] = d;
    }

    private static float flag(boolean on) {
        return on ? 1 : 0;
    }

    private static float clamp(float value) {
        return Math.max(0, Math.min(1, value));
    }
}
