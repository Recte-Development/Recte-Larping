package cc.recte.module.impl;

import cc.recte.module.impl.effect.Blade;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.TestWorld;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AstralWeaponTrailsTest {
    private final TestWorld world = new TestWorld();
    private final AstralWeaponTrails trails = new AstralWeaponTrails();
    private final Mesh mesh = new Mesh();
    private final Object sword = new Object();

    @BeforeEach
    void viewSpaceMesh() {
        EffectFrame view = new EffectFrame();
        view.rightX = 1f;
        view.upY = 1f;
        mesh.begin(view);
        trails.setEnabled(true);
    }

    @Test
    void bladeFitFindsTheTipAndAPointHalfwayAlong() {
        float[] points = new float[22 * 3];
        int count = 0;
        for (int i = 0; i <= 10; i++) {
            float t = i / 10f;
            for (float z : new float[] {0.47f, 0.53f}) {
                points[count * 3] = t;
                points[count * 3 + 1] = t;
                points[count * 3 + 2] = z;
                count++;
            }
        }
        float[] blade = new float[6];

        assertTrue(Blade.fit(points, count, blade));
        assertEquals(1f, blade[3], 1e-4f);
        assertEquals(1f, blade[4], 1e-4f);
        assertEquals(0.48f, blade[0], 1e-3f);
        assertEquals(0.48f, blade[1], 1e-3f);
    }

    @Test
    void bladeFitRefusesPointsThatBarelySpread() {
        float[] points = {0.5f, 0.5f, 0.5f, 0.52f, 0.51f, 0.5f, 0.49f, 0.5f, 0.51f};

        assertFalse(Blade.fit(points, 3, new float[6]));
    }

    @Test
    void aSwingLeavesARibbonAndSparks() {
        swing(sword, 6);

        trails.drawHands(mesh, 1f);

        assertTrue(mesh.buffer(Mesh.Layer.ALPHA).vertexCount() > 0, "a translucent body");
        assertTrue(mesh.buffer(Mesh.Layer.ADDITIVE).vertexCount() > 0, "glowing lines");
    }

    @Test
    void noTrailWithoutASwing() {
        for (int frame = 0; frame < 6; frame++) {
            trails.capture(AstralWeaponTrails.MAIN_HAND, sword, 0f, -0.2f, -1f, frame * 0.1f, 0.2f, -1f, 0f, 0f);
            trails.tick(world);
        }

        trails.drawHands(mesh, 0f);

        assertEquals(0, mesh.buffer(Mesh.Layer.ADDITIVE).vertexCount());
    }

    @Test
    void switchingItemsStartsTheTrailOver() {
        swing(sword, 6);
        swing(new Object(), 1);

        trails.drawHands(mesh, 1f);

        assertEquals(0, mesh.buffer(Mesh.Layer.ALPHA).vertexCount(), "one sample of the new item draws nothing");
    }

    @Test
    void theTrailFadesAfterTheSwing() {
        swing(sword, 6);
        for (int tick = 0; tick < 10; tick++) {
            trails.tick(world);
        }

        trails.drawHands(mesh, 0f);

        assertEquals(0, mesh.buffer(Mesh.Layer.ALPHA).vertexCount());
    }

    /** Sweeps the blade tip across the view over some ticks while the attack animation runs. */
    private void swing(Object item, int frames) {
        for (int frame = 0; frame < frames; frame++) {
            float angle = frame * 0.35f;
            float tipX = (float) Math.sin(angle) * 0.8f;
            float tipY = (float) Math.cos(angle) * 0.8f;
            trails.capture(AstralWeaponTrails.MAIN_HAND, item, 0f, -0.3f, -1f, tipX, tipY, -1f,
                    0.1f + 0.12f * frame, 0f);
            trails.tick(world);
        }
    }
}
