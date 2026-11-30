package cc.recte.module.impl;

import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.TestWorld;
import cc.recte.setting.NumberSetting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LineGlyphsTest {
    private final TestWorld world = new TestWorld();
    private final LineGlyphs glyphs = new LineGlyphs();

    @Test
    void glyphsGrowAlongTheGridInFrontOfThePlayer() {
        for (int i = 0; i < 20; i++) {
            glyphs.tick(world);
        }
        Mesh.Buffer lines = world.render(glyphs, 0.5f).buffer(Mesh.Layer.ADDITIVE_THROUGH_WALLS);

        assertTrue(lines.vertexCount() > 0, "glyphs are drawn through walls");
        for (int i = 0; i < lines.vertexCount(); i++) {
            // The player faces +Z (yaw 0); glyphs start 6 to 23 blocks out and take at most 24 blocks of steps.
            double distance = Math.sqrt(lines.x(i) * lines.x(i) + lines.z(i) * lines.z(i));
            assertTrue(distance < 48, "vertex " + i + " is " + distance + " blocks away");
        }
    }

    @Test
    void neverKeepsMoreGlyphsThanTheCount() {
        TestWorld.<NumberSetting>setting(glyphs, "Count").set(10.0);
        for (int i = 0; i < 40; i++) {
            glyphs.tick(world);
        }
        Mesh.Buffer lines = world.render(glyphs, 0f).buffer(Mesh.Layer.ADDITIVE_THROUGH_WALLS);

        // Each glyph has at most 12 steps, each drawn as three strips.
        assertTrue(lines.vertexCount() <= 10 * 12 * 3 * 4);
    }

    @Test
    void teleportingAwayStartsOver() {
        glyphs.tick(world);
        world.step(500, 64, 500, true);
        glyphs.tick(world);
        Mesh.Buffer lines = world.render(glyphs, 0f).buffer(Mesh.Layer.ADDITIVE_THROUGH_WALLS);

        for (int i = 0; i < lines.vertexCount(); i++) {
            assertTrue(Math.abs(lines.x(i) - 500) < 48, "only glyphs around the new spot remain");
        }
    }

    @Test
    void disablingClearsTheGlyphs() {
        glyphs.setEnabled(true);
        glyphs.tick(world);
        glyphs.tick(world);
        glyphs.setEnabled(false);

        assertEquals(0, world.render(glyphs, 1f).buffer(Mesh.Layer.ADDITIVE_THROUGH_WALLS).vertexCount());
    }
}
