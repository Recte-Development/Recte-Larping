package cc.recte.module.impl.effect.finisher;

import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.BodyPart;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.Mesh;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TungTungTest {
    private final EffectFrame frame = new EffectFrame();
    private final Mesh mesh = new Mesh();
    private final Finisher.Paint paint = new Finisher.Paint();
    private final Avatar avatar = new Avatar();
    private TungTung finisher;

    @BeforeEach
    void victimFacesEast() {
        avatar.x = 4;
        avatar.y = 70;
        avatar.z = -2;
        avatar.bodyYaw = -90;
        frame.cameraY = 72;
        frame.rightX = 1f;
        frame.upY = 1f;
        paint.mesh = mesh;
        paint.frame = frame;
        paint.fade = 1f;
        finisher = new TungTung(1, avatar, 5L, TungTung.PRIMARY, TungTung.SECONDARY);
    }

    @Test
    void sahurTowersOverTheVictim() {
        float[] bounds = modelBounds(0.6f);

        assertEquals(avatar.y, bounds[0], 0.05);
        assertEquals(TungTung.HEIGHT, bounds[1] - bounds[0], 0.1);
    }

    @Test
    void theBatComesDownOnTheVictimsHead() {
        double nearest = Double.MAX_VALUE;
        drawAt(TungTung.STRIKE);
        Mesh.Buffer model = mesh.buffer(Mesh.Layer.MODEL);
        for (int v = 0; v < model.vertexCount(); v++) {
            double dx = model.x(v) - avatar.x;
            double dy = model.y(v) - (avatar.y + 1.65);
            double dz = model.z(v) - avatar.z;
            nearest = Math.min(nearest, Math.sqrt(dx * dx + dy * dy + dz * dz));
        }

        assertTrue(nearest < 0.25, "the bat stays " + nearest + " blocks from the head");
    }

    @Test
    void heStandsBehindTheVictim() {
        drawAt(0.6f);
        Mesh.Buffer model = mesh.buffer(Mesh.Layer.MODEL);
        double sumX = 0;
        for (int v = 0; v < model.vertexCount(); v++) {
            sumX += model.x(v);
        }

        // Facing east the victim looks toward +X, so behind is -X.
        assertTrue(sumX / model.vertexCount() < avatar.x - 0.5, "his middle is at x " + sumX / model.vertexCount());
    }

    @Test
    void theVictimStandsUntilTheStrikeThenLiesFlat() {
        drawAt(1.2f);
        assertTrue(mesh.part(BodyPart.HEAD.ordinal()).y > avatar.y + 1.4);

        drawAt(2.2f);
        for (int i = 0; i < mesh.partCount(); i++) {
            assertTrue(mesh.part(i).y < avatar.y + 0.6, mesh.part(i).part + " lies on the ground");
        }
    }

    private void drawAt(float t) {
        mesh.begin(frame);
        finisher.draw(paint, t);
    }

    /** The lowest and highest point of the drawn model. */
    private float[] modelBounds(float t) {
        drawAt(t);
        Mesh.Buffer model = mesh.buffer(Mesh.Layer.MODEL);
        assertTrue(model.vertexCount() > 1000);
        float low = Float.MAX_VALUE;
        float high = -Float.MAX_VALUE;
        for (int v = 0; v < model.vertexCount(); v++) {
            low = Math.min(low, model.y(v));
            high = Math.max(high, model.y(v));
        }
        return new float[] {low, high};
    }
}
