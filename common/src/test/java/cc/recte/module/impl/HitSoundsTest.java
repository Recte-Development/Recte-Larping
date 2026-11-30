package cc.recte.module.impl;

import cc.recte.module.impl.effect.HitEvent;
import cc.recte.module.impl.effect.TestWorld;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HitSoundsTest {
    @TempDir
    Path imported;

    private final TestWorld world = new TestWorld();
    private HitSounds hitSounds;

    @BeforeEach
    void setUp() {
        hitSounds = new HitSounds(imported);
        hitSounds.tick(world);
        RecordingHitSoundOutput.PLAYED.clear();
    }

    @Test
    void importedSoundsMirrorTheReferenceAssetFolder() {
        assertEquals(imported.resolve("sounds/hit/impact.ogg"), hitSounds.importedFile("Rust Headshot"));
        assertEquals(imported.resolve("sounds/hit/clarity_bladeball.ogg"), hitSounds.importedFile("Blade Ball"));
        assertEquals(imported.resolve("sounds/hit/clarity_glass1.ogg"), hitSounds.importedFile("Glass 1"));
        assertNull(hitSounds.importedFile("Attack Crit"));
        assertNull(hitSounds.importedFile("Glass"));
    }

    @Test
    void aMissingImportIsLabelledAndNamedInTheStatus() throws IOException {
        TestWorld.<ModeSetting>setting(hitSounds, "Sound").set("Rust Headshot");
        assertEquals("Import sounds/hit/impact.ogg into config/recte/imported to use Rust Headshot", hitSounds.status());
        ModeSetting sound = TestWorld.setting(hitSounds, "Sound");
        assertEquals("Rust Headshot (not imported)", sound.optionLabel("Rust Headshot"));

        Files.createDirectories(imported.resolve("sounds/hit"));
        Files.write(imported.resolve("sounds/hit/impact.ogg"), new byte[] {1});
        HitSounds fresh = new HitSounds(imported);
        TestWorld.<ModeSetting>setting(fresh, "Sound").set("Rust Headshot");
        assertEquals("", fresh.status());
        assertEquals("Rust Headshot", TestWorld.<ModeSetting>setting(fresh, "Sound").optionLabel("Rust Headshot"));
    }

    @Test
    void anOldImpactChoiceLoadsAsRustHeadshot() {
        ModeSetting sound = TestWorld.setting(hitSounds, "Sound");
        sound.set("Impact");
        assertEquals("Rust Headshot", sound.get());
    }

    @Test
    void oneHitPlaysTheChosenSoundOncePerTick() {
        hitSounds.onAttack(true, 0, 65, 2);
        hitSounds.onAttack(true, 0, 65, 2);
        assertEquals(Collections.singletonList("Attack Crit at 1.0"), RecordingHitSoundOutput.PLAYED);

        hitSounds.tick(world);
        hitSounds.onAttack(true, 0, 65, 2);
        assertEquals(2, RecordingHitSoundOutput.PLAYED.size());
    }

    @Test
    void mobsAreSkippedWithOnlyPlayersOrWithoutMobSounds() {
        TestWorld.<BooleanSetting>setting(hitSounds, "Only Players").set(true);
        hitSounds.onAttack(false, 0, 65, 2);
        TestWorld.<BooleanSetting>setting(hitSounds, "Only Players").set(false);
        TestWorld.<BooleanSetting>setting(hitSounds, "Mob Sounds").set(false);
        hitSounds.onAttack(false, 0, 65, 2);
        assertTrue(RecordingHitSoundOutput.PLAYED.isEmpty());

        hitSounds.onAttack(true, 0, 65, 2);
        assertEquals(1, RecordingHitSoundOutput.PLAYED.size(), "players still count");
    }

    @Test
    void onlyCritWantsAFallingFullyChargedHitOnSomethingAlive() {
        TestWorld.<BooleanSetting>setting(hitSounds, "Only Crit").set(true);
        world.player.onGround = false;
        world.player.motionY = -0.2;
        hitSounds.onAttack(false, 0, 65, 2);
        assertTrue(RecordingHitSoundOutput.PLAYED.isEmpty(), "a target that is not alive cannot be crit");

        world.hits.add(new HitEvent(4, false, -0.3, 64, 1.7, 0.3, 66, 2.3));
        world.player.attackStrength = 0.5f;
        hitSounds.onAttack(false, 0, 65, 2);
        assertTrue(RecordingHitSoundOutput.PLAYED.isEmpty(), "not charged");

        world.player.attackStrength = 1f;
        hitSounds.onAttack(false, 0, 65, 2);
        assertEquals(1, RecordingHitSoundOutput.PLAYED.size());
    }

    @Test
    void aboveFullVolumeASecondVoicePlaysTheExcess() {
        TestWorld.<NumberSetting>setting(hitSounds, "Volume").set(1.5);
        TestWorld.<ModeSetting>setting(hitSounds, "Second Sound").set("Level Up");
        hitSounds.onAttack(true, 0, 65, 2);
        assertEquals(Arrays.asList("Attack Crit at 1.0", "Attack Crit at 0.5", "Level Up at 1.0", "Level Up at 0.5"),
                RecordingHitSoundOutput.PLAYED);
    }
}
