package cc.recte.module.impl;

import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.TestWorld;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ModeSetting;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JumpFxTest {
    private final TestWorld world = new TestWorld();
    private final JumpFx jumpFx = new JumpFx();

    @Test
    void landingAfterAJumpStartsACircle() {
        standThenJump();
        assertEquals(0, drawnVertices());

        land();

        assertTrue(drawnVertices() > 0, "the circle is drawn after landing");
    }

    @Test
    void everyCircleStyleDrawsThroughoutItsLife() {
        for (String style : new String[] {"Ripple", "Shockwave", "Rune", "Bloom", "Corona", "Vortex", "Spectrum"}) {
            TestWorld.<ModeSetting>setting(jumpFx, "Mode").set(style);
            standThenJump();
            land();
            for (int tick = 0; tick < 15; tick++) {
                assertTrue(drawnVertices() > 0, style + " is drawn " + tick + " ticks after landing");
                jumpFx.tick(world);
            }
        }
    }

    @Test
    void jumpTriggerRingsParticlesAroundTheTakeoffPoint() {
        TestWorld.<ModeSetting>setting(jumpFx, "Mode").set("Cloud");
        TestWorld.<ModeSetting>setting(jumpFx, "Trigger").set("Jump");

        standThenJump();

        assertEquals(16, world.particles.size());
        for (double[] particle : world.particles) {
            assertEquals(0.6, Math.hypot(particle[0], particle[2]), 1e-9);
            assertEquals(64.05, particle[1], 1e-9);
            assertEquals(0.02, particle[4], 1e-9);
        }
    }

    @Test
    void walkingOffALedgeCountsAsALanding() {
        TestWorld.<ModeSetting>setting(jumpFx, "Mode").set("Cloud");
        jumpFx.tick(world);
        jumpFx.tick(world);
        world.step(0.3, 63.9, 0, false);
        jumpFx.tick(world);
        world.step(0.6, 63, 0, true);
        jumpFx.tick(world);

        assertEquals(16, world.particles.size());
        assertEquals(63.05, world.particles.get(0)[1], 1e-9);
    }

    @Test
    void onlySprintingDropsLandingsWhileWalking() {
        TestWorld.<ModeSetting>setting(jumpFx, "Mode").set("Cloud");
        TestWorld.<BooleanSetting>setting(jumpFx, "Only Sprinting").set(true);

        standThenJump();
        land();
        assertEquals(0, world.particles.size());

        world.player.sprinting = true;
        standThenJump();
        land();
        assertEquals(16, world.particles.size());
    }

    @Test
    void serverTeleportClearsCirclesInFlight() {
        standThenJump();
        land();
        world.player.teleported = true;
        jumpFx.tick(world);

        assertEquals(0, drawnVertices());
    }

    @Test
    void theHexagramIsTwoTrianglesOnTheUnitCircle() {
        List<float[]> edges = JumpFx.hexagram();

        assertEquals(6, edges.size());
        for (float[] edge : edges) {
            assertEquals(1, Math.hypot(edge[0], edge[1]), 1e-5);
            assertEquals(1, Math.hypot(edge[2], edge[3]), 1e-5);
            assertEquals(Math.sqrt(3), Math.hypot(edge[2] - edge[0], edge[3] - edge[1]), 1e-5, "a triangle side");
        }
    }

    @Test
    void starOfDavidGrowsAHexagramFlatOnTheGround() {
        standThenJump();
        land();
        for (int tick = 0; tick < 5; tick++) {
            jumpFx.tick(world);
        }

        Mesh.Buffer lines = world.render(jumpFx, 0f).buffer(Mesh.Layer.ADDITIVE);
        assertTrue(lines.vertexCount() > 0, "Star of David is the default mode");
        for (int i = 0; i < lines.vertexCount(); i++) {
            assertTrue(Math.abs(lines.y(i) - 64.012) < 0.2, "y " + lines.y(i) + " lies on the ground");
            assertTrue(Math.hypot(lines.x(i), lines.z(i)) < 1.3, "within the maximum radius and the line width");
        }
    }

    @Test
    void terrainOutlinesTheBlockUnderfootOnFlatGround() {
        List<float[]> edges = JumpFx.TerrainOutline.build(world, 0.5, 64, 0.5, 1f);

        assertEquals(4, edges.size());
        for (float[] edge : edges) {
            assertEquals(0.012f, edge[4], 1e-6f);
            assertEquals(0.5f, edge[5], 1e-6f);
        }
    }

    @Test
    void stairsGetStepLinesAtBothLevels() {
        world.shape(0, 63, 0, new double[] {0, 0, 0, 1, 0.5, 1}, new double[] {0, 0.5, 0.5, 1, 1, 1});

        List<float[]> edges = JumpFx.TerrainOutline.build(world, 0.5, 64, 0.5, 1f);

        boolean lower = false;
        boolean upper = false;
        for (float[] edge : edges) {
            if (edge[1] == 0f && edge[3] == 0f) {
                lower |= Math.abs(edge[4] - (-0.488f)) < 1e-4f;
                upper |= Math.abs(edge[4] - 0.012f) < 1e-4f;
            }
        }
        assertTrue(lower && upper, "step line at the lower and the upper level");
    }

    private void standThenJump() {
        world.step(0, 64, 0, true);
        jumpFx.tick(world);
        jumpFx.tick(world);
        world.player.jumped = true;
        world.step(0, 64.42, 0, false);
        jumpFx.tick(world);
        world.player.jumped = false;
        world.step(0, 65, 0, false);
        jumpFx.tick(world);
    }

    private void land() {
        world.step(0, 64.5, 0, false);
        jumpFx.tick(world);
        world.step(0, 64, 0, true);
        jumpFx.tick(world);
    }

    private int drawnVertices() {
        world.render(jumpFx, 1f);
        return world.vertexCount();
    }
}
