package cc.recte;

import cc.recte.config.BundledImports;
import cc.recte.config.Config;
import cc.recte.config.ProfileImport;
import cc.recte.event.AttackEvent;
import cc.recte.event.EventBus;
import cc.recte.event.HudRenderEvent;
import cc.recte.event.KeyEvent;
import cc.recte.event.TickEvent;
import cc.recte.gui.UiScreen;
import cc.recte.gui.click.ClickGuiScreen;
import cc.recte.gui.loading.LoadingScreen;
import cc.recte.gui.menu.MainMenuScreen;
import cc.recte.module.Module;
import cc.recte.module.ModuleManager;
import cc.recte.module.Modules;
import cc.recte.platform.Fonts;
import cc.recte.platform.Keys;
import cc.recte.platform.Platform;
import cc.recte.platform.Renderer;
import cc.recte.platform.Texture;
import cc.recte.theme.InterfacePreferences;
import cc.recte.theme.Theme;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * Entry points platforms call. Everything runs on Minecraft's client (render) thread unless noted.
 */
public final class Recte {
    public static final String MOD_ID = "recte";
    public static final String NAME = "Recte";

    private static final ModuleManager MODULES = new ModuleManager();
    private static final EventBus EVENTS = new EventBus();
    private static Platform platform;
    private static Config config;

    private Recte() {
    }

    /** Once, during client mod initialization and before any other method here except the loading screen. */
    public static void init(Platform platform) {
        Recte.platform = platform;
        BundledImports.extract(platform.configDir().resolve("imported"));
        Modules.registerAll(MODULES);
        // nanoTime rather than the wall clock, so a clock change cannot hold back a save.
        Path file = platform.configDir().resolve("config.json");
        boolean fresh = !Files.exists(file);
        Config loaded = new Config(file, MODULES, () -> TimeUnit.NANOSECONDS.toMillis(System.nanoTime()));
        loaded.load();
        ProfileImport.run(platform.configDir(), loaded, MODULES, fresh);
        // The click GUI re-applies the look each frame it draws; this covers the main menu and HUD before it opens.
        Theme.apply(new InterfacePreferences(loaded), System.currentTimeMillis());
        // Published only once loaded: if the file could not be read, a later shutdown must not save defaults over it.
        config = loaded;
    }

    /** True once {@link #init} has loaded the config, so mixins can skip work that needs modules or settings. */
    public static boolean isInitialized() {
        return config != null;
    }

    public static Platform platform() {
        if (platform == null) {
            throw new IllegalStateException("Recte.init has not run");
        }
        return platform;
    }

    public static ModuleManager modules() {
        return MODULES;
    }

    /** Saved module and click GUI state, loaded by {@link #init}. */
    public static Config config() {
        if (config == null) {
            throw new IllegalStateException("Recte.init has not run");
        }
        return config;
    }

    /** Tick, HUD render and key events, posted by the hooks below. */
    public static EventBus events() {
        return EVENTS;
    }

    /** Every client tick (20 per second), in menus and in game. */
    public static void onTick() {
        for (Module module : MODULES.all()) {
            if (module.isEnabled()) {
                module.onTick();
            }
        }
        EVENTS.post(new TickEvent());
        config().onTick();
    }

    /** Key press or release while no screen is open. Key is a {@link cc.recte.platform.Keys} code. */
    public static void onKey(int key, boolean pressed) {
        if (key == Keys.NONE) {
            return;
        }
        if (pressed) {
            for (Module module : MODULES.all()) {
                if (module.keybind().key() == key) {
                    module.toggle();
                }
            }
        }
        EVENTS.post(new KeyEvent(key, pressed));
    }

    /** Mouse button press or release while no screen is open. Buttons: 0 left, 1 right, 2 middle. */
    public static void onMouseButton(int button, boolean pressed) {
        for (Module module : MODULES.all()) {
            if (module.isEnabled()) {
                module.onMouseButton(button, pressed);
            }
        }
    }

    /**
     * The local player hit an entity: platforms call this from their attack hook, with the target's bounding-box
     * center, so hit effects and sounds can react.
     */
    public static void onAttack(boolean targetIsPlayer, double x, double y, double z) {
        for (Module module : MODULES.all()) {
            if (module.isEnabled()) {
                module.onAttack(targetIsPlayer, x, y, z);
            }
        }
        EVENTS.post(new AttackEvent(targetIsPlayer, x, y, z));
    }

    /** Every frame while the in-game HUD is drawn (not while it is hidden with F1). */
    public static void onHudRender(Renderer renderer, float partialTicks, int width, int height) {
        for (Module module : MODULES.all()) {
            if (module.isEnabled()) {
                module.onHudRender(renderer, partialTicks, width, height);
            }
        }
        EVENTS.post(new HudRenderEvent(renderer, partialTicks, width, height));
    }

    /** A new main menu, shown in place of Minecraft's title screen. */
    public static UiScreen createMainMenu() {
        return new MainMenuScreen();
    }

    /** A new click GUI, opened by the click GUI keybind. */
    public static UiScreen createClickGui() {
        return new ClickGuiScreen();
    }

    /**
     * Draws the loading screen while the game starts. May run before {@link #init} and on Forge's splash thread,
     * so it uses only its arguments: the platform passes fonts and the logo it loaded in the current GL context.
     * Progress runs from 0 to 1.
     */
    public static void renderLoadingScreen(Renderer renderer, Fonts fonts, Texture logo, int width, int height,
                                           float progress) {
        LoadingScreen.render(renderer, fonts, logo, width, height, progress);
    }

    /** The game is closing. */
    public static void shutdown() {
        config().save();
    }
}
