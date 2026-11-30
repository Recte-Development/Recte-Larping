package cc.recte.theme;

import cc.recte.config.Config;
import cc.recte.module.ModuleManager;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InterfacePreferencesTest {
    @TempDir
    Path dir;

    private Config config(String savedInterface) {
        Config config = new Config(dir.resolve("config.json"), new ModuleManager(), () -> 0L);
        if (savedInterface != null) {
            config.gui().add(InterfacePreferences.STATE, new JsonParser().parse(savedInterface).getAsJsonObject());
        }
        return config;
    }

    @AfterEach
    void restoreTheDefaultTheme() {
        Theme.apply(new InterfacePreferences(config(null)), 0L);
    }

    @Test
    void startsWithTheReferenceDefaults() {
        InterfacePreferences preferences = new InterfacePreferences(config(null));

        assertEquals(0xFFEAEAEA, preferences.primary.argb());
        assertEquals(280, preferences.speed.intValue());
        assertEquals(0.67, preferences.opacity.get(), 1e-9);
        assertEquals("None", preferences.backdrop.get());
        assertEquals(2, preferences.blur.intValue());
        assertEquals("Filled", preferences.cards.get());
        assertEquals("Glow", preferences.enabledCards.get());
        assertTrue(preferences.accentGlow.isOn());
        assertTrue(preferences.sounds.isOn());
    }

    @Test
    void readsValidValuesAndKeepsDefaultsForWrongOnes() {
        InterfacePreferences preferences = new InterfacePreferences(config("{\"accent\": \"#FF3B82F6\","
                + " \"clickGuiDuration\": 500, \"clickGuiBlur\": 2.5, \"clickGuiOpacity\": 1.5,"
                + " \"clickGuiCardStyle\": \"Outline\", \"clickGuiEnabledStyle\": \"Sparkly\","
                + " \"clickGuiRipple\": false, \"clickGuiHoverLift\": \"no\", \"clickGuiRounding\": 0}"));

        assertEquals(0xFF3B82F6, preferences.primary.argb());
        assertEquals(500, preferences.speed.intValue());
        assertEquals(2, preferences.blur.intValue());
        assertEquals(0.67, preferences.opacity.get(), 1e-9);
        assertEquals("Outline", preferences.cards.get());
        assertEquals("Glow", preferences.enabledCards.get());
        assertFalse(preferences.ripple.isOn());
        assertTrue(preferences.hoverLift.isOn());
        assertEquals(0.0, preferences.rounding.get(), 1e-9);
    }

    @Test
    void aChangeIsSavedUnderTheReferenceKeys() {
        Config config = config(null);
        InterfacePreferences preferences = new InterfacePreferences(config);

        preferences.switches.set("Minimal");

        JsonObject saved = config.gui().getAsJsonObject(InterfacePreferences.STATE);
        assertEquals("Minimal", saved.get("clickGuiSwitchStyle").getAsString());
        assertEquals("#FFEAEAEA", saved.get("accent").getAsString());
        assertEquals(280, saved.get("clickGuiDuration").getAsInt());
    }

    @Test
    void roundingScalesEveryRadius() {
        InterfacePreferences preferences = new InterfacePreferences(config(null));
        preferences.rounding.set(0.5);

        Theme.apply(preferences, 0L);

        assertEquals(3f, Theme.RADIUS_CONTROL, 1e-6f);
        assertEquals(5f, Theme.RADIUS_CARD, 1e-6f);
        assertEquals(9f, Theme.RADIUS_WINDOW, 1e-6f);
    }

    @Test
    void theAnimatedGradientDriftsBetweenTheAccentsAcrossTheScreen() {
        InterfacePreferences preferences = new InterfacePreferences(config(null));
        Theme.apply(preferences, 0L);
        assertEquals(Theme.accent(), Theme.accentAt(0f));

        preferences.gradient.set(true);
        Theme.apply(preferences, 0L);

        assertEquals(Colors.lerp(Theme.accent(), Theme.ACCENT_SECONDARY, 0.5), Theme.accentAt(0f));
        assertNotEquals(Theme.accentAt(0f), Theme.accentAt(100f));
    }

    @Test
    void aGreyAccentLeavesTheSurfacesAsTheyAreAndAColouredOneTintsThem() {
        InterfacePreferences preferences = new InterfacePreferences(config(null));
        Theme.apply(preferences, 0L);
        assertEquals(0xFF101013, Theme.CARD);
        assertEquals(0xE0111115, Theme.WINDOW);

        preferences.primary.set(0xFF3B82F6);
        Theme.apply(preferences, 0L);

        assertNotEquals(0xFF101013, Theme.CARD);
    }

    @Test
    void aDarkAccentIsLiftedUntilItReadsOnTheCards() {
        int lifted = Colors.readable(0xFF18181B, Theme.CARD, Theme.TEXT);

        assertTrue(Colors.contrast(lifted, Theme.CARD) >= 3.0);
        assertEquals(0xFFEAEAEA, Colors.readable(0xFFEAEAEA, Theme.CARD, Theme.TEXT));
    }
}
