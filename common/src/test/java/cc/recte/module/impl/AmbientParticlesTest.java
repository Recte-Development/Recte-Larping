package cc.recte.module.impl;

import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.TestWorld;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AmbientParticlesTest {
    private final TestWorld world = new TestWorld();
    private final AmbientParticles ambient = new AmbientParticles();

    @BeforeEach
    void drawOnlyTheShapes() {
        TestWorld.<BooleanSetting>setting(ambient, "Bloom").set(false);
    }

    @Test
    void firstTickFillsTheRegionAroundTheCamera() {
        TestWorld.<ModeSetting>setting(ambient, "Style").set("Sparkles");
        TestWorld.<NumberSetting>setting(ambient, "Vertical Travel").set(0.0);
        TestWorld.<NumberSetting>setting(ambient, "Sideways Travel").set(0.0);

        ambient.tick(world);
        // A tick into their lives: at age 0 they are still transparent and sizeless.
        Mesh.Buffer sprites = world.render(ambient, 1f).buffer(Mesh.Layer.ADDITIVE);

        // 8 sparkles a tick at 160 per second, plus a fill of Density x Lifetime x 0.825.
        assertEquals((8 + 660) * 4, sprites.vertexCount());
        for (int i = 0; i < sprites.vertexCount(); i += 4) {
            double x = (sprites.x(i) + sprites.x(i + 2)) / 2;
            double y = (sprites.y(i) + sprites.y(i + 2)) / 2 - world.frame.cameraY;
            double z = (sprites.z(i) + sprites.z(i + 2)) / 2;
            double horizontal = Math.sqrt(x * x + z * z);
            assertTrue(horizontal >= 2.4 - 1e-3 && horizontal <= 12 + 1e-3, "horizontal distance " + horizontal);
            assertTrue(Math.abs(y) <= 5 + 1e-3, "height " + y);
        }
    }

    @Test
    void cometsStyleDrawsOnlyCometHeads() {
        TestWorld.<ModeSetting>setting(ambient, "Style").set("Comets");

        ambient.tick(world);
        Mesh.Buffer sprites = world.render(ambient, 0f).buffer(Mesh.Layer.ADDITIVE);

        // A head glow and a core for each of the 12 comets; tails need two positions.
        assertEquals(12 * 2 * 4, sprites.vertexCount());
    }

    @Test
    void cometsGrowTailsAsTheyFly() {
        TestWorld.<ModeSetting>setting(ambient, "Style").set("Comets");
        TestWorld.<NumberSetting>setting(ambient, "Comet Count").set(1.0);

        for (int i = 0; i < 10; i++) {
            ambient.tick(world);
        }
        Mesh.Buffer additive = world.render(ambient, 0.5f).buffer(Mesh.Layer.ADDITIVE);

        // Three head glows still alive, one core, and three layers of tail.
        assertTrue(additive.vertexCount() > (3 + 1) * 4, "tail quads were drawn");
    }

    @Test
    void disablingClearsEverything() {
        ambient.setEnabled(true);
        ambient.tick(world);
        ambient.setEnabled(false);

        assertEquals(0, world.render(ambient, 0f).buffer(Mesh.Layer.ADDITIVE).vertexCount());
    }
}
