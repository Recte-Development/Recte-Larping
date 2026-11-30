package cc.recte.module.impl;

import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.TestWorld;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CelestialWeatherTest {
    private final TestWorld world = new TestWorld();
    private final CelestialWeather weather = new CelestialWeather();

    @Test
    void everyStyleFillsTheSkyAroundTheCamera() {
        for (String style : new String[] {"Meteor Shower", "Stardust", "Astral Rain", "Glowing Snow"}) {
            CelestialWeather fresh = new CelestialWeather();
            TestWorld.<ModeSetting>setting(fresh, "Style").set(style);
            TestWorld.<NumberSetting>setting(fresh, "Density").set(4.0);
            for (int i = 0; i < 60; i++) {
                fresh.tick(world);
            }
            world.render(fresh, 0.5f);
            assertTrue(world.vertexCount() > 0, style + " draws");
        }
    }

    @Test
    void fadesInRatherThanStartingAtFullStrength() {
        TestWorld.<ModeSetting>setting(weather, "Style").set("Astral Rain");
        weather.tick(world);

        world.render(weather, 0f);
        assertEquals(0, world.vertexCount(), "nothing is emitted while the fade is still zero");
    }

    @Test
    void shelteredCamerasFadeTheWeatherOut() {
        TestWorld.<ModeSetting>setting(weather, "Style").set("Astral Rain");
        world.surfaceY = 200;
        for (int i = 0; i < 60; i++) {
            weather.tick(world);
        }

        world.render(weather, 0f);
        assertEquals(0, world.vertexCount());
    }

    @Test
    void raindropsStrikeTheGroundAndRingIt() {
        TestWorld.<ModeSetting>setting(weather, "Style").set("Astral Rain");
        TestWorld.<NumberSetting>setting(weather, "Density").set(4.0);
        TestWorld.<NumberSetting>setting(weather, "Radius").set(8.0);
        boolean ringed = false;
        for (int i = 0; i < 200 && !ringed; i++) {
            weather.tick(world);
            ringed = world.render(weather, 0f).buffer(Mesh.Layer.ADDITIVE).vertexCount() > 0 && hasFlatRing();
        }

        assertTrue(ringed, "an impact ring lay flat on the ground");
    }

    private boolean hasFlatRing() {
        Mesh.Buffer buffer = world.mesh.buffer(Mesh.Layer.ADDITIVE);
        for (int i = 0; i + 3 < buffer.vertexCount(); i += 4) {
            boolean flat = true;
            for (int k = 0; k < 4; k++) {
                flat &= Math.abs(buffer.y(i + k) - 64.012) < 1e-3;
            }
            if (flat) {
                return true;
            }
        }
        return false;
    }
}
