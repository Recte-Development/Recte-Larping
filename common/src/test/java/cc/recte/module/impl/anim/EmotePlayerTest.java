package cc.recte.module.impl.anim;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmotePlayerTest {
    private static final EmoteCatalog.Emote FLOSS = EmoteCatalog.byName("Floss");
    private static final EmoteCatalog.Emote MAYBACH_BOUNCE = EmoteCatalog.byName("Maybach Bounce");

    private final FakeEmoteHost host = new FakeEmoteHost();
    private final EmotePlayer player = new EmotePlayer();

    private void play(boolean thirdPerson) {
        assertTrue(player.play(FLOSS, FLOSS.animation(), host, thirdPerson, () -> 0.3));
    }

    private void tick(int times) {
        for (int i = 0; i < times; i++) {
            player.tick(host);
        }
    }

    @Test
    void blendsInOverThreeTicksAndOutOverFour() {
        play(false);
        assertEquals(0f, player.weight(0f), 0f);
        tick(1);
        assertTrue(player.weight(0.5f) > 0f && player.weight(0.5f) < 1f);
        tick(2);
        assertEquals(1f, player.weight(0f), 0f);

        player.stop("test", host);
        assertFalse(player.isPlaying());
        assertTrue(player.isEmoting());
        assertEquals(1f, player.weight(0f), 0f);
        tick(3);
        assertTrue(player.weight(0f) > 0f);
        tick(1);
        assertFalse(player.isEmoting());
        assertEquals(0f, player.weight(0f), 0f);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"movement", "jump", "sneak", "swinging", "usingItem", "riding", "fallFlying", "swimming",
            "sleeping", "flying"})
    void inputAndPoseChangesStopTheEmote(String change) {
        play(false);
        tick(5);
        assertTrue(player.isPlaying());

        changes().get(change).accept(host);
        tick(1);

        assertFalse(player.isPlaying());
    }

    private static Map<String, Consumer<FakeEmoteHost>> changes() {
        Map<String, Consumer<FakeEmoteHost>> changes = new HashMap<String, Consumer<FakeEmoteHost>>();
        changes.put("movement", h -> h.movement = true);
        changes.put("jump", h -> h.jump = true);
        changes.put("sneak", h -> h.sneak = true);
        changes.put("swinging", h -> h.swinging = true);
        changes.put("usingItem", h -> h.usingItem = true);
        changes.put("riding", h -> h.riding = true);
        changes.put("fallFlying", h -> h.fallFlying = true);
        changes.put("swimming", h -> h.swimming = true);
        changes.put("sleeping", h -> h.sleeping = true);
        changes.put("flying", h -> h.flying = true);
        return changes;
    }

    @Test
    void takingDamageStopsItButAFadingHurtFlashDoesNot() {
        host.hurtTime = 6;
        play(false);
        for (int hurtTime = 5; hurtTime >= 0; hurtTime--) {
            host.hurtTime = hurtTime;
            tick(1);
        }
        assertTrue(player.isPlaying());

        host.hurtTime = 10;
        tick(1);

        assertFalse(player.isPlaying());
    }

    @Test
    void endsAtOnceWhenThePlayerOrWorldGoes() {
        play(false);
        tick(5);

        host.world = new Object();
        tick(1);

        assertFalse(player.isEmoting());
    }

    @Test
    void switchesFromFirstToThirdPersonAndBack() {
        play(true);
        assertEquals(EmoteHost.THIRD_PERSON_BACK, host.camera);

        tick(4);
        host.movement = true;
        tick(1);

        assertEquals(EmoteHost.FIRST_PERSON, host.camera);
    }

    @Test
    void keepsAViewPickedDuringTheEmote() {
        play(true);
        host.camera = EmoteHost.THIRD_PERSON_FRONT;

        player.end("test", host);

        assertEquals(EmoteHost.THIRD_PERSON_FRONT, host.camera);
    }

    @Test
    void leavesTheCameraAloneWithoutThirdPersonOrWhenAlreadyThere() {
        play(false);
        assertEquals(EmoteHost.FIRST_PERSON, host.camera);
        player.end("test", host);

        host.camera = EmoteHost.THIRD_PERSON_FRONT;
        play(true);
        player.end("test", host);
        assertEquals(EmoteHost.THIRD_PERSON_FRONT, host.camera);
    }

    @ParameterizedTest(name = "from camera {0}")
    @ValueSource(ints = {EmoteHost.FIRST_PERSON, EmoteHost.THIRD_PERSON_BACK})
    void propEmotesTurnTheCameraToFaceThePlayerAndBack(int camera) {
        host.camera = camera;
        assertTrue(player.play(MAYBACH_BOUNCE, MAYBACH_BOUNCE.animation(), host, true, () -> 0.0));
        assertEquals(EmoteHost.THIRD_PERSON_FRONT, host.camera);

        player.stop("test", host);

        assertEquals(camera, host.camera);
    }

    @Test
    void idleEmotesKeepTheCameraAndPlayNoSong() {
        assertTrue(player.startIdle(FLOSS, FLOSS.animation(), host));

        assertTrue(player.isIdle());
        assertEquals(EmoteHost.FIRST_PERSON, host.camera);
        assertEquals(Collections.<String>emptyList(), host.songs);
    }

    @Test
    void playsTheSongUnlessMutedAndStopsItWithTheEmote() {
        play(false);
        assertEquals(Collections.singletonList("emote.floss"), host.songs);
        assertTrue(host.musicPlaying);

        player.stop("test", host);
        assertTrue(host.musicFading);
        tick(4);
        assertFalse(host.musicPlaying);

        assertTrue(player.play(FLOSS, FLOSS.animation(), host, false, () -> 0.0));
        assertEquals(1, host.songs.size());
    }

    @Test
    void facesWhereThePlayerLookedWhenItStarted() {
        host.yaw = 135f;
        play(false);
        host.yaw = -20f;
        tick(3);

        assertEquals(135f, player.startYaw(), 0f);
    }
}
