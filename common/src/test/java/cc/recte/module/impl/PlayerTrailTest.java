package cc.recte.module.impl;

import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.TestWorld;
import cc.recte.module.impl.effect.TrackedEntity;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ModeSetting;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerTrailTest {
    private final TestWorld world = new TestWorld();
    private final PlayerTrail trail = new PlayerTrail();

    @BeforeEach
    void noParticles() {
        TestWorld.<BooleanSetting>setting(trail, "Trail Particles").set(false);
        Avatar self = new Avatar();
        world.avatars.put(world.player.entityId, self);
    }

    @Test
    void ribbonTrailsBehindAWalkingPlayer() {
        walk(10, 0.2);
        Mesh.Buffer ribbon = world.render(trail, 0.5f).buffer(Mesh.Layer.ALPHA);

        assertTrue(ribbon.vertexCount() > 0, "the ribbon is drawn");
        for (int i = 0; i < ribbon.vertexCount(); i++) {
            assertTrue(ribbon.x(i) <= 2.1 && ribbon.x(i) >= -0.6, "x " + ribbon.x(i) + " lies on the path walked");
        }
    }

    /** Moves a nearby entity three blocks out along +Z, a fifth of a block a tick, as a version would report it. */
    private void moveOther(boolean living, boolean projectile) {
        for (int i = 1; i <= 10; i++) {
            world.nearby.clear();
            world.nearby.add(new TrackedEntity(9, living, projectile, 0, 64, 3 + 0.2 * i, 0, 64, 3 + 0.2 * (i - 1),
                    0.6f, 1.8f));
            trail.tick(world);
        }
    }

    @Test
    void nearbyLivingEntitiesTrailOnlyWithEntitiesOn() {
        TestWorld.<BooleanSetting>setting(trail, "Player").set(false);
        moveOther(true, false);
        assertEquals(0, world.render(trail, 0.5f).buffer(Mesh.Layer.ALPHA).vertexCount(), "Entities is off by default");

        PlayerTrail fresh = new PlayerTrail();
        TestWorld.<BooleanSetting>setting(fresh, "Trail Particles").set(false);
        TestWorld.<BooleanSetting>setting(fresh, "Player").set(false);
        TestWorld.<BooleanSetting>setting(fresh, "Entities").set(true);
        for (int i = 1; i <= 10; i++) {
            world.nearby.clear();
            world.nearby.add(new TrackedEntity(9, true, false, 0, 64, 3 + 0.2 * i, 0, 64, 3 + 0.2 * (i - 1), 0.6f, 1.8f));
            fresh.tick(world);
        }
        Mesh.Buffer ribbon = world.render(fresh, 0.5f).buffer(Mesh.Layer.ALPHA);
        assertTrue(ribbon.vertexCount() > 0);
        for (int i = 0; i < ribbon.vertexCount(); i++) {
            assertTrue(ribbon.z(i) >= 2.5 && ribbon.z(i) <= 5.5, "z " + ribbon.z(i) + " follows the entity");
        }
    }

    @Test
    void projectilesLeaveAThinRibbon() {
        TestWorld.<BooleanSetting>setting(trail, "Player").set(false);
        moveOther(false, true);

        Mesh.Buffer ribbon = world.render(trail, 0.5f).buffer(Mesh.Layer.ALPHA);
        assertTrue(ribbon.vertexCount() > 0, "Projectiles is on by default");
        for (int i = 0; i < ribbon.vertexCount(); i++) {
            assertTrue(Math.abs(ribbon.y(i) - 64.15) < 0.2, "the ribbon runs 0.15 above the projectile's position");
        }
    }

    @Test
    void everyRibbonStyleDraws() {
        for (String style : new String[] {"Ribbon", "Glow", "Comet", "Helix", "Stardust"}) {
            PlayerTrail fresh = new PlayerTrail();
            TestWorld.<BooleanSetting>setting(fresh, "Trail Particles").set(false);
            TestWorld.<ModeSetting>setting(fresh, "Style").set(style);
            for (int i = 1; i <= 10; i++) {
                world.step(0.2 * i, 64, 0, true);
                fresh.tick(world);
            }
            world.render(fresh, 0.5f);
            assertTrue(world.vertexCount() > 0, style + " is drawn");
            world.step(0, 64, 0, true);
        }
    }

    @Test
    void trailFadesAwayWhileStandingStill() {
        walk(10, 0.2);
        for (int i = 0; i < 40; i++) {
            trail.tick(world);
        }

        world.render(trail, 0f);
        assertEquals(0, world.vertexCount());
    }

    @Test
    void ghostEchoFreezesYourPoseAsYouMove() {
        TestWorld.<ModeSetting>setting(trail, "Style").set("Ghost Echo");
        walk(30, 0.1);

        Mesh mesh = world.render(trail, 0f);
        assertTrue(mesh.partCount() >= 6, "at least one ghost of six parts");
        assertEquals(0, mesh.partCount() % 6);
    }

    @Test
    void ghostsKeepTheirDistanceFromTheGroundAndFeet() {
        TestWorld.<ModeSetting>setting(trail, "Style").set("Ghost Echo");
        walk(30, 0.1);

        Mesh mesh = world.render(trail, 0f);
        Mesh.PartDraw head = mesh.part(0);
        Mesh.PartDraw leg = mesh.part(4);
        assertEquals(64 + 1.64, head.y, 0.05, "head box center above the feet");
        assertTrue(leg.y < head.y, "legs below the head");
    }

    private void walk(int ticks, double step) {
        double x = world.player.x;
        for (int i = 0; i < ticks; i++) {
            x += step;
            world.step(x, 64, 0, true);
            trail.tick(world);
        }
    }
}
