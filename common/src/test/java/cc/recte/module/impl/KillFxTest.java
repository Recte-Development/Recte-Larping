package cc.recte.module.impl;

import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.CombatEvent;
import cc.recte.module.impl.effect.EffectSound;
import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.TestWorld;
import cc.recte.module.impl.effect.finisher.Finisher;
import cc.recte.setting.ModeSetting;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KillFxTest {
    private static final int VICTIM = 7;

    private final TestWorld world = new TestWorld();
    private final KillFx killFx = new KillFx();

    @BeforeEach
    void anotherPlayerStandsNearby() {
        for (int id = VICTIM; id < VICTIM + 5; id++) {
            Avatar avatar = new Avatar();
            avatar.x = 2 + id;
            avatar.y = 64;
            avatar.z = 0;
            avatar.bodyYaw = 90;
            avatar.uuidBits = 0x1234L * id;
            world.avatars.put(id, avatar);
        }
    }

    @Test
    void deathSoonAfterYourHitPlaysAFinisher() {
        tick(new CombatEvent(CombatEvent.Kind.HURT_BY_PLAYER, VICTIM));
        tickFor(1f);
        tick(new CombatEvent(CombatEvent.Kind.DIED, VICTIM));

        assertTrue(partsDrawn() > 0, "the victim's parts are drawn");
        assertEquals(1, world.sounds.size());
        assertTrue(killFx.hides(VICTIM));
    }

    @Test
    void deathWithoutYourHitPlaysNothing() {
        tick(new CombatEvent(CombatEvent.Kind.DIED, VICTIM));

        assertEquals(0, partsDrawn());
        assertFalse(killFx.hides(VICTIM));
    }

    @Test
    void someoneElseHurtingTheVictimVoidsYourClaim() {
        tick(new CombatEvent(CombatEvent.Kind.HURT_BY_PLAYER, VICTIM));
        tick(new CombatEvent(CombatEvent.Kind.HURT_BY_OTHER, VICTIM));
        tick(new CombatEvent(CombatEvent.Kind.DIED, VICTIM));

        assertEquals(0, partsDrawn());
    }

    @Test
    void claimsLapseAfterThreeSeconds() {
        tick(new CombatEvent(CombatEvent.Kind.HURT_BY_PLAYER, VICTIM));
        tickFor(3.1f);
        tick(new CombatEvent(CombatEvent.Kind.DIED, VICTIM));

        assertEquals(0, partsDrawn());
    }

    @Test
    void totemPopCancelsTheClaim() {
        tick(new CombatEvent(CombatEvent.Kind.HURT_BY_PLAYER, VICTIM));
        tick(new CombatEvent(CombatEvent.Kind.TOTEM, VICTIM));
        tick(new CombatEvent(CombatEvent.Kind.DIED, VICTIM));

        assertEquals(0, partsDrawn());
    }

    @Test
    void oneDeathPlaysOnce() {
        tick(new CombatEvent(CombatEvent.Kind.HURT_BY_PLAYER, VICTIM));
        tick(new CombatEvent(CombatEvent.Kind.DIED, VICTIM));
        tick(new CombatEvent(CombatEvent.Kind.HURT_BY_PLAYER, VICTIM));
        tick(new CombatEvent(CombatEvent.Kind.DIED, VICTIM));

        assertEquals(1, world.sounds.size());
    }

    @Test
    void aFifthKillRetiresTheOldestFinisher() {
        for (int id = VICTIM; id < VICTIM + 5; id++) {
            tick(new CombatEvent(CombatEvent.Kind.HURT_BY_PLAYER, id));
            tick(new CombatEvent(CombatEvent.Kind.DIED, id));
        }
        tickFor(Finisher.RETIRE_SECONDS + 0.1f);
        world.render(killFx, 0f);

        assertFalse(killFx.hides(VICTIM));
        assertTrue(killFx.hides(VICTIM + 4));
    }

    @Test
    void everyStylePlaysToItsEndWithSoundCues() {
        for (String style : new String[] {"Execution", "Singularity", "Soul Pyre", "Star of David", "Tung Tung",
                "Tung Tung Floss", "Sakura", "Shatter", "Rug Pull"}) {
            KillFx fresh = new KillFx();
            TestWorld.<ModeSetting>setting(fresh, "Style").set(style);
            world.sounds.clear();
            world.events.add(new CombatEvent(CombatEvent.Kind.HURT_BY_PLAYER, VICTIM));
            fresh.tick(world);
            world.events.clear();
            world.events.add(new CombatEvent(CombatEvent.Kind.DIED, VICTIM));
            fresh.tick(world);
            world.events.clear();
            int drawnFrames = 0;
            for (int tick = 0; tick < 170; tick++) {
                world.render(fresh, 0.5f);
                if (world.vertexCount() > 0 || world.mesh.partCount() > 0) {
                    drawnFrames++;
                }
                fresh.tick(world);
            }
            // Singularity, the shortest, is over in about three seconds.
            assertTrue(drawnFrames > 50, style + " drew on " + drawnFrames + " frames");
            assertTrue(world.sounds.size() >= 2, style + " played its opening and cues: " + world.sounds);
            assertEquals(0, world.render(fresh, 0f).partCount(), style + " has ended");
            assertFalse(fresh.hides(VICTIM), style + " no longer hides the corpse");
        }
    }

    @Test
    void statusDescribesTheChosenStyle() {
        assertEquals("Varies between all finishers without repeating the last animation.", killFx.status());

        TestWorld.<ModeSetting>setting(killFx, "Style").set("Star of David");

        assertEquals("Lifts the body and turns its six skinned parts into two interlocking triangles facing your view.",
                killFx.status());
    }

    @Test
    void openingSoundMatchesTheStyle() {
        TestWorld.<ModeSetting>setting(killFx, "Style").set("Soul Pyre");
        tick(new CombatEvent(CombatEvent.Kind.HURT_BY_PLAYER, VICTIM));
        tick(new CombatEvent(CombatEvent.Kind.DIED, VICTIM));

        assertEquals(EffectSound.FIRE_CHARGE, world.sounds.get(0));
    }

    private void tick(CombatEvent event) {
        world.events.add(event);
        killFx.tick(world);
        world.events.clear();
    }

    private void tickFor(float seconds) {
        for (int i = 0; i < Math.round(seconds * 20); i++) {
            killFx.tick(world);
        }
    }

    private int partsDrawn() {
        Mesh mesh = world.render(killFx, 0f);
        return mesh.partCount();
    }
}
