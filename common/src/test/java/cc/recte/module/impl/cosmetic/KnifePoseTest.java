package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class KnifePoseTest {
    private static final float[] REST = Knm1.REST;
    private static final float[] UP = {0, 1, 0, 0, 0, 0, 1};
    private static final float SIN_15 = (float) Math.sin(Math.toRadians(15));
    private static final float COS_15 = (float) Math.cos(Math.toRadians(15));
    /** One unit up, turned 30 degrees about y. */
    private static final float[] TURNED = {0.3f, 0, 0, 0, SIN_15, 0, COS_15};

    @Test
    void idleRestsOnTheIdleFrame() {
        float[] idle = {0.1f, 0.2f, 0.3f, 0, 0, (float) Math.sin(Math.PI / 4), (float) Math.cos(Math.PI / 4)};

        assertArrayEquals(new float[] {0.1f, 1.2f, 0.3f},
                point(sampled(new float[][] {idle}, idle, KnifeAnimator.IDLE, 0, 1), 1, 0, 0), 1e-6f);
    }

    @ParameterizedTest(name = "stage {0} at {1}")
    @CsvSource({
            // Mid-clip plays the clip as authored.
            "1, 0.5, 1",
            // The last 8% of the equip clip eases back to the rest pose: halfway through it, halfway there.
            "1, 0.96, 0.5",
            // The first 6% of the attack clip eases in from the rest pose.
            "3, 0.03, 0.5",
            "3, 0.5, 1",
            "3, 1, 0"})
    void equipAndAttackEaseFromAndToTheRestPose(int stage, float progress, float expectedHeight) {
        float[][] track = {UP, UP, UP};

        assertArrayEquals(new float[] {0, expectedHeight, 0}, point(sampled(track, REST, stage, progress, 1), 0, 0, 0),
                1e-5f);
    }

    @Test
    void inspectFadesItsEndsIntoTheRestPose() {
        float[][] track = {UP, UP, UP};

        assertArrayEquals(new float[] {0, 0, 0},
                point(sampled(track, REST, KnifeAnimator.INSPECT, 0, 1), 0, 0, 0), 1e-6f);
        assertArrayEquals(new float[] {0, 1, 0},
                point(sampled(track, REST, KnifeAnimator.INSPECT, 0.5f, 1), 0, 0, 0), 1e-6f);
        assertArrayEquals(new float[] {0, 0, 0},
                point(sampled(track, REST, KnifeAnimator.INSPECT, 1, 1), 0, 0, 0), 1e-6f);
    }

    @Test
    void theLeftArmMirrorsTheClipAcrossTheYzPlane() {
        float[][] track = {TURNED, TURNED};
        float sin30 = 0.5f;
        float cos30 = (float) Math.cos(Math.toRadians(30));

        assertArrayEquals(new float[] {0.3f + sin30, 0, cos30},
                point(sampled(track, TURNED, KnifeAnimator.EQUIP, 0.5f, 1), 0, 0, 1), 1e-5f);
        assertArrayEquals(new float[] {-0.3f - sin30, 0, cos30},
                point(sampled(track, TURNED, KnifeAnimator.EQUIP, 0.5f, -1), 0, 0, 1), 1e-5f);
    }

    @Test
    void palmTurnsTheForearmToSeventyDegreesFromTheBladeUnlessTheKnifeIsAKarambit() throws IOException {
        KnifeMesh knife = KnifeMesh.parse(Knm1.file(Knm1.header(3, 0.6f, "body", "blade")));
        float lean = 0.1f;

        assertEquals(Math.toRadians(70), forearmAngle(knife, KnifeModel.BAYONET, lean), 1e-4);
        assertEquals(lean, forearmAngle(knife, KnifeModel.KARAMBIT, lean), 1e-4);
    }

    @Test
    void gripDepthMovesThePalmAlongTheBladeScaledWithTheKnife() throws IOException {
        KnifeMesh knife = KnifeMesh.parse(Knm1.file(Knm1.header(3, 0.6f, "body", "blade")));
        Quaternion palm = KnifePose.palmRotation(knife, KnifeModel.STILETTO);

        float[] grip = KnifePose.gripOffset(knife, KnifeModel.STILETTO, palm, 1.2f);
        float[] alongBlade = new float[3];
        new Quaternion().set(palm).transform(grip[0], grip[1], grip[2], alongBlade);

        assertArrayEquals(new float[] {0, -0.07f * 0.6f * 1.2f, 0}, alongBlade, 1e-6f);
    }

    @ParameterizedTest(name = "slim {0}, {1}")
    @CsvSource({
            "false, BAYONET, 0.421485, -0.585169",
            "false, LUXURY_WATCH, 0.424604, -0.616262",
            "true, STILETTO, 0.390391, -0.588288",
            "true, LEDGER_NANO_S, 0.393511, -0.619382"})
    void movesThePalmOfVanillasArmModelToTheHandOrigin(boolean slim, KnifeModel model, float x, float y) {
        KnifeView view = new KnifeView();
        view.slimArms = slim;
        view.side = -1;

        float[] palm = point(KnifeHands.palm(new Affine(), model, view), 0, 0, 0);

        assertArrayEquals(new float[] {-x * 0.72f, y * 0.72f, 0}, palm, 1e-5f);
    }

    /** The angle between the knife's up axis and the forearm as the palm rotation leaves it, for identity rests. */
    private static double forearmAngle(KnifeMesh knife, KnifeModel model, float lean) {
        float[] forearm = new float[3];
        KnifePose.palmRotation(knife, model).transform(-(float) Math.sin(lean), (float) Math.cos(lean), 0, forearm);
        return Math.acos(forearm[1]);
    }

    private static Affine sampled(float[][] track, float[] rest, int stage, float progress, int side) {
        Affine out = new Affine();
        KnifePose.sample(out, track, rest, stage, progress, side);
        return out;
    }

    static float[] point(Affine transform, float x, float y, float z) {
        float[] out = new float[3];
        transform.transform(x, y, z, out, 0);
        return out;
    }
}
