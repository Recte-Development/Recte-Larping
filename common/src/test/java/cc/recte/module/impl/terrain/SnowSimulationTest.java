package cc.recte.module.impl.terrain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SnowSimulationTest {
    private static final SnowSimulation.RoofProbe GROUND = (x, z) -> new SnowSimulation.Roof(60, 1);

    @Test
    void densityScalesTheFlakeBudget() {
        SnowSimulation snow = new SnowSimulation();
        snow.tick(0, 64, 0, 24, 0.5, 0.3, 3200, GROUND);

        assertEquals(1600, snow.flakeCount());
    }

    @Test
    void flakesShowOnlyOverProbedColumns() {
        SnowSimulation snow = new SnowSimulation();
        snow.tick(0, 64, 0, 24, 1, 0, 800, (x, z) -> SnowSimulation.Roof.UNAVAILABLE);
        snow.prepareFrame(0, 64, 0, 1f);
        assertEquals(0, snow.visibleCount());

        SnowSimulation lit = new SnowSimulation();
        for (int i = 0; i < 20; i++) {
            lit.tick(0, 64, 0, 24, 1, 0, 800, GROUND);
        }
        lit.prepareFrame(0, 64, 0, 1f);
        assertTrue(lit.visibleCount() > 100, "visible " + lit.visibleCount());
    }

    @Test
    void visibleFlakesStayAboveTheRoofAndInsideTheRadius() {
        SnowSimulation snow = new SnowSimulation();
        for (int i = 0; i < 200; i++) {
            snow.tick(0, 64, 0, 24, 1, 1, 800, GROUND);
        }
        snow.prepareFrame(0, 64, 0, 0.5f);
        for (int i = 0; i < snow.visibleCount(); i++) {
            assertTrue(snow.y(i) > 60.16, "flake at " + snow.y(i));
            double dx = snow.x(i);
            double dz = snow.z(i);
            assertTrue(dx * dx + dz * dz <= 24.0 * 24.0 + 1, "flake " + i + " outside the radius");
            assertTrue((snow.argb(i) >>> 24) <= 210);
        }
    }

    @Test
    void darkRoofsShadeTheirFlakes() {
        SnowSimulation snow = new SnowSimulation();
        for (int i = 0; i < 20; i++) {
            snow.tick(0, 64, 0, 24, 1, 0, 800, (x, z) -> new SnowSimulation.Roof(60, 0));
        }
        snow.prepareFrame(0, 64, 0, 1f);

        assertTrue(snow.visibleCount() > 0);
        assertEquals((int) (232 * 0.22), snow.argb(0) >> 16 & 0xFF);
    }

    @Test
    void jumpingFurtherThanTheRadiusRestartsTheField() {
        SnowSimulation snow = new SnowSimulation();
        snow.tick(0, 64, 0, 24, 1, 0, 800, GROUND);
        snow.tick(500, 64, 0, 24, 1, 0, 800, GROUND);
        snow.prepareFrame(500, 64, 0, 1f);

        for (int i = 0; i < snow.visibleCount(); i++) {
            assertTrue(Math.abs(snow.x(i) - 500) < 30);
        }
    }
}
