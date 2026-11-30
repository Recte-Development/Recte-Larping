package cc.recte.module.impl.anim;

import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.Arrays;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmoteAnimationTest {
    private static final float DEGREE = (float) (Math.PI / 180);

    /** An emote of the given moves, ending at tick 20 unless the header says otherwise. */
    private static EmoteAnimation emote(String header, String... moves) {
        String json = "{\"version\":3,\"emote\":{" + (header.isEmpty() ? "\"endTick\":20" : header)
                + ",\"moves\":[" + String.join(",", moves) + "]}}";
        return EmoteAnimation.parse(new StringReader(json));
    }

    private static String move(int tick, String part, String axis, double value) {
        return "{\"tick\":" + tick + ",\"easing\":\"LINEAR\",\"" + part + "\":{\"" + axis + "\":" + value + "}}";
    }

    private static float value(EmoteAnimation emote, int tick, float fraction, int part, int axis) {
        float[] out = new float[EmoteAnimation.TRACKS];
        emote.sample(tick, fraction, out);
        return out[part * EmoteAnimation.AXES + axis];
    }

    @Test
    void bundledFlossLoadsAndLoopsEvery42Ticks() {
        EmoteAnimation floss = EmoteCatalog.byName("Floss").animation();

        assertNotNull(floss);
        assertEquals(new TreeSet<String>(), floss.ignored());
        assertFalse(floss.isFinished(10_000));
        assertEquals(-0.2f, value(floss, 0, 0, EmoteAnimation.WHOLE_BODY, ModelPose.X), 1e-6f);
        assertEquals(12f, value(floss, 0, 0, ModelPose.RIGHT_LEG, ModelPose.Y), 1e-6f);
        float[] first = new float[EmoteAnimation.TRACKS];
        float[] lap = new float[EmoteAnimation.TRACKS];
        floss.sample(3, 0.5f, first);
        floss.sample(45, 0.5f, lap);
        assertEquals(Arrays.toString(first), Arrays.toString(lap));
    }

    @Test
    void interpolatesBetweenKeyframesInDegreesByDefault() {
        EmoteAnimation emote = emote("", move(0, "head", "pitch", 0), move(10, "head", "pitch", 10));

        assertEquals(5 * DEGREE, value(emote, 5, 0, ModelPose.HEAD, ModelPose.X_ROT), 1e-6f);
        assertEquals(5.5f * DEGREE, value(emote, 5, 0.5f, ModelPose.HEAD, ModelPose.X_ROT), 1e-6f);
        assertEquals(10 * DEGREE, value(emote, 15, 0, ModelPose.HEAD, ModelPose.X_ROT), 1e-6f);
    }

    @Test
    void readsRadiansWhenDegreesIsOff() {
        EmoteAnimation emote = emote("\"endTick\":20,\"degrees\":false", move(0, "rightArm", "roll", 1.5));

        assertEquals(1.5f, value(emote, 0, 0, ModelPose.RIGHT_ARM, ModelPose.Z_ROT), 1e-6f);
    }

    @Test
    void axesTheEmoteNeverMovesStayNaN() {
        EmoteAnimation emote = emote("", move(0, "head", "pitch", 10));

        assertTrue(Float.isNaN(value(emote, 0, 0, ModelPose.HEAD, ModelPose.Y_ROT)));
        assertTrue(Float.isNaN(value(emote, 0, 0, ModelPose.LEFT_LEG, ModelPose.X)));
    }

    @Test
    void tracksStartFromTheDefaultPoseBeforeTheirFirstKeyframe() {
        EmoteAnimation emote = emote("", move(10, "rightArm", "x", -3), move(10, "leftLeg", "pitch", 20));

        assertEquals(-5f, value(emote, 0, 0, ModelPose.RIGHT_ARM, ModelPose.X), 1e-6f);
        assertEquals(-4f, value(emote, 5, 0, ModelPose.RIGHT_ARM, ModelPose.X), 1e-6f);
        assertEquals(10 * DEGREE, value(emote, 5, 0, ModelPose.LEFT_LEG, ModelPose.X_ROT), 1e-6f);
    }

    @Test
    void loopReplaysFromItsReturnTickAndBlendsAcrossTheSeam() {
        EmoteAnimation emote = emote("\"endTick\":6,\"isLoop\":true,\"returnTick\":2,\"degrees\":false",
                move(0, "head", "yaw", 9), move(2, "head", "yaw", 0), move(6, "head", "yaw", 4));

        assertEquals(2f, value(emote, 6, 0.5f, ModelPose.HEAD, ModelPose.Y_ROT), 1e-6f);
        assertEquals(0f, value(emote, 7, 0, ModelPose.HEAD, ModelPose.Y_ROT), 1e-6f);
        assertEquals(2f, value(emote, 11, 0.5f, ModelPose.HEAD, ModelPose.Y_ROT), 1e-6f);
        assertFalse(emote.isFinished(1000));
    }

    @Test
    void endsAtTheStopTickOrTheEndTick() {
        assertTrue(emote("\"endTick\":20").isFinished(20));
        assertFalse(emote("\"endTick\":20").isFinished(19));
        assertFalse(emote("\"endTick\":20,\"stopTick\":25").isFinished(24));
        assertTrue(emote("\"endTick\":20,\"stopTick\":25").isFinished(25));
    }

    @Test
    void aSecondKeyframeOnTheSameTickMakesTheTrackJump() {
        EmoteAnimation emote = emote("\"endTick\":20,\"degrees\":false", move(0, "head", "roll", 0),
                move(10, "head", "roll", 1), move(10, "head", "roll", 3), move(20, "head", "roll", 3));

        assertEquals(0.5f, value(emote, 5, 0, ModelPose.HEAD, ModelPose.Z_ROT), 1e-6f);
        assertEquals(3f, value(emote, 10, 0, ModelPose.HEAD, ModelPose.Z_ROT), 1e-6f);
    }

    @Test
    void constantEasingHoldsUntilTheNextKeyframe() {
        EmoteAnimation emote = emote("\"endTick\":20,\"degrees\":false",
                "{\"tick\":0,\"easing\":\"CONSTANT\",\"head\":{\"yaw\":1}}", move(10, "head", "yaw", 2));

        assertEquals(1f, value(emote, 9, 0.9f, ModelPose.HEAD, ModelPose.Y_ROT), 1e-6f);
        assertEquals(2f, value(emote, 10, 0, ModelPose.HEAD, ModelPose.Y_ROT), 1e-6f);
    }

    @Test
    void turnsAddWholeCirclesToTheAngleLeavingAKeyframe() {
        EmoteAnimation emote = emote("\"endTick\":20,\"degrees\":false",
                "{\"tick\":0,\"turn\":1,\"body\":{\"yaw\":0}}", move(10, "body", "yaw", 0));

        assertEquals((float) Math.PI, value(emote, 5, 0, EmoteAnimation.WHOLE_BODY, ModelPose.Y_ROT), 1e-5f);
    }

    @Test
    void torsoMovesTheBodyPartFromVersion3AndTheWholeBodyBefore() {
        String move = move(0, "torso", "x", 1);
        EmoteAnimation version3 = emote("", move);
        EmoteAnimation version2 = EmoteAnimation.parse(new StringReader(
                "{\"version\":2,\"emote\":{\"endTick\":20,\"moves\":[" + move + "]}}"));

        assertEquals(1f, value(version3, 0, 0, ModelPose.BODY, ModelPose.X), 1e-6f);
        assertTrue(Float.isNaN(value(version3, 0, 0, EmoteAnimation.WHOLE_BODY, ModelPose.X)));
        assertEquals(1f, value(version2, 0, 0, EmoteAnimation.WHOLE_BODY, ModelPose.X), 1e-6f);
    }

    @Test
    void listsWhatItDoesNotPlay() {
        EmoteAnimation emote = emote("", move(0, "tail", "x", 1), move(0, "head", "bend", 1),
                move(0, "rightArm", "scale", 1), move(0, "tool", "hold", 1),
                "{\"tick\":0,\"easing\":\"INOUTSINE\",\"rightArm\":{\"bend\":1}}");

        assertEquals(new TreeSet<String>(Arrays.asList(
                "easing INOUTSINE", "head.bend", "rightArm.scale", "tail", "tool.hold")), emote.ignored());
        assertEquals(DEGREE, value(emote, 0, 0, ModelPose.RIGHT_ARM, EmoteAnimation.BEND), 1e-6f);
    }

    @Test
    void propChannelsConvertAnglesAndSpreadButKeepPositionsScaleAndHold() {
        EmoteAnimation emote = emote("", move(0, "prop", "x", 2), move(0, "prop", "pitch", 90),
                move(0, "prop", "spread", 90), move(0, "prop", "scale", 0.5), move(0, "prop", "hold", 1),
                move(0, "tool", "yaw", 45));

        assertEquals(new TreeSet<String>(), emote.ignored());
        assertEquals(2f, value(emote, 0, 0, EmoteAnimation.PROP, ModelPose.X), 1e-6f);
        assertEquals(90 * DEGREE, value(emote, 0, 0, EmoteAnimation.PROP, ModelPose.X_ROT), 1e-6f);
        assertEquals(90 * DEGREE, value(emote, 0, 0, EmoteAnimation.PROP, EmoteAnimation.SPREAD), 1e-6f);
        assertEquals(0.5f, value(emote, 0, 0, EmoteAnimation.PROP, EmoteAnimation.SCALE), 1e-6f);
        assertEquals(1f, value(emote, 0, 0, EmoteAnimation.PROP, EmoteAnimation.HOLD), 1e-6f);
        assertEquals(45 * DEGREE, value(emote, 0, 0, EmoteAnimation.TOOL, ModelPose.Y_ROT), 1e-6f);
    }

    @Test
    void scaleStartsAtFullSizeBeforeItsFirstKeyframe() {
        EmoteAnimation emote = emote("", move(10, "prop", "scale", 0));

        assertEquals(1f, value(emote, 0, 0, EmoteAnimation.PROP, EmoteAnimation.SCALE), 1e-6f);
        assertEquals(0.5f, value(emote, 5, 0, EmoteAnimation.PROP, EmoteAnimation.SCALE), 1e-6f);
    }

    @Test
    void loopProgressRunsFromTheReturnTickAndIsNegativeBeforeIt() {
        EmoteAnimation spray = emote("\"endTick\":51,\"isLoop\":true,\"returnTick\":20");

        assertEquals(-0.625f, spray.loopProgress(0, 0f), 1e-6f);
        assertEquals(0f, spray.loopProgress(20, 0f), 1e-6f);
        assertEquals(31.5f / 32, spray.loopProgress(51, 0.5f), 1e-6f);
        assertEquals(0f, spray.loopProgress(52, 0f), 1e-6f);
        assertEquals(0f, emote("\"endTick\":64").loopProgress(30, 0.5f), 0f);
    }

    @Test
    void everyBundledEmoteLoadsWithNothingLeftOut() throws Exception {
        for (EmoteCatalog.Emote emote : EmoteCatalog.emotes()) {
            if (!emote.isImported()) {
                EmoteAnimation animation = emote.animation();
                assertNotNull(animation, emote.name());
                assertEquals(new TreeSet<String>(), animation.ignored(), emote.name());
            }
        }
        for (String hit : new String[]{"yart_hit", "vape_hit"}) {
            EmoteAnimation animation = EmoteCatalog.bundled(hit);
            assertEquals(new TreeSet<String>(), animation.ignored(), hit);
            assertTrue(animation.isFinished(65), hit);
            assertFalse(animation.isFinished(64), hit);
        }
    }

    @Test
    void rejectsFilesThatAreNotEmotecraftEmotes() {
        assertThrows(IllegalArgumentException.class, () -> EmoteAnimation.parse(new StringReader("{\"name\":\"x\"}")));
        assertThrows(IllegalArgumentException.class, () -> EmoteAnimation.parse(
                new StringReader("{\"version\":4,\"emote\":{\"endTick\":20,\"moves\":[]}}")));
        assertThrows(IllegalArgumentException.class, () -> emote("\"endTick\":0"));
        assertThrows(IllegalArgumentException.class, () -> emote("\"endTick\":20,\"isLoop\":true,\"returnTick\":21"));
    }

    @Test
    void sampleBlendsTowardTheEmoteAndKeepsWhatItLeavesAlone() {
        EmoteAnimation emote = emote("\"endTick\":20,\"degrees\":false", move(0, "head", "pitch", 1),
                move(0, "leftLeg", "bend", 0.5), move(0, "body", "z", 0.25));
        EmoteSample sample = new EmoteSample();
        emote.sample(0, 0, sample.values);
        ModelPose pose = new ModelPose();
        pose.read(ModelPose.HEAD, 0, 0, 0, 0.2f, 0.7f, 0);
        float[] bends = {9, 9, 9, 9};

        sample.applyTo(pose, 0.5f);

        assertEquals(0.6f, pose.get(ModelPose.HEAD, ModelPose.X_ROT), 1e-6f);
        assertEquals(0.7f, pose.get(ModelPose.HEAD, ModelPose.Y_ROT), 1e-6f);
        assertTrue(sample.bends(0.5f, bends));
        assertEquals(Arrays.toString(new float[] {0, 0, 0, 0.25f}), Arrays.toString(bends));
        assertEquals(0.125f, sample.wholeBody(ModelPose.Z, 0.5f), 1e-6f);
        assertEquals(0f, sample.wholeBody(ModelPose.Y_ROT, 0.5f), 0f);
    }

    @Test
    void sampleWithoutBendsSaysSo() {
        EmoteSample sample = new EmoteSample();
        emote("", move(0, "head", "pitch", 1)).sample(0, 0, sample.values);

        assertFalse(sample.bends(1f, new float[4]));
    }
}
