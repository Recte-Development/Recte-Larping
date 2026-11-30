package cc.recte.module.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static cc.recte.module.impl.SettingValues.set;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParticleRemoverTest {
    private final ParticleRemover remover = new ParticleRemover();

    @Test
    void hidesOnlyTheChosenGroups() {
        set(remover, "Explosions", true);

        assertTrue(remover.hides("explosion"));
        assertTrue(remover.hides("sonic_boom"));
        assertFalse(remover.hides("poof"));
        assertFalse(remover.hides("crit"));
    }

    @Test
    void allHidesEveryParticleIncludingOtherMods() {
        set(remover, "All", true);

        assertTrue(remover.hides("rain"));
        assertTrue(remover.hides(null));
        assertTrue(remover.hidesTerrain());
    }

    @Test
    void particlesOutsideEveryGroupStay() {
        for (String name : new String[]{"Explosions", "Totem", "Crits", "Sweep", "Potions", "Smoke", "Fire",
                "Fireworks", "Portal", "Blocks", "Water", "Nature", "Redstone Dust", "Mob Moods"}) {
            set(remover, name, true);
        }

        assertFalse(remover.hides("rain"));
        assertFalse(remover.hides("item"));
        assertFalse(remover.hides(null));
    }

    @Test
    void blocksAlsoHidesTerrainParticles() {
        assertFalse(remover.hidesTerrain());
        set(remover, "Blocks", true);

        assertTrue(remover.hidesTerrain());
        assertTrue(remover.hides("block"));
    }

    @ParameterizedTest
    @CsvSource({
            "explode, poof",
            "largeexplode, explosion",
            "blockcrack_, block",
            "blockdust, block",
            "iconcrack_, item",
            "mobSpellAmbient, entity_effect",
            "totem, totem_of_undying",
            "flame, flame",
            "footstep, footstep",
    })
    void legacyNamesBecomeModernOnes(String legacy, String modern) {
        assertEquals(modern, ParticleRemover.modernName(legacy));
    }

    @Test
    void legacyMobDeathPuffsAreSmoke() {
        set(remover, "Smoke", true);

        assertTrue(remover.hides(ParticleRemover.modernName("explode")));
        assertFalse(remover.hides(ParticleRemover.modernName("hugeexplosion")));
    }

    @Test
    void statusCountsTheHiddenGroups() {
        assertEquals("", remover.status());
        remover.setEnabled(true);
        assertEquals("Nothing selected", remover.status());
        set(remover, "Crits", true);
        assertEquals("Hiding 1 group", remover.status());
        set(remover, "Fire", true);
        assertEquals("Hiding 2 groups", remover.status());
        set(remover, "All", true);
        assertEquals("Hiding all particles", remover.status());
    }
}
