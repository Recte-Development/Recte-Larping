package cc.recte.module.impl;

import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.TestWorld;
import cc.recte.module.impl.world2.EnderPearls;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static cc.recte.module.impl.SettingValues.set;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PearlParticlesTest {
    /** A core sprite and its halo, four vertices each. */
    private static final int VERTICES_PER_PARTICLE = 8;

    private final TestWorld world = new TestWorld();
    private final List<EnderPearls.Pearl> pearls = new ArrayList<EnderPearls.Pearl>();
    private final PearlParticles trail = new PearlParticles(out -> out.addAll(pearls));

    @Test
    void aPearlShedsFromItsSecondTickInView() {
        pearls.add(pearl(new Object(), 7, 0, 70, 5));

        trail.tick(world);
        assertEquals(0, drawn(0f));
        trail.tick(world);
        assertEquals(10, drawn(0f));
        trail.tick(world);
        assertEquals(20, drawn(0f));
    }

    @Test
    void spawnRateSetsTheParticlesPerTick() {
        set(trail, "Spawn Rate", 3.0);
        pearls.add(pearl(new Object(), 7, 0, 70, 5));

        trail.tick(world);
        trail.tick(world);

        assertEquals(3, drawn(0f));
    }

    @Test
    void pearlsMoreThan128BlocksAwayShedNothing() {
        pearls.add(pearl(new Object(), 1, 0, 64, 128.5));
        pearls.add(pearl(new Object(), 2, 0, 64, -127.5));

        trail.tick(world);
        trail.tick(world);

        assertEquals(10, drawn(0f));
    }

    @Test
    void atMost32PearlsShed() {
        for (int i = 0; i < 40; i++) {
            pearls.add(pearl(new Object(), i, i, 64, 0));
        }

        trail.tick(world);
        trail.tick(world);

        assertEquals(32 * 10, drawn(0f));
    }

    @Test
    void aPearlBackInViewAsANewEntityWaitsATick() {
        pearls.add(pearl(new Object(), 3, 0, 70, 0));
        trail.tick(world);
        trail.tick(world);

        pearls.set(0, pearl(new Object(), 3, 0, 70, 0));
        trail.tick(world);
        assertEquals(10, drawn(0f));
        trail.tick(world);
        assertEquals(20, drawn(0f));
    }

    @Test
    void particlesLastTheirLifetime() {
        // The slowest fade keeps old particles and their halos visible enough to count.
        set(trail, "Fade Speed", 0.3);
        pearls.add(pearl(new Object(), 3, 0, 70, 0));
        trail.tick(world);
        trail.tick(world);
        pearls.clear();

        // Shed on tick 2; Lifetime 0.5 s is ten ticks.
        for (int tick = 3; tick <= 11; tick++) {
            trail.tick(world);
        }
        assertEquals(10, drawn(0f));
        trail.tick(world);
        assertEquals(0, drawn(0f));
    }

    @Test
    void neverKeepsMoreThan4096Particles() {
        set(trail, "Lifetime", 3.0);
        for (int i = 0; i < 32; i++) {
            pearls.add(pearl(new Object(), i, i, 64, 0));
        }

        for (int tick = 0; tick < 20; tick++) {
            trail.tick(world);
        }

        assertEquals(4096, drawn(0f));
    }

    @Test
    void teleportingStartsTheTrailsOver() {
        pearls.add(pearl(new Object(), 3, 0, 70, 0));
        trail.tick(world);
        trail.tick(world);

        world.step(0, 64, 20, true);
        trail.tick(world);

        assertEquals(0, drawn(0f));
    }

    @Test
    void disablingClearsTheTrails() {
        trail.setEnabled(true);
        pearls.add(pearl(new Object(), 3, 0, 70, 0));
        trail.tick(world);
        trail.tick(world);

        trail.setEnabled(false);

        assertEquals(0, drawn(0f));
    }

    @Test
    void particlesSinkUnderGravity() {
        set(trail, "Spread", 0.01);
        set(trail, "Gravity", 0.03);
        pearls.add(pearl(new Object(), 3, 0, 70, 0));
        trail.tick(world);
        trail.tick(world);
        pearls.clear();
        for (int tick = 0; tick < 4; tick++) {
            trail.tick(world);
        }

        Mesh.Buffer sprites = world.render(trail, 1f).buffer(Mesh.Layer.ADDITIVE);
        assertEquals(10 * VERTICES_PER_PARTICLE, sprites.vertexCount());
        for (int i = 0; i < sprites.vertexCount(); i += 4) {
            double y = (sprites.y(i) + sprites.y(i + 2)) / 2;
            // Five steps of falling with drag sink a particle about 0.27 blocks; spread lifts it at most 0.0125.
            assertTrue(y < 70 - 0.25, "particle at height " + y);
        }
    }

    @Test
    void particlesStartNearlyWhiteThenFadeToTheirColor() {
        set(trail, "Spawn Rate", 1.0);
        pearls.add(pearl(new Object(), 3, 0, 70, 0));
        trail.tick(world);
        trail.tick(world);
        pearls.clear();

        Mesh.Buffer sprites = world.render(trail, 0f).buffer(Mesh.Layer.ADDITIVE);
        assertEquals(0xFF95C3FF, sprites.color(0));
        assertEquals(0x4C95C3FF, sprites.color(4), "the halo");

        for (int tick = 3; tick <= 11; tick++) {
            trail.tick(world);
        }
        // Nine tenths through its life: the plain color at (1 - 0.9)^2 of full opacity.
        sprites = world.render(trail, 0f).buffer(Mesh.Layer.ADDITIVE);
        assertEquals(0x0278B3FF, sprites.color(0));
    }

    @Test
    void widthVariesBySeedAndShrinksWithAge() {
        float narrowest = 1;
        float widest = 0;
        for (int seed = 0; seed < 1000; seed++) {
            float young = PearlParticles.width(0.3f, 0f, seed);
            assertTrue(young >= 0.74f * 0.3f - 1e-6f && young <= 0.3f + 1e-6f, "width " + young);
            assertEquals(young * 0.45f, PearlParticles.width(0.3f, 1f, seed), 1e-6f);
            narrowest = Math.min(narrowest, young);
            widest = Math.max(widest, young);
        }
        assertTrue(narrowest < 0.23f && widest > 0.29f, narrowest + " to " + widest);
    }

    private int drawn(float partialTicks) {
        return world.render(trail, partialTicks).buffer(Mesh.Layer.ADDITIVE).vertexCount() / VERTICES_PER_PARTICLE;
    }

    private static EnderPearls.Pearl pearl(Object entity, int id, double x, double y, double z) {
        return new EnderPearls.Pearl(entity, id, x, y, z);
    }
}
