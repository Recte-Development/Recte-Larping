package cc.recte;

import cc.recte.event.AttackEvent;
import cc.recte.event.HudRenderEvent;
import cc.recte.event.KeyEvent;
import cc.recte.event.TickEvent;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.platform.Fonts;
import cc.recte.platform.Input;
import cc.recte.platform.Keys;
import cc.recte.platform.Platform;
import cc.recte.platform.Renderer;
import cc.recte.platform.ScreenBridge;
import cc.recte.platform.Textures;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Recte.init can run once per JVM, so every test of the facade lives here and shares that one init. */
class RecteTest {
    @TempDir
    static Path configDir;

    private static final CountingModule SAVED = new CountingModule("Recte Test Saved");
    private static final CountingModule BOUND = new CountingModule("Recte Test Bound");
    private static final Renderer RENDERER = (Renderer) Proxy.newProxyInstance(Renderer.class.getClassLoader(),
            new Class<?>[] {Renderer.class}, (proxy, method, args) -> null);

    @BeforeAll
    static void init() throws IOException {
        Files.write(configDir.resolve("config.json"),
                "{\"modules\": {\"Recte Test Saved\": {\"enabled\": true}}}".getBytes(StandardCharsets.UTF_8));
        // Registered before init, as Modules.registerAll does, so the config applies to them.
        Recte.modules().register(SAVED);
        Recte.modules().register(BOUND);
        Recte.init(new TestPlatform(configDir));
    }

    @Test
    void initAppliesTheConfigToRegisteredModules() {
        assertTrue(SAVED.isEnabled());
    }

    @Test
    void initMarksRecteInitialized() {
        assertTrue(Recte.isInitialized());
    }

    @Test
    void aKeybindTogglesItsModuleOnPressOnly() {
        BOUND.setEnabled(false);
        BOUND.keybind().set(Keys.X);

        Recte.onKey(Keys.X, true);
        assertTrue(BOUND.isEnabled());
        Recte.onKey(Keys.X, false);
        assertTrue(BOUND.isEnabled());
        Recte.onKey(Keys.V, true);
        assertTrue(BOUND.isEnabled());
        Recte.onKey(Keys.X, true);
        assertFalse(BOUND.isEnabled());
    }

    @Test
    void keysWithoutACodeDoNotToggleUnboundModules() {
        BOUND.setEnabled(false);
        BOUND.keybind().set(Keys.NONE);

        Recte.onKey(Keys.NONE, true);

        assertFalse(BOUND.isEnabled());
        assertTrue(SAVED.isEnabled());
    }

    @Test
    void attacksReachEnabledModulesBeforeTheEvent() {
        BOUND.setEnabled(false);
        SAVED.attacks.clear();
        BOUND.attacks.clear();
        List<String> events = new ArrayList<String>();
        Consumer<AttackEvent> onAttack = event -> events.add(event.targetIsPlayer() + " " + event.x() + " "
                + event.y() + " " + event.z() + ", module attacks " + SAVED.attacks.size());
        Recte.events().subscribe(AttackEvent.class, onAttack);
        try {
            Recte.onAttack(true, 1.5, 64.0, -2.5);
        } finally {
            Recte.events().unsubscribe(AttackEvent.class, onAttack);
        }

        assertEquals(Collections.singletonList("true 1.5 64.0 -2.5"), SAVED.attacks);
        assertTrue(BOUND.attacks.isEmpty());
        assertEquals(Collections.singletonList("true 1.5 64.0 -2.5, module attacks 1"), events);
    }

    @Test
    void postsEventsAfterEnabledModulesHandledTheHook() {
        BOUND.setEnabled(false);
        BOUND.keybind().set(Keys.A);
        int savedTicks = SAVED.ticks;
        int savedFrames = SAVED.frames;
        int boundTicks = BOUND.ticks;
        List<String> events = new ArrayList<String>();
        Consumer<TickEvent> onTick = event -> events.add("tick, module ticks " + (SAVED.ticks - savedTicks));
        Consumer<HudRenderEvent> onHud = event -> {
            assertSame(RENDERER, event.renderer());
            events.add("hud " + event.partialTicks() + " " + event.width() + "x" + event.height()
                    + ", module frames " + (SAVED.frames - savedFrames));
        };
        Consumer<KeyEvent> onKey = event -> events.add("key " + Keys.name(event.key()) + " " + event.isPressed()
                + ", bound module on " + BOUND.isEnabled());
        Recte.events().subscribe(TickEvent.class, onTick);
        Recte.events().subscribe(HudRenderEvent.class, onHud);
        Recte.events().subscribe(KeyEvent.class, onKey);
        try {
            Recte.onTick();
            Recte.onHudRender(RENDERER, 0.5f, 320, 240);
            Recte.onKey(Keys.A, true);
            Recte.onKey(Keys.A, false);
            Recte.onKey(Keys.NONE, true);
        } finally {
            Recte.events().unsubscribe(TickEvent.class, onTick);
            Recte.events().unsubscribe(HudRenderEvent.class, onHud);
            Recte.events().unsubscribe(KeyEvent.class, onKey);
        }

        assertEquals(Arrays.asList("tick, module ticks 1", "hud 0.5 320x240, module frames 1",
                "key A true, bound module on true", "key A false, bound module on true"), events);
        assertEquals(boundTicks, BOUND.ticks);
    }

    @Test
    void shutdownSavesTheConfig() throws IOException {
        Path file = configDir.resolve("config.json");
        Files.deleteIfExists(file);
        BOUND.keybind().set(Keys.V);

        Recte.shutdown();

        JsonObject modules = new JsonParser().parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8))
                .getAsJsonObject().getAsJsonObject("modules");
        assertTrue(modules.getAsJsonObject("Recte Test Saved").get("enabled").getAsBoolean());
        assertEquals("V", modules.getAsJsonObject("Recte Test Bound").get("keybind").getAsString());
    }

    private static final class CountingModule extends Module {
        int ticks;
        int frames;
        final List<String> attacks = new ArrayList<String>();

        CountingModule(String name) {
            super(name, "", Category.VISUALS);
        }

        @Override
        public void onTick() {
            ticks++;
        }

        @Override
        public void onHudRender(Renderer renderer, float partialTicks, int width, int height) {
            frames++;
        }

        @Override
        public void onAttack(boolean targetIsPlayer, double x, double y, double z) {
            attacks.add(targetIsPlayer + " " + x + " " + y + " " + z);
        }
    }

    private static final class TestPlatform implements Platform {
        private final Path configDir;

        TestPlatform(Path configDir) {
            this.configDir = configDir;
        }

        @Override
        public String minecraftVersion() {
            return "test";
        }

        @Override
        public Path configDir() {
            return configDir;
        }

        @Override
        public Fonts fonts() {
            throw new UnsupportedOperationException("No fonts in common tests");
        }

        @Override
        public Textures textures() {
            throw new UnsupportedOperationException("No textures in common tests");
        }

        @Override
        public Input input() {
            throw new UnsupportedOperationException("No input in common tests");
        }

        @Override
        public ScreenBridge screens() {
            throw new UnsupportedOperationException("No screens in common tests");
        }

        @Override
        public int fps() {
            return 0;
        }

        @Override
        public float guiScale() {
            return 2f;
        }

        @Override
        public int clickGuiKey() {
            return Keys.RIGHT_SHIFT;
        }
    }
}
