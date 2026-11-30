package cc.recte.config;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.ModuleManager;
import cc.recte.platform.Keys;
import cc.recte.setting.ActionSetting;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.KeySetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.TextSetting;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigTest {
    @TempDir
    Path dir;

    private final AtomicLong now = new AtomicLong();

    @Test
    void savesAndLoadsModulesAndGuiState() {
        SampleModule saved = new SampleModule("Sample");
        Config config = load(saved);
        saved.setEnabled(true);
        saved.keybind().set(Keys.RIGHT_SHIFT);
        saved.flag.set(true);
        saved.size.set(7.5);
        saved.style.set("Round");
        saved.color.set(0x80ABCDEF);
        saved.key.set(Keys.NONE);
        config.gui().addProperty("tab", "Cosmetics");
        config.save();

        SampleModule loaded = new SampleModule("Sample");
        Config reloaded = load(loaded);

        assertTrue(loaded.isEnabled());
        assertEquals(Keys.RIGHT_SHIFT, loaded.keybind().key());
        assertTrue(loaded.flag.isOn());
        assertEquals(7.5, loaded.size.get(), 0.0);
        assertEquals("Round", loaded.style.get());
        assertEquals(0x80ABCDEF, loaded.color.argb());
        assertEquals(Keys.NONE, loaded.key.key());
        assertEquals("Cosmetics", reloaded.gui().get("tab").getAsString());
    }

    @Test
    void writesOneEntryPerModuleWithSettingsStoredByType() throws IOException {
        SampleModule module = new SampleModule("Sample");
        Config config = load(module);
        module.color.set(0x80ABCDEF);
        config.gui().addProperty("tab", "Cosmetics");
        config.save();

        assertEquals(json("{\"version\": 1, \"modules\": {\"Sample\": {\"enabled\": false, \"keybind\": \"NONE\","
                        + " \"settings\": {\"Flag\": false, \"Size\": 1.0, \"Style\": \"Flat\", \"Color\": \"#80ABCDEF\","
                        + " \"Key\": \"C\"}}}, \"gui\": {\"tab\": \"Cosmetics\"}}"),
                json(read(file())));
    }

    @Test
    void ignoresUnknownEntriesAndKeepsDefaultsForMissingOrInvalidValues() throws IOException {
        write(file(), "{\"modules\": {"
                + "\"Ghost\": {\"enabled\": true},"
                + "\"Sample\": {\"enabled\": \"yes\", \"keybind\": \"BOGUS\", \"settings\": {\"Nope\": 1,"
                + " \"Flag\": 1, \"Size\": 99, \"Style\": \"Hexagon\", \"Color\": \"#12345\", \"Key\": \"X\"}},"
                + "\"Partial\": {\"keybind\": \"RIGHT_SHIFT\"}"
                + "}}");
        SampleModule sample = new SampleModule("Sample");
        SampleModule partial = new SampleModule("Partial");
        SampleModule absent = new SampleModule("Absent");
        load(sample, partial, absent);

        assertFalse(sample.isEnabled());
        assertEquals(Keys.NONE, sample.keybind().key());
        assertFalse(sample.flag.isOn());
        assertEquals(10, sample.size.get(), 0.0);
        assertEquals("Flat", sample.style.get());
        assertEquals(0xFF112233, sample.color.argb());
        assertEquals(Keys.X, sample.key.key());

        assertEquals(Keys.RIGHT_SHIFT, partial.keybind().key());
        assertDefaults(partial);
        assertDefaults(absent);
    }

    @Test
    void savingKeepsModulesAndSettingsThisBuildDoesNotHave() throws IOException {
        write(file(), "{\"modules\": {"
                + "\"Ghost\": {\"enabled\": true, \"settings\": {\"Glow\": 3}},"
                + "\"Sample\": {\"enabled\": true, \"settings\": {\"Size\": 4, \"Retired\": \"kept\"}}"
                + "}}");
        SampleModule sample = new SampleModule("Sample");
        Config config = load(sample);
        sample.size.set(6.0);
        config.save();

        JsonObject modules = new JsonParser().parse(read(file())).getAsJsonObject().getAsJsonObject("modules");
        JsonObject ghost = modules.getAsJsonObject("Ghost");
        assertTrue(ghost.get("enabled").getAsBoolean());
        assertEquals(3, ghost.getAsJsonObject("settings").get("Glow").getAsInt());
        JsonObject settings = modules.getAsJsonObject("Sample").getAsJsonObject("settings");
        assertEquals("kept", settings.get("Retired").getAsString());
        assertEquals(6, settings.get("Size").getAsInt());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"modules\": \"Sample\"}",
            "{\"modules\": {\"Sample\": true}}",
            "{\"modules\": {\"Sample\": {\"enabled\": {}, \"keybind\": [], \"settings\": [1]}}}",
            "{\"modules\": {\"Sample\": {\"settings\": {\"Size\": {\"value\": 3}, \"Color\": null}}}, \"gui\": 7}",
    })
    void keepsDefaultsForMistypedSectionsWithoutSettingTheFileAside(String text) throws IOException {
        write(file(), text);
        SampleModule module = new SampleModule("Sample");
        Config config = load(module);

        assertDefaults(module);
        assertEquals(new JsonObject(), config.gui());
        assertEquals(text, read(file()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"modules\": {", "{\"version\": 1} }", "garbage", "", "[1, 2]"})
    void movesAFileThatDoesNotParseAsideAndStartsFromDefaults(String text) throws IOException {
        write(file(), text);
        SampleModule module = new SampleModule("Sample");
        Config config = load(module);

        assertFalse(Files.exists(file()));
        assertEquals(text, read(corruptFile()));
        assertDefaults(module);

        config.save();
        assertTrue(Files.exists(file()));
        assertEquals(text, read(corruptFile()));
    }

    @Test
    void replacesAnOlderCorruptCopy() throws IOException {
        write(corruptFile(), "older");
        write(file(), "newer {");
        load(new SampleModule("Sample"));

        assertEquals("newer {", read(corruptFile()));
    }

    @Test
    void refusesToStartFromDefaultsWhenTheFileCannotBeRead() throws IOException {
        Files.createDirectory(file());
        Config config = new Config(file(), new ModuleManager(), now::get);

        assertThrows(UncheckedIOException.class, config::load);
    }

    @Test
    void replacesTheFileWithoutLeavingATemporaryOne() throws IOException {
        SampleModule module = new SampleModule("Sample");
        Config config = load(module);
        config.save();
        module.setEnabled(true);
        config.save();

        assertEquals(Collections.singletonList("config.json"), fileNames());
        assertTrue(json(read(file())).getAsJsonObject("modules").getAsJsonObject("Sample").get("enabled")
                .getAsBoolean());
    }

    @Test
    void savesOneSecondAfterAChange() {
        SampleModule module = new SampleModule("Sample");
        Config config = load(module);
        now.set(5000);
        module.toggle();

        now.set(5999);
        config.onTick();
        assertFalse(Files.exists(file()));

        now.set(6000);
        config.onTick();
        assertTrue(Files.exists(file()));
    }

    @Test
    void eachChangeRestartsTheDelay() throws IOException {
        SampleModule module = new SampleModule("Sample");
        Config config = load(module);
        module.toggle();
        now.set(600);
        module.size.set(3.0);

        now.set(1599);
        config.onTick();
        assertFalse(Files.exists(file()));

        now.set(1600);
        config.onTick();
        JsonObject saved = json(read(file())).getAsJsonObject("modules").getAsJsonObject("Sample");
        assertTrue(saved.get("enabled").getAsBoolean());
        assertEquals(3.0, saved.getAsJsonObject("settings").get("Size").getAsDouble(), 0.0);
    }

    @Test
    void writesOnlyOncePerChange() throws IOException {
        SampleModule module = new SampleModule("Sample");
        Config config = load(module);
        module.toggle();
        now.set(1000);
        config.onTick();
        Files.delete(file());

        now.set(60_000);
        config.onTick();

        assertFalse(Files.exists(file()));
    }

    @Test
    void loadingDoesNotScheduleASave() throws IOException {
        String text = "{\"modules\": {\"Sample\": {\"enabled\": true, \"settings\": {\"Size\": 4}}}}";
        write(file(), text);
        SampleModule module = new SampleModule("Sample");
        Config config = load(module);

        now.set(60_000);
        config.onTick();

        assertTrue(module.isEnabled());
        assertEquals(text, read(file()));
    }

    @Test
    void savesGuiStateAfterMarkDirty() throws IOException {
        Config config = load();
        config.gui().addProperty("tab", "Visuals");
        config.markDirty();

        now.set(1000);
        config.onTick();

        assertEquals("Visuals", json(read(file())).getAsJsonObject("gui").get("tab").getAsString());
    }

    @Test
    void aProfileRestoresTheStateItWasTakenFrom() {
        SampleModule module = new SampleModule("Sample");
        Config config = load(module);
        module.setEnabled(true);
        module.keybind().set(Keys.RIGHT_SHIFT);
        module.size.set(7.5);
        module.style.set("Round");
        config.gui().addProperty("tab", "Cosmetics");
        JsonObject profile = config.profile();
        assertFalse(profile.has("gui"));
        assertEquals(1, profile.get("version").getAsInt());

        module.setEnabled(false);
        module.keybind().set(Keys.NONE);
        module.size.set(2.0);
        module.style.set("Flat");
        config.applyProfile(profile);

        assertTrue(module.isEnabled());
        assertEquals(Keys.RIGHT_SHIFT, module.keybind().key());
        assertEquals(7.5, module.size.get(), 0.0);
        assertEquals("Round", module.style.get());
    }

    @Test
    void aProfileLeavesWhatItOmitsAndKeepsModulesThisBuildDoesNotHave() throws IOException {
        SampleModule listed = new SampleModule("Listed");
        SampleModule omitted = new SampleModule("Omitted");
        Config config = load(listed, omitted);
        listed.flag.set(true);
        omitted.size.set(3.0);

        config.applyProfile(json("{\"version\": 1, \"modules\": {\"Listed\": {\"settings\": {\"Size\": 4}},"
                + " \"Ghost\": {\"enabled\": true}}}"));

        assertEquals(4.0, listed.size.get(), 0.0);
        assertTrue(listed.flag.isOn());
        assertEquals(3.0, omitted.size.get(), 0.0);
        now.addAndGet(1000);
        config.onTick();
        JsonObject ghost = json(read(file())).getAsJsonObject("modules").getAsJsonObject("Ghost");
        assertTrue(ghost.get("enabled").getAsBoolean());
    }

    private Config load(Module... modules) {
        ModuleManager manager = new ModuleManager();
        for (Module module : modules) {
            manager.register(module);
        }
        Config config = new Config(file(), manager, now::get);
        config.load();
        return config;
    }

    private static void assertDefaults(SampleModule module) {
        assertFalse(module.isEnabled());
        assertFalse(module.flag.isOn());
        assertEquals(1.0, module.size.get(), 0.0);
        assertEquals("Flat", module.style.get());
        assertEquals(0xFF112233, module.color.argb());
        assertEquals(Keys.C, module.key.key());
    }

    private Path file() {
        return dir.resolve("config.json");
    }

    private Path corruptFile() {
        return dir.resolve("config.json.corrupt");
    }

    private List<String> fileNames() throws IOException {
        try (Stream<Path> files = Files.list(dir)) {
            return files.map(path -> path.getFileName().toString()).collect(Collectors.toList());
        }
    }

    private static void write(Path path, String text) throws IOException {
        Files.write(path, text.getBytes(StandardCharsets.UTF_8));
    }

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private static JsonObject json(String text) {
        return new JsonParser().parse(text).getAsJsonObject();
    }

    @Test
    void savesTextSettingsAndLeavesActionButtonsOut() throws IOException {
        NotesModule notes = new NotesModule();
        Config config = load(notes);
        notes.label.set("base camp");
        config.save();

        JsonObject settings = new JsonParser().parse(read(file())).getAsJsonObject().getAsJsonObject("modules")
                .getAsJsonObject("Notes").getAsJsonObject("settings");
        assertEquals("base camp", settings.get("Label").getAsString());
        assertFalse(settings.has("Refresh"));

        NotesModule reloaded = new NotesModule();
        load(reloaded);
        assertEquals("base camp", reloaded.label.get());
    }

    private static final class NotesModule extends Module {
        final TextSetting label = add(new TextSetting("Label", "", "", 32));
        final ActionSetting refresh = add(new ActionSetting("Refresh", "", () -> { }));

        NotesModule() {
            super("Notes", "", Category.VISUALS);
        }
    }

    private static final class SampleModule extends Module {
        final BooleanSetting flag = add(new BooleanSetting("Flag", "", false));
        final NumberSetting size = add(new NumberSetting("Size", "", 1, 0, 10, 0.5));
        final ModeSetting style = add(new ModeSetting("Style", "", "Flat", "Flat", "Round"));
        final ColorSetting color = add(new ColorSetting("Color", "", 0xFF112233));
        final KeySetting key = add(new KeySetting("Key", "", Keys.C));

        SampleModule(String name) {
            super(name, "", Category.VISUALS);
        }
    }
}
