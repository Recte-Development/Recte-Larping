package cc.recte.module.impl.effect.finisher;

import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.Mesh;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SakuraTest {
    /** At 6 s only the seal's petals are left in the alpha layer, the seal is fully grown and not yet leaving. */
    private static final float SEAL_SETTLED = 6f;

    @Test
    void theSealIsAYinYangOfLightAndDarkPetals() {
        Avatar avatar = new Avatar();
        avatar.x = 10;
        avatar.y = 64;
        avatar.z = -3;
        EffectFrame frame = new EffectFrame();
        frame.cameraY = 70;
        frame.rightX = 1f;
        frame.upY = 1f;
        Mesh mesh = new Mesh();
        mesh.begin(frame);
        Finisher.Paint paint = new Finisher.Paint();
        paint.mesh = mesh;
        paint.frame = frame;
        paint.fade = 1f;

        new Sakura(1, avatar, 99L, Sakura.PRIMARY, Sakura.SECONDARY).draw(paint, SEAL_SETTLED);

        // The seal has turned by 0.3 rad from the body's yaw, 0 here, and is 2.9 blocks across its radius.
        double turn = 0.3 * (SEAL_SETTLED - 5f);
        List<double[]> light = new ArrayList<double[]>();
        List<double[]> dark = new ArrayList<double[]>();
        Mesh.Buffer petals = mesh.buffer(Mesh.Layer.ALPHA);
        for (int v = 0; v < petals.vertexCount(); v += 4) {
            double x = 0;
            double z = 0;
            for (int corner = 0; corner < 4; corner++) {
                x += (petals.x(v + corner) - avatar.x) / 4;
                z += (petals.z(v + corner) - avatar.z) / 4;
            }
            double[] seal = {(x * Math.cos(turn) + z * Math.sin(turn)) / 2.9,
                    (-x * Math.sin(turn) + z * Math.cos(turn)) / 2.9};
            int red = petals.color(v) >> 16 & 0xFF;
            if (red < 0x60) {
                dark.add(seal);
            } else if ((petals.color(v) & 0xFF00) >> 8 > 0xF0) {
                light.add(seal);
            }
        }

        assertTrue(dark.size() > 150 && light.size() > 150, "light " + light.size() + ", dark " + dark.size());
        assertTrue(meanAcross(light) > 0.2, "light petals lean to one side: " + meanAcross(light));
        assertTrue(meanAcross(dark) < -0.2, "dark petals lean to the other: " + meanAcross(dark));
        assertTrue(anyNear(dark, 0, -0.5), "the light lobe holds a dark dot");
        assertTrue(anyNear(light, 0, 0.5), "the dark lobe holds a light dot");
    }

    private static double meanAcross(List<double[]> points) {
        double sum = 0;
        for (double[] point : points) {
            sum += point[0];
        }
        return sum / points.size();
    }

    private static boolean anyNear(List<double[]> points, double x, double y) {
        for (double[] point : points) {
            if (Math.hypot(point[0] - x, point[1] - y) < 0.1) {
                return true;
            }
        }
        return false;
    }
}
