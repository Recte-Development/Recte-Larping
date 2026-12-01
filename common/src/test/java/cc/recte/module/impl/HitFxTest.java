package cc.recte.module.impl;

import cc.recte.module.impl.effect.HitEvent;
import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.Sprite;
import cc.recte.module.impl.effect.TestWorld;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ModeSetting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HitFxTest {
    private final TestWorld world = new TestWorld();
    private final HitFx hitFx = new HitFx();

    /** A player-sized mob two blocks in front of the player, who faces +Z. */
    private static HitEvent mobAhead() {
        return new HitEvent(7, false, -0.3, 64, 1.7, 0.3, 65.8, 2.3);
    }

    private void hit() {
        world.hits.add(mobAhead());
        hitFx.tick(world);
        world.hits.clear();
    }

    @Test
    void theEyeRayEntersTheTargetThroughTheFaceItLooksAt() {
        double[] entry = HitFx.clip(mobAhead(), 0, 65.62, 0, 0, 0, 64);
        assertArrayEquals(new double[] {0, 65.62, 1.7}, entry, 1e-9);
        assertNull(HitFx.clip(mobAhead(), 0, 65, 2, 0, 0, 64), "a ray starting inside enters no face");
        assertNull(HitFx.clip(mobAhead(), 0, 65.62, 0, 0, 0, -64), "a ray looking away misses");
    }

    @Test
    void aHitRingsTheGroundUnderTheTarget() {
        hit();
        hitFx.tick(world);

        Mesh.Buffer additive = world.render(hitFx, 0f).buffer(Mesh.Layer.ADDITIVE);
        boolean flatOnTheGround = false;
        for (int i = 0; i + 3 < additive.vertexCount(); i += 4) {
            boolean flat = true;
            for (int k = 0; k < 4; k++) {
                flat &= Math.abs(additive.y(i + k) - 64.035) < 1e-4;
            }
            flatOnTheGround |= flat;
        }
        assertTrue(flatOnTheGround, "a ring lies 0.035 above the floor");
    }

    @Test
    void cashThrowsBillsPrintedFromTheCashArt() {
        TestWorld.<ModeSetting>setting(hitFx, "Preset").set("Cash");
        hit();
        hitFx.tick(world);

        Mesh.Buffer blended = world.render(hitFx, 0f).buffer(Mesh.Layer.ALPHA);
        int printed = 0;
        for (int i = 0; i < blended.vertexCount(); i++) {
            float u = blended.u(i);
            float v = blended.v(i);
            if (u >= Sprite.CASH.u0 && u <= Sprite.CASH.u1 && v >= Sprite.CASH.v0 && v <= Sprite.CASH.v1) {
                printed++;
            }
        }
        assertTrue(printed > 0, "bill faces sample the bill art");
    }

    @Test
    void withParticlesOffOnlyTheRingIsDrawn() {
        TestWorld.<BooleanSetting>setting(hitFx, "Particles").set(false);
        hit();
        hitFx.tick(world);

        Mesh mesh = world.render(hitFx, 0f);
        assertEquals(0, mesh.buffer(Mesh.Layer.ALPHA).vertexCount());
        assertEquals(4 * 4 * 64 * 2, mesh.buffer(Mesh.Layer.ADDITIVE).vertexCount(),
                "one ring of four bands of 64 segments, and its glow");
    }

    @Test
    void theScreenImpactLightsTheViewForAQuarterSecond() {
        TestWorld.<BooleanSetting>setting(hitFx, "Screen Impact").set(true);
        hit();

        Mesh.Buffer view = world.render(hitFx, 0f).buffer(Mesh.Layer.ADDITIVE_THROUGH_WALLS);
        assertEquals(16 * 9 * 4, view.vertexCount());
        int edge = view.color(0);
        assertTrue((edge & 0xFF) > 0, "light added at the edge");
        for (int i = 0; i < 5; i++) {
            hitFx.tick(world);
        }
        assertEquals(0, world.render(hitFx, 0f).buffer(Mesh.Layer.ADDITIVE_THROUGH_WALLS).vertexCount());
    }

    @Test
    void bloomBloomsOnYouWhenYouAreHurt() {
        TestWorld.<ModeSetting>setting(hitFx, "Preset").set("Bloom");
        TestWorld.<BooleanSetting>setting(hitFx, "Hit Rings").set(false);
        world.player.hurtTime = 10;
        hitFx.tick(world);
        world.player.hurtTime = 9;
        hitFx.tick(world);

        assertTrue(world.render(hitFx, 0f).buffer(Mesh.Layer.ADDITIVE).vertexCount() > 0);
    }

    @Test
    void everyPresetAndAccentShapeDraws() {
        for (String preset : new String[] {"Clean", "Energy", "Spark", "Petal", "Heavy", "Cash", "Bloom"}) {
            for (String type : new String[] {"Spark", "Glow", "Circle", "Star", "Triangle", "Streak", "Textured"}) {
                HitFx fx = new HitFx();
                TestWorld.<ModeSetting>setting(fx, "Preset").set(preset);
                TestWorld.<ModeSetting>setting(fx, "Particle Type").set(type);
                world.hits.add(mobAhead());
                fx.tick(world);
                world.hits.clear();
                fx.tick(world);
                fx.tick(world);
                assertTrue(world.render(fx, 0.5f).buffer(Mesh.Layer.ADDITIVE).vertexCount() > 0, preset + " " + type);
            }
        }
    }
}
