package cc.recte.module.impl.terrain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Runs without any terrain module enabled, so only what the frame itself carries is set. */
class MaterialBlockTest {
    @Test
    void fillsFrameValuesInBlockOrder() {
        TerrainFrame frame = new TerrainFrame();
        frame.seconds = 12.5;
        frame.rain = 0.5f;
        frame.sunAngle = 0f;
        frame.skyColor = 0x336699;
        frame.cameraX = 8192 + 10.5;
        frame.cameraY = 70;
        frame.cameraZ = -20;
        frame.cameraInWater = true;
        for (int i = 0; i < 16; i++) {
            frame.viewProjection[i] = i;
            frame.inverseViewProjection[i] = -i;
        }
        MaterialBlock block = new MaterialBlock();

        block.update(frame);
        float[] v = block.values();

        assertEquals(68 * 4, v.length);
        assertEquals(12.5f, v[MaterialBlock.WIND_TIME + 3]);
        assertEquals(1f, v[MaterialBlock.MODES + 3]);
        assertEquals(0f, v[MaterialBlock.MODES + 2]);
        // Noon: the sun is straight up, and half rain hides some of it.
        assertEquals(0f, v[MaterialBlock.SUN], 1e-6);
        assertEquals(1f, v[MaterialBlock.SUN + 1], 1e-6);
        assertEquals(1f - 0.5f * 0.9f, v[MaterialBlock.SUN + 3], 1e-6);
        assertEquals(0x33 / 255f, v[MaterialBlock.SKY], 1e-6);
        assertEquals(0.5f, v[MaterialBlock.SKY + 3]);
        assertEquals(10.5f, v[MaterialBlock.CAMERA], 1e-6);
        assertEquals(70f, v[MaterialBlock.CAMERA + 1]);
        assertEquals(-20f, v[MaterialBlock.CAMERA + 2]);
        assertEquals(15f, v[MaterialBlock.VIEW_PROJECTION + 15]);
        assertEquals(-15f, v[MaterialBlock.INVERSE_VIEW_PROJECTION + 15]);
        assertEquals(0f, v[MaterialBlock.SNOW_TRAIL]);
        assertEquals(8202.5f, v[MaterialBlock.CAMERA_WORLD], 1e-3);
        assertEquals(MaterialBlock.CAMERA_WORLD, MaterialBlock.SNOW_TRAIL + SnowTrail.FLOATS);
    }

    @Test
    void membersSpanTheWholeBlock() {
        int vec4s = 0;
        for (int count : MaterialBlock.MEMBER_VEC4S) {
            vec4s += count;
        }

        assertEquals(MaterialBlock.MEMBERS.length, MaterialBlock.MEMBER_VEC4S.length);
        assertEquals(MaterialBlock.VEC4S, vec4s);
    }

    @Test
    void theWindMovesWithFrameTimeAndSkipsLongGaps() {
        TerrainFrame frame = new TerrainFrame();
        MaterialBlock block = new MaterialBlock();
        frame.seconds = 1;
        block.update(frame);
        frame.seconds = 1.05;
        block.update(frame);
        assertEquals(0.05f, block.values()[MaterialBlock.WIND_TIME], 1e-6);

        frame.seconds = 30;
        block.update(frame);
        assertEquals(0.15f, block.values()[MaterialBlock.WIND_TIME], 1e-6);
    }

    @Test
    void sceneCaptureFlagsOnlyItsValue() {
        MaterialBlock block = new MaterialBlock();
        block.update(new TerrainFrame());
        block.setSceneCaptured(true);

        assertEquals(1f, block.values()[MaterialBlock.MODES + 2]);
        assertEquals(0f, block.values()[MaterialBlock.MODES + 3]);
    }
}
