package cc.recte.module.impl.effect.finisher;

import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.Sprite;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RugPullTest {
    private final EffectFrame frame = new EffectFrame();
    private final Mesh mesh = new Mesh();
    private final Finisher.Paint paint = new Finisher.Paint();
    private final Avatar avatar = new Avatar();
    private RugPull finisher;

    @BeforeEach
    void viewerStandsSouthEastOfTheVictim() {
        avatar.x = 0;
        avatar.y = 64;
        avatar.z = 0;
        avatar.bodyYaw = 120;
        frame.cameraX = 4;
        frame.cameraY = 65.6;
        frame.cameraZ = 4;
        frame.rightX = 0.7071f;
        frame.rightZ = -0.7071f;
        frame.upY = 1f;
        paint.mesh = mesh;
        paint.frame = frame;
        paint.fade = 1f;
        finisher = new RugPull(1, avatar, 21L, RugPull.PRIMARY, RugPull.SECONDARY);
    }

    @Test
    void theBalancePumpsToAThousandThenCrashesToMinusSixtySevenThousand() {
        assertEquals(0, RugPull.balance(0.5f, 0.6));
        assertEquals(1000, RugPull.balance(2.5f, 3.3));
        assertEquals(-67000, RugPull.balance(3.3f, 0));
        assertEquals("$1,000", RugPull.money(1000));
        assertEquals("-$67,000", RugPull.money(-67000));
    }

    @Test
    void everyLabelIsInTheGlyphSheet() {
        StringBuilder labels = new StringBuilder("$0 $500 $1K -6,800% YOU JUST GOT RUG PULLED LOSER.");
        for (long dollars = -67000; dollars <= 1000; dollars += 997) {
            labels.append(RugPull.money(dollars));
        }
        for (int i = 0; i < labels.length(); i++) {
            assertTrue(Glyphs.has(labels.charAt(i)), "missing '" + labels.charAt(i) + "'");
        }
    }

    @Test
    void theHeadlineFallsFromTheSkyAndSettlesInFrontOfTheChart() {
        drawUpTo(2.8f);
        assertTrue(highestGlyph() > avatar.y + 4.5, "the first letters start high: " + highestGlyph());

        drawUpTo(4.5f);
        assertTrue(highestGlyph() < avatar.y + 4.3, "every letter has landed: " + highestGlyph());
        assertTrue(glyphsNear(avatar.y + 2.75) > 10, "the headline floats at its height");
    }

    @Test
    void theBoardFacesTheViewer() {
        drawUpTo(4.5f);
        Mesh.Buffer text = mesh.buffer(Mesh.Layer.ALPHA);
        int checked = 0;
        for (int v = 0; v < text.vertexCount(); v += 4) {
            if (!isGlyph(text, v)) {
                continue;
            }
            double ax = text.x(v + 1) - text.x(v);
            double az = text.z(v + 1) - text.z(v);
            // The text runs across the line of sight, here from the south-west to the north-east.
            assertEquals(0, (ax * 4 + az * 4) / Math.hypot(ax, az) / Math.hypot(4, 4), 0.01);
            checked++;
        }
        assertTrue(checked > 20);
    }

    @Test
    void theVictimSinksThroughTheFloorAfterTheCrash() {
        drawUpTo(3.3f);

        assertEquals(6, mesh.partCount());
        for (int i = 0; i < mesh.partCount(); i++) {
            assertTrue(mesh.part(i).y < avatar.y, mesh.part(i).part + " is below the floor");
        }
    }

    /** Draws every frame up to age {@code t}, as the board turns toward the viewer from frame to frame. */
    private void drawUpTo(float t) {
        for (float age = 0f; age <= t; age += 0.05f) {
            mesh.begin(frame);
            finisher.draw(paint, age);
        }
        mesh.begin(frame);
        finisher.draw(paint, t);
    }

    private double highestGlyph() {
        Mesh.Buffer text = mesh.buffer(Mesh.Layer.ALPHA);
        double highest = -Double.MAX_VALUE;
        for (int v = 0; v < text.vertexCount(); v += 4) {
            if (isGlyph(text, v)) {
                highest = Math.max(highest, (text.y(v) + text.y(v + 2)) / 2);
            }
        }
        return highest;
    }

    private int glyphsNear(double height) {
        Mesh.Buffer text = mesh.buffer(Mesh.Layer.ALPHA);
        int count = 0;
        for (int v = 0; v < text.vertexCount(); v += 4) {
            if (isGlyph(text, v) && Math.abs((text.y(v) + text.y(v + 2)) / 2 - height) < 0.25) {
                count++;
            }
        }
        return count;
    }

    private static boolean isGlyph(Mesh.Buffer buffer, int v) {
        float u = buffer.u(v);
        float w = buffer.v(v);
        return u >= Sprite.GLYPHS.u0 && u <= Sprite.GLYPHS.u1 && w >= Sprite.GLYPHS.v0 && w <= Sprite.GLYPHS.v1;
    }
}
