package cc.recte.module.impl.effect;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ParticlePoolTest {
    private final EffectFrame frame = new EffectFrame();
    private final Mesh mesh = new Mesh();
    private final ParticlePool pool = new ParticlePool(4);

    @BeforeEach
    void lookDownNegativeZ() {
        frame.rightX = 1f;
        frame.upY = 1f;
        frame.cameraZ = 10;
    }

    @Test
    void movesByItsVelocityEachTickAndInterpolatesBetweenTicks() {
        Particle particle = pool.spawn();
        particle.vx = 2f;
        particle.life = 10f;
        particle.start(0, 0, 0);

        pool.tick(1f);

        assertEquals(0.0, centerX(0f), 1e-6);
        assertEquals(0.05, centerX(0.5f), 1e-6);
        assertEquals(0.1, centerX(1f), 1e-6);
    }

    @Test
    void motionScaleSlowsMovementButNotAging() {
        Particle particle = pool.spawn();
        particle.vx = 2f;
        particle.life = 0.1f;
        particle.start(0, 0, 0);

        pool.tick(0f);
        assertEquals(0.0, centerX(1f), 1e-6);
        pool.tick(0f);

        assertEquals(0, pool.size());
    }

    @Test
    void gravityAndDragShapeTheVelocity() {
        Particle particle = pool.spawn();
        particle.gravity = 10f;
        particle.drag = 1f;
        particle.life = 10f;
        particle.start(0, 0, 0);

        pool.tick(1f);

        assertEquals(-0.5f * (float) Math.exp(-0.05), particle.vy, 1e-6f);
        assertEquals(particle.vy * 0.05, particle.y, 1e-6);
    }

    @Test
    void wobbleSwingsAroundThePath() {
        Particle particle = pool.spawn();
        particle.life = 10f;
        particle.wobblePhase = (float) (Math.PI / 2);
        particle.wobbleUp = 1.5f;
        particle.start(0, 0, 0);

        assertEquals(1.5, particle.y, 1e-6);
    }

    @Test
    void removesParticlesAtTheEndOfTheirLifeAndKeepsTheRest() {
        Particle shortLived = pool.spawn();
        shortLived.life = 0.05f;
        shortLived.start(0, 0, 0);
        Particle longLived = pool.spawn();
        longLived.life = 1f;
        longLived.start(5, 0, 0);

        pool.tick(1f);

        assertEquals(1, pool.size());
        assertEquals(5.0, centerX(0f), 1e-6);
    }

    @Test
    void fullPoolRefusesNewParticles() {
        for (int i = 0; i < 4; i++) {
            pool.spawn().start(0, 0, 0);
        }

        assertNull(pool.spawn());
    }

    private double centerX(float partialTicks) {
        frame.partialTicks = partialTicks;
        mesh.begin(frame);
        pool.render(frame, mesh, 100f);
        Mesh.Buffer buffer = mesh.buffer(Mesh.Layer.ADDITIVE);
        return (buffer.x(0) + buffer.x(1) + buffer.x(2) + buffer.x(3)) / 4.0;
    }
}
