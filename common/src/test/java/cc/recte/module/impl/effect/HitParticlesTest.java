package cc.recte.module.impl.effect;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HitParticlesTest {
    private final TestWorld world = new TestWorld();
    private final HitParticles field = new HitParticles(new Random(1));
    private final HitParticles.Burst burst = new HitParticles.Burst();

    private Mesh render() {
        world.mesh.begin(world.frame);
        field.render(world.frame, world.mesh);
        return world.mesh;
    }

    @Test
    void ringsGrowOutToTheirRadiusEasingOut() {
        burst.style = HitParticles.Style.RING;
        burst.count = 1;
        burst.minLife = burst.maxLife = 1;
        burst.ringRadius = 1;
        burst.ringWidth = 0.1;
        burst.glow = false;
        burst.fade = AlphaCurve.LINEAR;
        field.spawn(0, 64.5, 3, burst);
        for (int i = 0; i < 10; i++) {
            field.tick(world);
        }

        Mesh.Buffer buffer = render().buffer(Mesh.Layer.ADDITIVE);
        double widest = 0;
        for (int i = 0; i < buffer.vertexCount(); i++) {
            double dx = buffer.x(i) - world.frame.originX;
            double dz = buffer.z(i) - world.frame.originZ - 3;
            widest = Math.max(widest, Math.sqrt(dx * dx + dz * dz));
        }
        assertEquals(1 - Math.pow(0.5, 3) + 0.1, widest, 1e-3, "radius at half life plus the outer half width");
    }

    @Test
    void bouncingCrystalsComeToRestOnTheFloor() {
        burst.style = HitParticles.Style.CRYSTAL;
        burst.shape = HitParticles.Shape.BALL;
        burst.bounces = true;
        burst.additive = false;
        burst.glow = false;
        burst.count = 20;
        burst.minLife = burst.maxLife = 4;
        burst.minSize = burst.maxSize = 0.07;
        burst.speed = 1.8;
        burst.gravity = 1.5;
        burst.floorY = 64;
        burst.fade = AlphaCurve.HOLD_FADE;
        burst.sizeCurve = SizeCurve.CONSTANT;
        field.spawn(0, 65, 2, burst);
        for (int i = 0; i < 60; i++) {
            field.tick(world);
        }

        Mesh.Buffer buffer = render().buffer(Mesh.Layer.ALPHA);
        assertTrue(buffer.vertexCount() > 0);
        float lowest = Float.MAX_VALUE;
        for (int i = 0; i < buffer.vertexCount(); i++) {
            lowest = Math.min(lowest, buffer.y(i));
        }
        assertEquals(64, lowest, 0.01, "no crystal sinks into the floor");
    }

    @Test
    void aDelayedLayerStaysHiddenUntilItStarts() {
        burst.style = HitParticles.Style.STAR;
        burst.delay = 0.1;
        burst.count = 5;
        field.spawn(0, 65, 2, burst);
        field.tick(world);
        assertEquals(0, render().buffer(Mesh.Layer.ADDITIVE).vertexCount());

        field.tick(world);
        field.tick(world);
        assertTrue(render().buffer(Mesh.Layer.ADDITIVE).vertexCount() > 0);
    }

    @Test
    void theFieldNeverHoldsMoreThanItsMaximum() {
        burst.count = 400;
        burst.maximum = 1000;
        for (int i = 0; i < 5; i++) {
            field.spawn(0, 65, 2, burst);
        }
        assertEquals(1000, field.size());
    }

    @Test
    void aSettledCrystalSitsOnItsLowestPoint() {
        double size = 0.1;
        assertEquals(0.8 * size, HitParticles.Crystal.lowest(size, 0, 0), 1e-9, "upright, the lower tip touches");
        assertEquals(1.15 * size, HitParticles.Crystal.lowest(size, Math.PI, 0), 1e-9, "upside down, the upper tip");
    }
}
