package cc.recte.module.impl.effect.finisher;

import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.BodyPart;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.Mesh;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarOfDavidTest {
    private final EffectFrame frame = new EffectFrame();
    private final Mesh mesh = new Mesh();
    private final Finisher.Paint paint = new Finisher.Paint();
    private final Avatar avatar = new Avatar();

    @BeforeEach
    void victimStandsAheadOfAViewerLookingNorth() {
        avatar.x = 1;
        avatar.y = 64;
        avatar.z = -5;
        avatar.bodyYaw = 40;
        frame.cameraY = 65.62;
        frame.rightX = 1f;
        frame.upY = 1f;
        mesh.begin(frame);
        paint.mesh = mesh;
        paint.frame = frame;
        paint.fade = 1f;
    }

    @Test
    void partsBecomeTheEdgesOfAHexagramFacingTheViewer() {
        new StarOfDavid(1, avatar, 7L, StarOfDavid.PRIMARY, StarOfDavid.SECONDARY).draw(paint, 2.5f);

        assertEquals(6, mesh.partCount());
        double[] center = new double[3];
        for (int i = 0; i < 6; i++) {
            Mesh.PartDraw draw = mesh.part(i);
            center[0] += draw.x / 6.0;
            center[1] += draw.y / 6.0;
            center[2] += draw.z / 6.0;
        }
        assertEquals(1, center[0], 1e-3);
        assertEquals(64 + 2.75, center[1], 0.05);
        assertEquals(-5, center[2], 1e-3);
        double[] normal = unit(frame.cameraX - center[0], frame.cameraY - center[1], frame.cameraZ - center[2]);
        for (int i = 0; i < 6; i++) {
            Mesh.PartDraw draw = mesh.part(i);
            double[] radial = {draw.x - center[0], draw.y - center[1], draw.z - center[2]};
            // An equilateral triangle's edge midpoint is half the corner radius from its center.
            assertEquals(0.51, Math.sqrt(dot(radial, radial)), 0.005, draw.part + " sits mid-edge");
            double[] along = axis(draw, 0, boxHeight(draw.part), 0);
            assertEquals(1.02 * Math.sqrt(3), Math.sqrt(dot(along, along)), 0.005, draw.part + " spans its edge");
            assertEquals(0, dot(unit(along), normal), 1e-3, draw.part + " lies in the facing plane");
            assertEquals(0, dot(unit(along), unit(radial)), 1e-3, draw.part + " runs across its radius");
            double[] depth = unit(axis(draw, 0, 0, 1));
            assertEquals(1, Math.abs(dot(depth, normal)), 1e-3, draw.part + " shows its face to the viewer");
        }
        // The head, body and right arm make the upward triangle, whose bottom edge is the body.
        assertTrue(mesh.part(BodyPart.BODY.ordinal()).y < center[1] - 0.45);
        assertTrue(mesh.part(BodyPart.LEFT_LEG.ordinal()).y > center[1] + 0.45);
    }

    @Test
    void theBodyRisesWholeBeforeItAssembles() {
        new StarOfDavid(1, avatar, 7L, StarOfDavid.PRIMARY, StarOfDavid.SECONDARY).draw(paint, 0.5f);

        Mesh.PartDraw head = mesh.part(BodyPart.HEAD.ordinal());
        Mesh.PartDraw leg = mesh.part(BodyPart.LEFT_LEG.ordinal());
        assertTrue(head.y - leg.y > 1.2, "the head stays above the legs");
        assertEquals(1f, head.stretchY, 0.01f);
        assertTrue(leg.y > 64.5, "the body has left the ground: " + leg.y);
    }

    private static float boxHeight(BodyPart part) {
        return part == BodyPart.HEAD ? 0.5f : 0.75f;
    }

    /** A model-space vector in world space, by the transform {@link Mesh.PartDraw} documents. */
    private static double[] axis(Mesh.PartDraw draw, double x, double y, double z) {
        double scale = 0.9375 * draw.scale;
        double[] v = {-scale * draw.stretchX * x, -scale * draw.stretchY * y, scale * draw.stretchZ * z};
        v = rotateZ(v, draw.rotZ);
        v = rotateY(v, draw.rotY);
        v = rotateX(v, draw.rotX);
        return rotateY(v, Math.PI - draw.yaw);
    }

    private static double[] rotateX(double[] v, double a) {
        return new double[] {v[0], v[1] * Math.cos(a) - v[2] * Math.sin(a), v[1] * Math.sin(a) + v[2] * Math.cos(a)};
    }

    private static double[] rotateY(double[] v, double a) {
        return new double[] {v[0] * Math.cos(a) + v[2] * Math.sin(a), v[1], -v[0] * Math.sin(a) + v[2] * Math.cos(a)};
    }

    private static double[] rotateZ(double[] v, double a) {
        return new double[] {v[0] * Math.cos(a) - v[1] * Math.sin(a), v[0] * Math.sin(a) + v[1] * Math.cos(a), v[2]};
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static double[] unit(double x, double y, double z) {
        double length = Math.sqrt(x * x + y * y + z * z);
        return new double[] {x / length, y / length, z / length};
    }

    private static double[] unit(double[] v) {
        return unit(v[0], v[1], v[2]);
    }
}
