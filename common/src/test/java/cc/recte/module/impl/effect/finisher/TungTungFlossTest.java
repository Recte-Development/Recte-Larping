package cc.recte.module.impl.effect.finisher;

import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.Mesh;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TungTungFlossTest {
    /** One dance cycle starts here, 2.16 s in plus a whole cycle, so the dance has fully begun. */
    private static final float CYCLE_START = 2.16f + 1.12f;

    private final EffectFrame frame = new EffectFrame();
    private final Mesh mesh = new Mesh();
    private final Finisher.Paint paint = new Finisher.Paint();
    private final Avatar avatar = new Avatar();
    private TungTungFloss finisher;

    @BeforeEach
    void victimFacesSouth() {
        avatar.x = -6;
        avatar.y = 64;
        avatar.z = 3;
        frame.cameraY = 66;
        frame.rightX = 1f;
        frame.upY = 1f;
        paint.mesh = mesh;
        paint.frame = frame;
        paint.fade = 1f;
        finisher = new TungTungFloss(1, avatar, 11L, TungTungFloss.PRIMARY, TungTungFloss.SECONDARY);
    }

    @Test
    void heCrouchesBehindTheVictim() {
        double[] middle = middle(0.6f);

        // Facing south the victim looks toward +Z.
        assertTrue(middle[2] < avatar.z - 1, "his middle is at z " + middle[2]);
        assertTrue(mesh.part(0).y < avatar.y + 0.6, "the victim has fallen");
    }

    @Test
    void heLandsOnTheFallenVictimsBack() {
        double[] middle = middle(TungTungFloss.LAND + 0.4f);

        assertEquals(avatar.z + 0.84, middle[2], 0.4);
        assertEquals(avatar.y + 0.42, lowest(), 0.12);
    }

    @Test
    void theArmsSwingToOneSideThenTheOther() {
        float[] first = lateralExtent(CYCLE_START + 0.12f * 1.12f);
        float[] second = lateralExtent(CYCLE_START + 0.62f * 1.12f);

        // Facing south his left is +X: the arms reach out past his left shoulder, then past his right.
        assertTrue(first[1] - second[1] > 0.1, "reach to his left: " + first[1] + " then " + second[1]);
        assertTrue(first[0] - second[0] > 0.1, "reach to his right: " + first[0] + " then " + second[0]);
    }

    private void drawAt(float t) {
        mesh.begin(frame);
        finisher.draw(paint, t);
    }

    private double[] middle(float t) {
        drawAt(t);
        Mesh.Buffer model = mesh.buffer(Mesh.Layer.MODEL);
        assertTrue(model.vertexCount() > 1000);
        double[] sum = new double[3];
        for (int v = 0; v < model.vertexCount(); v++) {
            sum[0] += model.x(v) / model.vertexCount();
            sum[1] += model.y(v) / model.vertexCount();
            sum[2] += model.z(v) / model.vertexCount();
        }
        return sum;
    }

    private float lowest() {
        Mesh.Buffer model = mesh.buffer(Mesh.Layer.MODEL);
        float low = Float.MAX_VALUE;
        for (int v = 0; v < model.vertexCount(); v++) {
            low = Math.min(low, model.y(v));
        }
        return low;
    }

    /** The model's least and greatest x. */
    private float[] lateralExtent(float t) {
        drawAt(t);
        Mesh.Buffer model = mesh.buffer(Mesh.Layer.MODEL);
        float low = Float.MAX_VALUE;
        float high = -Float.MAX_VALUE;
        for (int v = 0; v < model.vertexCount(); v++) {
            low = Math.min(low, model.x(v));
            high = Math.max(high, model.x(v));
        }
        return new float[] {low, high};
    }
}
