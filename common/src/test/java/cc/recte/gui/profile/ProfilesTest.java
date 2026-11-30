package cc.recte.gui.profile;

import cc.recte.config.Config;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.ModuleManager;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfilesTest {
    @TempDir
    Path dir;
    private Sample sample;
    private Config config;
    private Profiles profiles;

    @BeforeEach
    void setUp() {
        sample = new Sample();
        ModuleManager modules = new ModuleManager();
        modules.register(sample);
        config = new Config(dir.resolve("config.json"), modules, () -> 0L);
        config.load();
        profiles = new Profiles(dir.resolve("profiles"), config, modules, new CosmeticPreset(config, modules));
    }

    @Test
    void theActiveProfileIsListedBeforeItsFirstSave() throws IOException {
        assertEquals(Profiles.DEFAULT, profiles.active());
        assertEquals(Collections.singletonList(Profiles.DEFAULT), profiles.names());
        assertFalse(profiles.isSaved(Profiles.DEFAULT));
    }

    @Test
    void loadingAnotherProfileKeepsTheOneLeftAsItWas() throws IOException {
        sample.size.set(3.0);
        profiles.saveAs("Night");
        assertEquals(Profiles.DEFAULT, profiles.active());
        sample.size.set(5.0);

        profiles.load("Night");
        assertEquals(3.0, sample.size.get(), 0.0);
        assertEquals("Night", profiles.active());

        profiles.load(Profiles.DEFAULT);
        assertEquals(5.0, sample.size.get(), 0.0);
        assertEquals(Arrays.asList(Profiles.DEFAULT, "Night"), profiles.names());
    }

    @Test
    void loadingTheActiveProfileGoesBackToItsLastSave() throws IOException {
        sample.style.set("Round");
        profiles.save(Profiles.DEFAULT);
        sample.style.set("Flat");

        profiles.load(Profiles.DEFAULT);

        assertEquals("Round", sample.style.get());
    }

    @Test
    void aProfileThatDoesNotParseChangesNothing() throws IOException {
        Files.createDirectories(dir.resolve("profiles"));
        Files.write(dir.resolve("profiles").resolve("Broken.json"), "{oops".getBytes(StandardCharsets.UTF_8));
        sample.size.set(2.0);

        assertThrows(IOException.class, () -> profiles.load("Broken"));

        assertEquals(2.0, sample.size.get(), 0.0);
        assertEquals(Profiles.DEFAULT, profiles.active());
    }

    @Test
    void duplicatesRenamesAndDeletes() throws IOException {
        sample.size.set(4.0);
        profiles.saveAs("Day");
        profiles.duplicate("Day", "Day copy");
        profiles.rename("Day", "Morning");
        profiles.delete("Day copy");

        assertEquals(Arrays.asList(Profiles.DEFAULT, "Morning"), profiles.names());
        sample.size.set(1.0);
        profiles.load("Morning");
        assertEquals(4.0, sample.size.get(), 0.0);
    }

    @Test
    void renamingTheActiveProfileRenamesItsPointerAndItCannotBeDeleted() throws IOException {
        profiles.rename(Profiles.DEFAULT, "Main");

        assertEquals("Main", profiles.active());
        assertEquals(Collections.singletonList("Main"), profiles.names());
        assertThrows(IllegalArgumentException.class, () -> profiles.delete("Main"));
    }

    @Test
    void refusesANameThatIsTakenIgnoringCase() throws IOException {
        profiles.saveAs("Night");

        assertThrows(IllegalArgumentException.class, () -> profiles.saveAs("night"));
        assertThrows(IllegalArgumentException.class, () -> profiles.duplicate("Night", "default"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " Night", "Night ", "a/b", "dots.json", "CON", "lpt1",
            "thirty-three characters is too long"})
    void refusesNamesThatCannotNameAProfileFile(String name) {
        assertThrows(IllegalArgumentException.class, () -> profiles.saveAs(name));
    }

    @Test
    void resetPutsEveryModuleBackToItsDefaults() {
        sample.size.set(9.0);
        sample.setEnabled(true);

        profiles.resetModules();

        assertEquals(1.0, sample.size.get(), 0.0);
        assertFalse(sample.isEnabled());
    }

    @Test
    void profilesAreWrittenInTheConfigFormat() throws IOException {
        sample.size.set(6.0);
        profiles.saveAs("Night");

        String written = new String(Files.readAllBytes(dir.resolve("profiles").resolve("Night.json")),
                StandardCharsets.UTF_8);
        assertTrue(written.contains("\"Size\": 6.0"));
        assertFalse(written.contains("\"gui\""));
    }

    private static final class Sample extends Module {
        final NumberSetting size = add(new NumberSetting("Size", "", 1, 0, 10, 0.5));
        final ModeSetting style = add(new ModeSetting("Style", "", "Flat", "Flat", "Round"));

        Sample() {
            super("Sample", "", Category.VISUALS);
        }
    }
}
