package cc.recte.module.impl.chams;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlameEmitterTest {
    private static final float[] IDENTITY = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1};

    private final FlameEmitter emitter = new FlameEmitter(new Random(7));

    @Test
    void spawnsDensityParticlesPerSecond() {
        FlameEmitter.Style style = style(100, 5);
        run(style, 0, 1, 0.05);

        assertEquals(100, emitter.particleCount());
    }

    @Test
    void particlesLiveAboutTheirLifetime() {
        FlameEmitter.Style style = style(100, 0.2f);
        run(style, 0, 3, 0.05);

        // Lifetimes vary by 20 % either way, so at most 0.24 s of particles stay alive.
        assertTrue(emitter.particleCount() <= 25, emitter.particleCount() + " particles");
        assertTrue(emitter.particleCount() >= 15, emitter.particleCount() + " particles");
    }

    @Test
    void neverKeepsMoreThanTheCap() {
        run(style(300, 10), 0, 4, 0.05);

        assertEquals(FlameEmitter.MAX_PARTICLES, emitter.particleCount());
    }

    @Test
    void aPauseInUpdatesDropsTheFlames() {
        FlameEmitter.Style style = style(100, 5);
        run(style, 0, 1, 0.05);

        emitter.update(1.3, 0, 0, 0, 0, 0, true, style);

        assertEquals(0, emitter.particleCount());
    }

    @Test
    void drawsOneViewFacingSquarePerParticle() {
        FlameEmitter.Style style = style(20, 5);
        run(style, 0, 0.5, 0.05);
        SpriteBuffer quads = new SpriteBuffer();

        emitter.draw(IDENTITY, style, quads);

        assertEquals(emitter.particleCount() * 4, quads.vertexCount());
        float[] v = quads.vertices();
        for (int quad = 0; quad < quads.vertexCount(); quad += 4) {
            float z = v[quad * 5 + 2];
            float side = (float) Math.hypot(v[(quad + 1) * 5] - v[quad * 5], v[(quad + 1) * 5 + 1] - v[quad * 5 + 1]);
            for (int corner = 1; corner < 4; corner++) {
                assertEquals(z, v[(quad + corner) * 5 + 2], 1e-6f, "the quad lies in one view plane");
            }
            // Sizes are 0.25 times 0.7..1.3, shrunk by up to 40 % along the hand.
            assertTrue(side > 0.25f * 0.7f * 0.6f - 1e-4f && side < 0.25f * 1.3f + 1e-4f, "side " + side);
        }
    }

    @Test
    void fadesParticlesOutOverTheirLife() {
        FlameEmitter.Style style = style(100, 1);
        run(style, 0, 0.5, 0.05);
        SpriteBuffer quads = new SpriteBuffer();

        emitter.draw(IDENTITY, style, quads);

        int oldest = quads.color(0) >>> 24;
        int newest = quads.color(quads.vertexCount() - 1) >>> 24;
        assertTrue(oldest < newest, "older particles are fainter: " + oldest + " vs " + newest);
    }

    private void run(FlameEmitter.Style style, double from, double to, double step) {
        for (double time = from; time <= to + 1e-9; time += step) {
            emitter.update(time, 0, 0, 0, 0, 0, true, style);
        }
    }

    private static FlameEmitter.Style style(float density, float lifetime) {
        return new FlameEmitter.Style(0.25f, density, lifetime, 0.5f, 0.3f, 0.5f, 0xFFFF5014, 0xFFFFC800, "Static");
    }
}
