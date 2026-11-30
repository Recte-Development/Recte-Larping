package cc.recte.gui.profile;

import cc.recte.config.Config;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.ModuleManager;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CosmeticPresetTest {
    @TempDir
    Path dir;

    private Config configFor(ModuleManager modules) {
        Config config = new Config(dir.resolve("config.json"), modules, () -> 0L);
        config.load();
        return config;
    }

    private static ModuleManager managerOf(Module... modules) {
        ModuleManager manager = new ModuleManager();
        for (Module module : modules) {
            manager.register(module);
        }
        return manager;
    }

    @Test
    void turningItOnSetsItsValuesAndTurningItOffPutsBackTheOldOnes() {
        JumpFx jump = new JumpFx();
        ModuleManager modules = managerOf(jump);
        Config config = configFor(modules);
        CosmeticPreset preset = new CosmeticPreset(config, modules);
        jump.opacity.set(0.4);

        preset.turnOn();
        assertTrue(preset.isOn());
        assertTrue(jump.isEnabled());
        assertEquals("Terrain", jump.mode.get());
        assertEquals(0.7, jump.opacity.get(), 1e-9);
        assertEquals(0xFFC6A4F5, jump.color.argb());

        preset.turnOff();
        assertFalse(preset.isOn());
        assertFalse(jump.isEnabled());
        assertEquals("Ripple", jump.mode.get());
        assertEquals(0.4, jump.opacity.get(), 1e-9);
    }

    @Test
    void profilesGetTheValuesThePresetReplaced() {
        JumpFx jump = new JumpFx();
        ModuleManager modules = managerOf(jump);
        Config config = configFor(modules);
        CosmeticPreset preset = new CosmeticPreset(config, modules);
        preset.turnOn();

        JsonObject saved = preset.withoutPreset(config.profile()).getAsJsonObject("modules").getAsJsonObject("JumpFX");

        assertFalse(saved.get("enabled").getAsBoolean());
        assertEquals("Ripple", saved.getAsJsonObject("settings").get("Mode").getAsString());
        assertEquals("Terrain", jump.mode.get());
    }

    @Test
    void canBeSwitchedOffAfterARestart() {
        JumpFx before = new JumpFx();
        ModuleManager first = managerOf(before);
        Config config = configFor(first);
        new CosmeticPreset(config, first).turnOn();
        config.save();

        JumpFx after = new JumpFx();
        ModuleManager modules = managerOf(after);
        Config reloaded = configFor(modules);
        CosmeticPreset preset = new CosmeticPreset(reloaded, modules);
        assertTrue(preset.isOn());
        assertEquals("Terrain", after.mode.get());

        preset.turnOff();
        assertEquals("Ripple", after.mode.get());
        assertFalse(after.isEnabled());
    }

    @Test
    void writesNothingForModulesThisBuildDoesNotHave() throws IOException {
        JumpFx jump = new JumpFx();
        ModuleManager modules = managerOf(jump);
        Config config = configFor(modules);
        new CosmeticPreset(config, modules).turnOn();
        config.save();

        JsonObject written = new JsonParser().parse(new String(Files.readAllBytes(dir.resolve("config.json")),
                StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("modules");
        assertEquals(1, written.entrySet().size());
        assertTrue(written.has("JumpFX"));
    }

    /** The settings of the real JumpFX that the preset sets, with the same names and options. */
    private static final class JumpFx extends Module {
        final ModeSetting mode = add(new ModeSetting("Mode", "", "Ripple", "Ripple", "Terrain"));
        final NumberSetting opacity = add(new NumberSetting("Opacity", "", 1, 0, 1, 0.05));
        final ColorSetting color = add(new ColorSetting("Color", "", 0xFFFFFFFF));

        JumpFx() {
            super("JumpFX", "", Category.COSMETICS);
        }
    }
}
