package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LuminousWingsTest {
    private static final int PINK = 0xFFFF3296;
    private static final int BLUE = 0xFF3296FF;

    @Test
    void passesEmitTheReferenceQuadCountsForBothWings() {
        LuminousWings.Frame frame = LuminousWings.pose(standing(), 1, PINK, BLUE, 0, false);

        // Per wing: 26 panels, 10 bones, 3 ridges and 2 joints; a 16-segment outline; glow is 20 soft lines of 3.
        assertEquals(2 * 41 * 4, emit(frame, LuminousWings.Pass.SURFACE).size());
        assertEquals(2 * 16 * 4, emit(frame, LuminousWings.Pass.HALO).size());
        assertEquals(2 * 16 * 4, emit(frame, LuminousWings.Pass.DETAIL).size());
        assertEquals(2 * 20 * 3 * 4, emit(frame, LuminousWings.Pass.GLOW).size());
    }

    @Test
    void theLeftWingMirrorsTheRightAcrossTheSpine() {
        WingMotion motion = standing();
        motion.update(32, true, 0.6f, false, 0, false, 0, 64, 0, 0, 0, false);
        List<Vertex> surface = emit(LuminousWings.pose(motion, 1.2f, PINK, BLUE, 3, true), LuminousWings.Pass.SURFACE);

        int panelVertices = 26 * 4;
        for (int i = 0; i < panelVertices; i++) {
            Vertex left = surface.get(i);
            Vertex right = surface.get(surface.size() / 2 + i);
            assertEquals(-right.x, left.x, 1e-5f);
            assertEquals(right.y, left.y, 1e-5f);
            assertEquals(right.z, left.z, 1e-5f);
            assertEquals(right.argb, left.argb);
        }
    }

    @Test
    void theRootSitsOnTheUpperBack() {
        List<Vertex> surface = emit(LuminousWings.pose(standing(), 1, PINK, BLUE, 0, false), LuminousWings.Pass.SURFACE);

        // The root panel comes after the 24 fan and strip panels; its first vertex is the wing root, just under
        // the neck pivot and behind the torso's back face (0.125).
        Vertex root = surface.get(24 * 4);
        assertEquals(0.096f, root.x, 1e-3f);
        assertEquals(0.029f, root.y, 1e-3f);
        assertEquals(0.197f, root.z, 1e-3f);
    }

    @Test
    void additiveColorsFadeWithTheChosenColorsAlpha() {
        LuminousWings.Frame invisible = LuminousWings.pose(standing(), 1, 0x00FF3296, 0x003296FF, 0, false);

        assertFalse(invisible.glows());
        for (Vertex vertex : emit(invisible, LuminousWings.Pass.HALO)) {
            assertEquals(0, vertex.argb >>> 24);
        }
        assertTrue(LuminousWings.pose(standing(), 1, PINK, BLUE, 0, false).glows());
    }

    private static WingMotion standing() {
        WingMotion motion = new WingMotion();
        motion.update(20, false, 0, false, 0, false, 0, 64, 0, 0, 0, false);
        return motion;
    }

    /** With the camera behind the player, on the spine's plane. */
    private static List<Vertex> emit(LuminousWings.Frame frame, LuminousWings.Pass pass) {
        List<Vertex> vertices = new ArrayList<Vertex>();
        frame.emit(pass, (x, y, z, u, v, argb) -> vertices.add(new Vertex(x, y, z, argb)), 0, -1, 4);
        return vertices;
    }

    private static final class Vertex {
        final float x;
        final float y;
        final float z;
        final int argb;

        Vertex(float x, float y, float z, int argb) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.argb = argb;
        }
    }
}
