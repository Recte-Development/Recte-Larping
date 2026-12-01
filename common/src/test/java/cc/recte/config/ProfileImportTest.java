package cc.recte.config;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.ModuleManager;
import cc.recte.module.impl.sky.SkyStyle;
import cc.recte.setting.BooleanSetting;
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

class ProfileImportTest {
    private static final String PROFILE = "{\"schema\":2,\"modules\":{"
            + "\"China Hat\":{\"enabled\":true,\"keybind\":72,\"settings\":{\"Cone\":false,\"Top Color\":-16711936,"
            + "\"Cone Radius\":0.8,\"Unknown\":1}},"
            + "\"CustomSky\":{\"enabled\":false,\"keybind\":-1,\"settings\":{\"Sky Style\":\"Nebula\"}},"
            + "\"Sky Shader\":{\"enabled\":true,\"keybind\":-1,\"settings\":{\"Mode\":\"Aurora\",\"Speed\":2.0}},"
            + "\"Kill Aura\":{\"enabled\":true,\"keybind\":-1,\"settings\":{}}},"
            + "\"ui\":{\"accent\":-65536}}";

    @Test
    void convertsMatchingModulesIntoRectesEncodings() {
        JsonObject modules = ProfileImport.convert(parse(PROFILE), manager()).getAsJsonObject("modules");

        JsonObject hats = modules.getAsJsonObject("Hats");
        assertTrue(hats.get("enabled").getAsBoolean());
        assertEquals("H", hats.get("keybind").getAsString());
        JsonObject settings = hats.getAsJsonObject("settings");
        assertFalse(settings.get("Cone").getAsBoolean());
        assertEquals("#FF00FF00", settings.get("Top Color").getAsString());
        assertEquals(0.8, settings.get("Cone Radius").getAsDouble());
        assertFalse(settings.has("Unknown"));
        assertFalse(modules.has("Kill Aura"));
    }

    @Test
    void bothSkyModulesFillOneSkyEnabledIfEitherWas() {
        JsonObject sky = ProfileImport.convert(parse(PROFILE), manager()).getAsJsonObject("modules")
                .getAsJsonObject("Sky");
        assertTrue(sky.get("enabled").getAsBoolean());
        assertEquals(SkyStyle.AURORA.option(), sky.getAsJsonObject("settings").get("Style").getAsString());
        assertEquals(2.0, sky.getAsJsonObject("settings").get("Speed").getAsDouble());
    }

    @Test
    void aFreshInstallTakesTheActiveProfileAndKeepsEveryProfile(@TempDir Path root) throws IOException {
        Path store = root.resolve("other-loader");
        Files.createDirectories(store.resolve("profiles"));
        Files.write(store.resolve("profiles/Night.json"), PROFILE.getBytes(StandardCharsets.UTF_8));
        Files.write(store.resolve("profiles/Default.json"), "{\"modules\":{}}".getBytes(StandardCharsets.UTF_8));
        Files.write(store.resolve("active-profile.txt"), "Night\n".getBytes(StandardCharsets.UTF_8));
        Files.write(store.resolve("menu.json"), "{\"clickGuiBlur\":3}".getBytes(StandardCharsets.UTF_8));
        Path recte = root.resolve("recte");
        ModuleManager modules = manager();
        Config config = new Config(recte.resolve("config.json"), modules, () -> 0L);
        config.load();

        ProfileImport.run(recte, config, modules, true);

        Hats hats = modules.get(Hats.class);
        assertTrue(hats.isEnabled());
        assertFalse(hats.cone.isOn());
        assertEquals("Imported Night", config.gui().get("profile").getAsString());
        JsonObject look = config.gui().getAsJsonObject("interface");
        assertEquals(3, look.get("clickGuiBlur").getAsInt());
        assertEquals("#FFFF0000", look.get("accent").getAsString());
        assertTrue(Files.exists(recte.resolve("profiles/Imported Night.json")));
        assertTrue(Files.exists(recte.resolve("profiles/Imported Default.json")));
    }

    @Test
    void hudPositionsBecomeTheLayoutAndParticleGroupsKeepTheirRecteNames() {
        ModuleManager modules = manager();
        modules.register(new HudLike());
        modules.register(new Particles());
        JsonObject reference = parse("{\"modules\":{\"Particle Remover\":{\"enabled\":true,\"settings\":"
                + "{\"redstone\":true,\"mobs\":true}}},\"ui\":{\"hud\":{\"info\":[0.25,0.5]},"
                + "\"hudStyles\":{\"info\":{\"scale\":1.5,\"hidden\":true},\"armor\":{\"scale\":2}}}}");

        JsonObject out = ProfileImport.convert(reference, modules).getAsJsonObject("modules");

        JsonObject hud = out.getAsJsonObject("HUD").getAsJsonObject("settings");
        assertEquals("info=0.25,0.5,1.5;armor=2", hud.get("Layout").getAsString());
        assertFalse(hud.get("Info Panel").getAsBoolean());
        JsonObject particles = out.getAsJsonObject("Particle Remover").getAsJsonObject("settings");
        assertTrue(particles.get("Redstone Dust").getAsBoolean());
        assertTrue(particles.get("Mob Moods").getAsBoolean());
    }

    private static final class HudLike extends Module {
        final BooleanSetting info = add(new BooleanSetting("Info Panel", "", true));

        HudLike() {
            super("HUD", "", Category.VISUALS);
        }
    }

    private static final class Particles extends Module {
        final BooleanSetting redstone = add(new BooleanSetting("Redstone Dust", "", false));
        final BooleanSetting mobs = add(new BooleanSetting("Mob Moods", "", false));

        Particles() {
            super("Particle Remover", "", Category.VISUALS);
        }
    }

    private static JsonObject parse(String json) {
        return new JsonParser().parse(json).getAsJsonObject();
    }

    private static ModuleManager manager() {
        ModuleManager manager = new ModuleManager();
        manager.register(new Hats());
        manager.register(new Sky());
        return manager;
    }

    private static final class Hats extends Module {
        final BooleanSetting cone = add(new BooleanSetting("Cone", "", true));
        final ColorSetting top = add(new ColorSetting("Top Color", "", 0xFFCBA9FF));
        final NumberSetting radius = add(new NumberSetting("Cone Radius", "", 0.6, 0.25, 1.0, 0.05));

        Hats() {
            super("Hats", "", Category.COSMETICS);
            addSearchAliases("China Hat");
        }
    }

    private static final class Sky extends Module {
        final ModeSetting style = add(new ModeSetting("Style", "", SkyStyle.WORLD_NEBULA.option(),
                SkyStyle.WORLD_NEBULA.option(), SkyStyle.AURORA.option()));
        final NumberSetting speed = add(new NumberSetting("Speed", "", 1, 0, 3, 0.1));

        Sky() {
            super("Sky", "", Category.COSMETICS);
            addSearchAliases("CustomSky", "Sky Shader");
        }
    }
}
