package cc.recte.gui.click;

import cc.recte.Recte;
import cc.recte.config.Config;
import cc.recte.gui.UiScreen;
import cc.recte.gui.anim.Animation;
import cc.recte.gui.anim.Easing;
import cc.recte.gui.menu.MenuBackdrop;
import cc.recte.gui.profile.CosmeticPreset;
import cc.recte.gui.profile.Profiles;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Shapes;
import cc.recte.gui.widget.GuiSounds;
import cc.recte.gui.widget.ScrollContainer;
import cc.recte.gui.widget.TextField;
import cc.recte.gui.widget.Toggle;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.ModuleManager;
import cc.recte.module.impl.overlay.HudEditorScreen;
import cc.recte.platform.FontRole;
import cc.recte.platform.Keys;
import cc.recte.platform.Platform;
import cc.recte.platform.Renderer;
import cc.recte.platform.Texture;
import cc.recte.theme.Colors;
import cc.recte.theme.InterfacePreferences;
import cc.recte.theme.Theme;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * The reference client's module GUI: a sidebar with Favorites and a tab per category over the Editor and Configs
 * entries, a searchable grid of module cards, and an inspector for the selected module's settings. The footer holds
 * the Recte Preset switch, the active profile and the help line. It fades and grows in on open and plays that
 * backwards on close. The selected tab and list scroll are kept in the config.
 */
public final class ClickGuiScreen extends UiScreen {
    /** The reference's default interface scale: 80% of what GUI scale 2 would show. */
    private static final float UNIT_SCALE = 0.8f;
    private static final String STATE_TAB = "tab";
    private static final String STATE_FAVORITES_TAB = "FAVORITES";
    private static final String STATE_SCROLL = "scroll";
    private static final String ICONS = "textures/gui/icons/";
    private static final String PRESET_HELP =
            "Purple cosmetic preset. Off restores your previous choices; your theme stays saved.";
    private static final Logger LOGGER = LogManager.getLogger(ClickGuiScreen.class);
    /** The reference's blur strength per level 1 to 4, before its extra pass from level 3. */
    private static final float[] BLUR_KERNEL = {0.6f, 1.0f, 1.4f, 1.8f};

    private final Platform platform;
    private final Config config;
    private final ModuleManager modules;
    private final TextField search;
    private final Inspector inspector;
    private final ScrollContainer list = new ScrollContainer(Theme.SCROLL_STEP);
    private final Map<Module, ModuleCard> cardsByModule = new HashMap<Module, ModuleCard>();
    private final List<ModuleCard> cards = new ArrayList<ModuleCard>();
    private final List<NavItem> moduleTabs = new ArrayList<NavItem>();
    private final List<NavItem> destinations = new ArrayList<NavItem>();
    private final Favorites favorites;
    private final CosmeticPreset preset;
    private final Profiles profiles;
    private final ConfigsPage configsPage;
    private final InterfacePreferences preferences;
    private final SettingsPage settingsPage;
    private final Texture starIcon;
    private final Texture starFilledIcon;
    private final Animation openness = new Animation(0.0);
    private final Animation inspectorProgress = new Animation(0.0);
    private final Animation tabFade = new Animation(1.0);
    private final Animation presetHover = new Animation(0.0);
    private final Animation presetSwitch;
    private Category tab = Category.VISUALS;
    private boolean favoritesOpen;
    /** The page shown in place of the module list, or null while the list shows. */
    private Page page;
    /** Shown in the help line until the GUI closes, as the reference shows "Join a world to edit the HUD.". */
    private String warning = "";
    private Module selected;
    private boolean opened;
    private boolean closing;
    private float scale = UNIT_SCALE;
    private int unitsWide;
    private int unitsHigh;
    private ClickGuiLayout layout;
    // The open effect of the last frame, for mapping input between frames.
    private float pivotX;
    private float pivotY;
    private Entrance entrance = Entrance.of("Fade", 1.0);
    /** Set once the platform turns out to have no blur yet, so it is not asked again this session. */
    private boolean blurUnsupported;
    /** The list scroll to restore once the first frame has sized the list; negative when there is none. */
    private float savedScroll = -1f;
    /** Set when a key ended a widget's capture, such as a keybind taking it: that key's character must not leak. */
    private boolean dropNextCharacter;

    public ClickGuiScreen() {
        this(Recte.platform(), Recte.config(), Recte.modules());
    }

    ClickGuiScreen(Platform platform, Config config, ModuleManager modules) {
        this.platform = platform;
        this.config = config;
        this.modules = modules;
        search = new TextField(platform.input(), platform.fonts(), "Search modules...", true, 256);
        search.setOnChange(query -> showCards());
        inspector = new Inspector(platform.input(), platform.fonts(), this::closeInspector);
        preferences = new InterfacePreferences(config);
        Theme.apply(preferences, System.currentTimeMillis());
        settingsPage = new SettingsPage(preferences, platform.input(), platform.fonts());
        favorites = new Favorites(config);
        preset = new CosmeticPreset(config, modules);
        profiles = new Profiles(platform.configDir().resolve("profiles"), config, modules, preset);
        configsPage = new ConfigsPage(profiles, platform.input(), platform.fonts());
        starIcon = icon("star");
        starFilledIcon = icon("star-filled");
        presetSwitch = new Animation(preset.isOn() ? 1.0 : 0.0);
        moduleTabs.add(new NavItem("Favorites", starIcon, () -> openTab(tab, true),
                () -> page == null && favoritesOpen));
        for (Category category : Category.values()) {
            Texture categoryIcon = icon(category == Category.COSMETICS ? "paintbrush" : "eye");
            moduleTabs.add(new NavItem(category.displayName(), categoryIcon, () -> openTab(category, false),
                    () -> page == null && !favoritesOpen && tab == category));
        }
        destinations.add(new NavItem("Editor", icon("panels-top-left"), this::openHudEditor, () -> false));
        destinations.add(new NavItem("Configs", icon("folder"), () -> openPage(configsPage),
                () -> page == configsPage));
        destinations.add(new NavItem("Settings", icon("settings"), () -> openPage(settingsPage),
                () -> page == settingsPage));
        JsonObject state = config.gui();
        JsonElement savedTab = state.get(STATE_TAB);
        favoritesOpen = savedTab != null && savedTab.isJsonPrimitive()
                && STATE_FAVORITES_TAB.equals(savedTab.getAsString());
        tab = savedTab(savedTab);
        showCards();
        JsonElement scroll = state.get(STATE_SCROLL);
        if (scroll != null && scroll.isJsonPrimitive() && scroll.getAsJsonPrimitive().isNumber()) {
            savedScroll = scroll.getAsFloat();
        }
    }

    private static Category savedTab(JsonElement saved) {
        if (saved != null && saved.isJsonPrimitive() && saved.getAsJsonPrimitive().isString()) {
            for (Category category : Category.values()) {
                if (category.name().equals(saved.getAsString())) {
                    return category;
                }
            }
        }
        return Category.VISUALS;
    }

    @Override
    protected void init() {
        float guiScale = platform.guiScale();
        float framebufferWidth = width * guiScale;
        float framebufferHeight = height * guiScale;
        float unit = unitPixels(framebufferWidth, framebufferHeight, preferences.scale.floatValue());
        scale = unit / guiScale;
        unitsWide = (int) Math.ceil(framebufferWidth / unit);
        unitsHigh = (int) Math.ceil(framebufferHeight / unit);
        if (!opened) {
            opened = true;
            openness.animateTo(1.0, Theme.OPEN_MS);
            GuiSounds.use(platform, preferences.sounds::isOn);
            GuiSounds.play(GuiSounds.Sound.OPEN);
        }
    }

    /**
     * Framebuffer pixels per unit, whatever the GUI scale: 80% of what GUI scale 2 gives (GUI scale 1 on windows
     * under 640 by 480). Windows a little too narrow for the inspector panel get exactly enough units for it. The
     * ClickUI scale multiplies that; above 100% it stops where the screen is 640 by 360 units, as the reference
     * limits it by the window size.
     */
    static float unitPixels(float framebufferWidth, float framebufferHeight, float sizeScale) {
        float unit = (framebufferWidth >= 640f && framebufferHeight >= 480f ? 2f : 1f) * UNIT_SCALE;
        float wideUnit = framebufferWidth / ClickGuiLayout.WIDE_MIN_WIDTH;
        if (Math.ceil(framebufferWidth / unit) < ClickGuiLayout.WIDE_MIN_WIDTH && wideUnit >= 1.5f && wideUnit < unit) {
            unit = wideUnit;
        }
        float scaled = unit * sizeScale;
        if (sizeScale > 1f) {
            scaled = Math.min(scaled, Math.max(unit, Math.min(framebufferWidth / 640f, framebufferHeight / 360f)));
        }
        return scaled;
    }

    private Texture icon(String name) {
        return platform.textures().get(ICONS + name + ".png");
    }

    /** Rebuilds the list from the top. */
    private void showCards() {
        refreshCards();
        list.snapTo(0f);
    }

    /**
     * The modules the list shows: every match while searching, the starred ones on Favorites, otherwise the tab's
     * with starred ones first, each group in registration order.
     */
    private void refreshCards() {
        String query = search.text();
        List<Module> shown;
        if (!query.trim().isEmpty()) {
            shown = search(modules.all(), query);
        } else if (favoritesOpen) {
            shown = favorites.of(modules.all());
        } else {
            shown = favorites.firstIn(modules.byCategory(tab));
        }
        cards.clear();
        for (Module module : shown) {
            ModuleCard card = cardsByModule.get(module);
            if (card == null) {
                card = new ModuleCard(module, favorites, starIcon, starFilledIcon, () -> select(module),
                        this::refreshCards);
                cardsByModule.put(module, card);
            }
            card.subtitle = query.trim().isEmpty() ? "" : module.category().displayName();
            cards.add(card);
        }
    }

    /**
     * Modules whose name, search aliases or description contain every word of the query, ignoring case; those whose
     * name or aliases hold every word come first. Otherwise in the given order.
     */
    static List<Module> search(List<Module> modules, String query) {
        String[] words = query.trim().toLowerCase(Locale.ROOT).split("\\s+");
        List<Module> byName = new ArrayList<Module>();
        List<Module> byDescription = new ArrayList<Module>();
        for (Module module : modules) {
            StringBuilder names = new StringBuilder(module.name());
            for (String alias : module.searchAliases()) {
                names.append('\n').append(alias);
            }
            String name = names.toString().toLowerCase(Locale.ROOT);
            String description = module.description().toLowerCase(Locale.ROOT);
            boolean inName = true;
            boolean anywhere = true;
            for (String word : words) {
                inName &= name.contains(word);
                anywhere &= name.contains(word) || description.contains(word);
            }
            if (inName) {
                byName.add(module);
            } else if (anywhere) {
                byDescription.add(module);
            }
        }
        byName.addAll(byDescription);
        return byName;
    }

    private void select(Module module) {
        if (module != selected) {
            inspector.blur();
            inspector.closePopup();
            inspector.show(module);
            selected = module;
            GuiSounds.play(GuiSounds.Sound.SETTINGS_OPEN);
        }
    }

    private void deselect() {
        inspector.blur();
        inspector.closePopup();
        selected = null;
    }

    /** Closing the module page on purpose, by its cross or Escape, as against leaving it for another tab. */
    private void closeInspector() {
        if (selected != null) {
            GuiSounds.play(GuiSounds.Sound.SETTINGS_CLOSE);
        }
        deselect();
    }

    private void openTab(Category category, boolean favoritesTab) {
        if (page == null && category == tab && favoritesTab == favoritesOpen && search.text().isEmpty()) {
            return;
        }
        GuiSounds.play(GuiSounds.Sound.CATEGORY);
        leavePage();
        tab = category;
        favoritesOpen = favoritesTab;
        search.setText("");
        search.blur();
        deselect();
        showCards();
        fadeIn();
    }

    private void openPage(Page next) {
        if (page == next) {
            return;
        }
        GuiSounds.play(GuiSounds.Sound.CATEGORY);
        leavePage();
        search.blur();
        deselect();
        page = next;
        next.enter();
        fadeIn();
    }

    private void leavePage() {
        if (page != null) {
            page.leave();
            page = null;
        }
    }

    private void fadeIn() {
        tabFade.snap(0.0);
        tabFade.animateTo(1.0, Theme.TAB_MS);
    }

    /** The reference opens the HUD editor from here, and only in a world. */
    private void openHudEditor() {
        if (!platform.screens().isInWorld()) {
            warning = "Join a world to edit the HUD.";
            return;
        }
        HudEditorScreen.open();
    }

    private void startClosing() {
        if (!closing) {
            GuiSounds.play(GuiSounds.Sound.CLOSE);
        }
        closing = true;
        search.blur();
        inspector.blur();
        inspector.closePopup();
    }

    @Override
    public void render(Renderer renderer, float mouseX, float mouseY, float partialTicks) {
        Theme.apply(preferences, System.currentTimeMillis());
        double open = openness.animateTo(closing ? 0.0 : 1.0, Theme.OPEN_MS);
        if (closing && openness.isDone()) {
            platform.screens().close();
            return;
        }
        Canvas canvas = new Canvas(renderer, platform.fonts());
        boolean inWorld = platform.screens().isInWorld();
        if (inWorld) {
            renderWorldBackdrop(canvas, open);
        } else {
            MenuBackdrop.render(canvas, width, height, false);
        }
        double inspectorShown = inspectorProgress.animateTo(selected != null ? 1.0 : 0.0, Theme.INSPECTOR_MS);
        layout = ClickGuiLayout.calculate(unitsWide, unitsHigh, inspectorShown);
        pivotX = layout.left + layout.width / 2f;
        pivotY = layout.top + layout.height / 2f;
        entrance = Entrance.of(preferences.open.get(), open);
        float unitMouseX = toUnitsX(mouseX);
        float unitMouseY = toUnitsY(mouseY);

        canvas.pushTransform();
        canvas.scale(scale, scale);
        canvas.translate(pivotX, pivotY + entrance.dropY);
        canvas.scale(entrance.scaleX, entrance.scaleY);
        canvas.translate(-pivotX, -pivotY);
        canvas.pushOpacity(open);
        if (closing) {
            unitMouseX = unitMouseY = -1f;
        }
        if (inWorld && preferences.blurArea.is("Window")) {
            blur(canvas, layout.left, layout.top, layout.width, layout.height, Theme.RADIUS_WINDOW);
            blur(canvas, layout.sidebarX(), layout.top, ClickGuiLayout.SIDEBAR_WIDTH, layout.height,
                    Theme.RADIUS_WINDOW);
            if (layout.wide && inspectorShown > 0.001) {
                blur(canvas, layout.inspectorX, layout.top, ClickGuiLayout.INSPECTOR_WIDTH, layout.height,
                        Theme.RADIUS_WINDOW);
            }
        }
        if (Theme.accentGlow) {
            // The reference's breathing halo: its alpha swings by 0.05 at 1.6 radians a second.
            double breathing = 0.5 + 0.5 * Math.sin(1.6 * System.nanoTime() / 1e9);
            int glow = Colors.withAlpha(Theme.accent(), (0.12 + 0.05 * breathing) * Theme.ACCENT_SATURATION);
            Shapes.glow(canvas, layout.left, layout.top, layout.width, layout.height, Theme.RADIUS_WINDOW, 14f, glow,
                    glow);
        }
        Shapes.panel(canvas, layout.left, layout.top, layout.width, layout.height);
        if (page == null) {
            search.setBounds(layout.contentX, layout.top + 12, layout.right - layout.contentX, 26f);
            search.render(canvas, unitMouseX, unitMouseY);
            boolean listInWindow = layout.wide || inspectorShown < 0.999;
            if (listInWindow) {
                canvas.pushOpacity(layout.wide ? 1.0 : 1.0 - inspectorShown);
                renderList(canvas, unitMouseX, unitMouseY, !layout.wide && selected != null);
                canvas.popOpacity();
            }
            renderInspector(canvas, inspectorShown, unitMouseX, unitMouseY);
        } else {
            canvas.pushOpacity(tabFade.animateTo(1.0, Theme.TAB_MS));
            page.render(canvas, layout.contentX, layout.top + 12, layout.right, layout.bottom, unitMouseX, unitMouseY);
            canvas.popOpacity();
        }
        renderFooter(canvas, unitMouseX, unitMouseY);
        renderSidebar(canvas, unitMouseX, unitMouseY);
        if (entrance.flash > 0.001) {
            canvas.roundedRect(layout.left, layout.top, layout.width, layout.height, Theme.RADIUS_WINDOW,
                    Colors.withAlpha(0xFFFFFFFF, entrance.flash));
        }
        canvas.popOpacity();
        canvas.popTransform();
    }

    /** In a world: the world blurred when the blur covers everything, then the chosen backdrop over it. */
    private void renderWorldBackdrop(Canvas canvas, double open) {
        if (preferences.blurArea.is("Everywhere")) {
            blur(canvas, 0f, 0f, width, height, 0f);
        }
        if (preferences.backdrop.is("None")) {
            return;
        }
        int dim = Colors.withAlpha(0xFF000000, preferences.dim.get());
        if (preferences.backdrop.is("Dim")) {
            canvas.rect(0f, 0f, width, height, Colors.multiplyAlpha(dim, open));
            return;
        }
        int bottom = Colors.lerp(dim, Colors.withAlpha(Theme.accent(), 0.5), 0.35);
        canvas.verticalGradient(0f, 0f, width, height, Colors.multiplyAlpha(dim, open),
                Colors.multiplyAlpha(bottom, open));
    }

    private void blur(Canvas canvas, float x, float y, float regionWidth, float regionHeight, float cornerRadius) {
        int level = preferences.blur.intValue();
        if (level <= 0 || blurUnsupported) {
            return;
        }
        try {
            canvas.blurBehind(x, y, regionWidth, regionHeight, cornerRadius, blurRadius(level));
        } catch (UnsupportedOperationException e) {
            // Versions whose adapter cannot blur yet throw this; asking again every frame would only repeat it.
            blurUnsupported = true;
            LOGGER.info("World blur is off for this session: {}", e.getMessage());
        }
    }

    /** GUI pixels for a blur level of 1 to 4; levels 3 and 4 add the reference's extra pass, about 1.4 times wider. */
    static float blurRadius(int level) {
        float radius = 4f * BLUR_KERNEL[Math.min(level, BLUR_KERNEL.length) - 1];
        return level >= 3 ? radius * 1.41f : radius;
    }

    private float toUnitsX(float guiX) {
        return (guiX / scale - pivotX) / entrance.scaleX + pivotX;
    }

    private float toUnitsY(float guiY) {
        return (guiY / scale - pivotY - entrance.dropY) / entrance.scaleY + pivotY;
    }

    /**
     * How the window stands while it opens, and backwards while it closes, at {@code progress} 0 to 1: a scale about
     * its middle, a drop, and for CRT a white flash, as the reference's open animations.
     */
    static final class Entrance {
        final float scaleX;
        final float scaleY;
        final float dropY;
        final double flash;

        private Entrance(float scaleX, float scaleY, float dropY, double flash) {
            this.scaleX = scaleX;
            this.scaleY = scaleY;
            this.dropY = dropY;
            this.flash = flash;
        }

        static Entrance of(String style, double progress) {
            float p = (float) Math.max(0.0, Math.min(1.0, progress));
            if ("Slide".equals(style)) {
                return new Entrance(1f, 1f, Math.round(8f * (1f - p)), 0.0);
            }
            if ("Pop".equals(style)) {
                float scale = 0.9f + 0.1f * (float) Easing.BACK_OUT.apply(p);
                return new Entrance(scale, scale, 13f * (1f - p), 0.0);
            }
            if ("Zoom".equals(style)) {
                float scale = 0.55f + 0.45f * p;
                return new Entrance(scale, scale, 0f, 0.0);
            }
            if ("CRT".equals(style)) {
                float across = (float) Easing.CUBIC_OUT.apply(Math.min(1f, p / 0.4f));
                float down = (float) Easing.CUBIC_OUT.apply(Math.max(0f, Math.min(1f, (p - 0.35f) / 0.65f)));
                return new Entrance(Math.max(0.003f, across), 0.01f + 0.99f * down, 0f, (1.0 - down) * 0.85);
            }
            float scale = 0.5f + 0.5f * p;
            return new Entrance(scale, scale, 0f, 0.0);
        }
    }

    private void renderList(Canvas canvas, float mouseX, float mouseY, boolean covered) {
        float viewTop = layout.bodyTop - 4f;
        list.setBounds(layout.contentX - 6f, viewTop, layout.right - layout.contentX + 6f, layout.bottom - viewTop);
        list.setContentHeight(7f + layout.gridHeight(cards.size()));
        if (savedScroll >= 0f) {
            list.snapTo(savedScroll);
            savedScroll = -1f;
        }
        double fade = tabFade.animateTo(1.0, Theme.TAB_MS);
        float listLeft = layout.contentX - Math.round(12.0 * (1.0 - fade));
        float offset = list.offset();
        int columns = layout.columns();
        int cardWidth = layout.cardWidth();
        boolean hoverable = !covered && list.contains(mouseX, mouseY) && !inspector.hasPopup();
        canvas.pushOpacity(0.35 + 0.65 * fade);
        list.beginClip(canvas);
        for (int i = 0; i < cards.size(); i++) {
            ModuleCard card = cards.get(i);
            card.selected = card.module == selected;
            float cardY = layout.bodyTop + 3f + i / columns * ClickGuiLayout.CARD_PITCH - offset;
            card.setBounds(listLeft + i % columns * (cardWidth + ClickGuiLayout.CARD_GAP), cardY, cardWidth,
                    ClickGuiLayout.CARD_HEIGHT);
            if (cardY + ClickGuiLayout.CARD_HEIGHT + 12f >= viewTop && cardY - 12f <= layout.bottom) {
                card.render(canvas, hoverable ? mouseX : -1f, hoverable ? mouseY : -1f);
            }
        }
        if (cards.isEmpty()) {
            String empty = !search.text().trim().isEmpty() ? "No matches"
                    : favoritesOpen ? "Star a module to add it here." : "No modules in this tab.";
            canvas.text(FontRole.UI_MEDIUM, empty, layout.contentX + 8f, layout.bodyTop + 12f, Theme.TEXT_SECONDARY);
        }
        list.endClip(canvas, layout.right - 3f);
        canvas.popOpacity();
    }

    /** The inspector's left and right edges and body top and bottom this frame. */
    private float[] inspectorBounds(double shown) {
        if (layout.wide) {
            return new float[]{layout.inspectorX, layout.inspectorRight(), layout.top + 12, layout.top + layout.height - 10};
        }
        float slide = Math.round(12.0 * (1.0 - shown));
        return new float[]{layout.contentX + slide, layout.right + slide, layout.bodyTop, layout.bottom};
    }

    private void renderInspector(Canvas canvas, double shown, float mouseX, float mouseY) {
        if (shown < 0.001 || inspector.module() == null) {
            return;
        }
        float[] bounds = inspectorBounds(shown);
        canvas.pushOpacity(shown);
        if (layout.wide) {
            Shapes.panel(canvas, layout.inspectorX, layout.top, ClickGuiLayout.INSPECTOR_WIDTH, layout.height);
        } else {
            float cardX = bounds[0] - 6f;
            float cardY = bounds[2] - 4f;
            float cardWidth = bounds[1] - bounds[0] + 12f;
            float cardHeight = bounds[3] - bounds[2] + 8f;
            canvas.roundedRect(cardX, cardY, cardWidth, cardHeight, Theme.RADIUS_POPUP, Colors.withAlpha(Theme.TEXT, 0.045));
            canvas.roundedOutline(cardX, cardY, cardWidth, cardHeight, Theme.RADIUS_POPUP, 1f, Theme.RIM_TOP);
        }
        boolean live = selected != null && shown > 0.2;
        inspector.render(canvas, bounds[0], bounds[1], bounds[2], bounds[3], live ? mouseX : -1f, live ? mouseY : -1f);
        canvas.popOpacity();
    }

    private float presetX() {
        return layout.left + 8f;
    }

    private float presetWidth() {
        return Math.min(108f, (layout.width - 26f) / 2f);
    }

    private boolean inPreset(float pointX, float pointY) {
        return pointX >= presetX() && pointX < presetX() + presetWidth() && pointY >= layout.bottom + 6f
                && pointY < layout.bottom + 26f;
    }

    /** The reference's footer: the preset switch and the active profile above the help line. */
    private void renderFooter(Canvas canvas, float mouseX, float mouseY) {
        float presetY = layout.bottom + 6f;
        boolean overPreset = inPreset(mouseX, mouseY);
        double hovered = presetHover.animateTo(overPreset ? 1.0 : 0.0, Theme.HOVER_MS);
        if (hovered > 0.001) {
            canvas.roundedRect(presetX(), presetY, presetWidth(), 20f, Theme.RADIUS_CONTROL,
                    Colors.withAlpha(Theme.TEXT, 0.065 * 0.6 * hovered));
        }
        canvas.text(FontRole.UI_MEDIUM, canvas.ellipsize(FontRole.UI_MEDIUM, CosmeticPreset.NAME, presetWidth() - 42f),
                presetX() + 8f, presetY + (20f - canvas.lineHeight(FontRole.UI_MEDIUM)) / 2f, Theme.TEXT);
        Toggle.paintSwitch(canvas, presetX() + presetWidth() - 32f, presetY + (20f - Toggle.SWITCH_HEIGHT) / 2f,
                presetSwitch.animateTo(preset.isOn() ? 1.0 : 0.0, Theme.SWITCH_MS));
        float profileX = presetX() + presetWidth() + 12f;
        canvas.text(FontRole.UI_HELP, canvas.ellipsize(FontRole.UI_HELP, "Profile: " + profiles.active(),
                Math.max(1f, layout.left + layout.width - 12f - profileX)), profileX, layout.bottom + 12f,
                Theme.TEXT_SECONDARY);

        String help;
        int ink = Theme.TEXT_SECONDARY;
        if (!warning.isEmpty()) {
            help = warning;
            ink = Theme.DANGER;
        } else if (overPreset) {
            help = PRESET_HELP;
        } else if (page != null) {
            help = page.help(mouseX, mouseY);
            ink = page.helpIsError() ? Theme.DANGER : ink;
        } else {
            help = moduleHelp(mouseX, mouseY);
        }
        canvas.text(FontRole.UI_HELP, canvas.ellipsize(FontRole.UI_HELP, help, Math.max(1f, layout.width - 24f)),
                layout.left + 12f, layout.bottom + 31f, ink);
    }

    private String moduleHelp(float mouseX, float mouseY) {
        String help = "";
        if (selected != null && inspectorProgress.value() > 0.2) {
            help = inspector.help(mouseX, mouseY);
        }
        if (help.isEmpty() && (layout.wide || selected == null) && list.contains(mouseX, mouseY)) {
            for (ModuleCard card : cards) {
                if (card.contains(mouseX, mouseY)) {
                    return card.help();
                }
            }
        }
        return help;
    }

    private void renderSidebar(Canvas canvas, float mouseX, float mouseY) {
        float sideX = layout.sidebarX();
        Shapes.panel(canvas, sideX, layout.top, ClickGuiLayout.SIDEBAR_WIDTH, layout.height);
        canvas.texture(platform.textures().get("textures/logo.png"), sideX + 14f, layout.top + 14f, 20f, 20f, 0xFFFFFFFF);
        float brandTop = layout.top + 13f;
        canvas.text(FontRole.UI_BRAND, canvas.ellipsize(FontRole.UI_BRAND, Recte.NAME, ClickGuiLayout.SIDEBAR_WIDTH - 52f),
                sideX + 42f, brandTop, Theme.TEXT);
        canvas.text(FontRole.UI_HELP, canvas.ellipsize(FontRole.UI_HELP, "Minecraft " + platform.minecraftVersion(),
                ClickGuiLayout.SIDEBAR_WIDTH - 52f), sideX + 42f, brandTop + canvas.lineHeight(FontRole.UI_BRAND),
                Theme.TEXT_MUTED);
        canvas.rect(sideX + 10f, layout.top + 45f, 104f, 1f, Theme.RIM_BOTTOM);

        // One empty slot between the module tabs and the other destinations, as the reference spaces its groups.
        int pitch = layout.navigationPitch(moduleTabs.size() + destinations.size() + 1);
        float itemHeight = Math.min(24, pitch - 2);
        float slotY = layout.navigationTop();
        for (NavItem item : moduleTabs) {
            item.render(canvas, sideX + 8f, slotY + (pitch - itemHeight) / 2f, 108f, itemHeight, mouseX, mouseY);
            slotY += pitch;
        }
        slotY += pitch;
        for (NavItem item : destinations) {
            item.render(canvas, sideX + 8f, slotY + (pitch - itemHeight) / 2f, 108f, itemHeight, mouseX, mouseY);
            slotY += pitch;
        }
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (closing || layout == null) {
            return true;
        }
        float x = toUnitsX(mouseX);
        float y = toUnitsY(mouseY);
        boolean inspectorLive = selected != null && inspectorProgress.value() > 0.2;
        if (inspectorLive && inspector.hasPopup()) {
            return inspector.mouseClicked(x, y, button);
        }
        if (button == 0) {
            for (NavItem item : moduleTabs) {
                if (item.contains(x, y)) {
                    item.press();
                    return true;
                }
            }
            for (NavItem item : destinations) {
                if (item.contains(x, y)) {
                    item.press();
                    return true;
                }
            }
            if (inPreset(x, y)) {
                preset.toggle();
                return true;
            }
        }
        if (page != null) {
            return page.mouseClicked(x, y, button);
        }
        if (search.mouseClicked(x, y, button)) {
            inspector.blur();
            return true;
        }
        if (inspectorLive) {
            float[] bounds = inspectorBounds(inspectorProgress.value());
            boolean inInspector = layout.wide
                    ? x >= layout.inspectorX && x < layout.inspectorRight() && y >= layout.top && y < layout.top + layout.height
                    : x >= layout.left && x < layout.left + layout.width && y >= bounds[2] - 4f && y < bounds[3] + 4f;
            if (inInspector) {
                inspector.mouseClicked(x, y, button);
                return true;
            }
            inspector.blur();
        }
        if ((layout.wide || selected == null) && list.contains(x, y)) {
            for (ModuleCard card : cards) {
                if (card.mouseClicked(x, y, button)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseReleased(float mouseX, float mouseY, int button) {
        float x = toUnitsX(mouseX);
        float y = toUnitsY(mouseY);
        search.mouseReleased(x, y, button);
        inspector.mouseReleased(x, y, button);
        if (page != null) {
            page.mouseReleased(x, y, button);
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, float amount) {
        if (closing || layout == null) {
            return true;
        }
        float x = toUnitsX(mouseX);
        float y = toUnitsY(mouseY);
        if (page != null) {
            return page.mouseScrolled(x, y, amount);
        }
        if (selected != null && inspectorProgress.value() > 0.2 && inspector.mouseScrolled(x, y, amount)) {
            return true;
        }
        return (layout.wide || selected == null) && list.mouseScrolled(x, y, amount);
    }

    /**
     * Escape undoes one thing at a time, as in the reference: an open popup (or a widget holding the keyboard),
     * then an active search, focused or not, then the selected module, then the GUI itself.
     */
    @Override
    public boolean keyPressed(int key) {
        if (closing) {
            return true;
        }
        dropNextCharacter = false;
        int clickGuiKey = platform.clickGuiKey();
        if (page != null) {
            if (page.keyPressed(key)) {
                return true;
            }
            if (key == Keys.ESCAPE || clickGuiKey != Keys.NONE && key == clickGuiKey) {
                startClosing();
                return true;
            }
            return false;
        }
        boolean capturing = inspector.capturesKeyboard();
        if (selected != null && inspector.keyPressed(key)) {
            dropNextCharacter = capturing && !inspector.capturesKeyboard();
            return true;
        }
        if (key == Keys.ESCAPE) {
            if (search.isFocused() || !search.text().isEmpty()) {
                search.setText("");
                search.blur();
                showCards();
            } else if (selected != null) {
                closeInspector();
            } else {
                startClosing();
            }
            return true;
        }
        if (search.isFocused()) {
            search.keyPressed(key);
            return true;
        }
        if (clickGuiKey != Keys.NONE && key == clickGuiKey && !inspector.capturesKeyboard()) {
            startClosing();
            return true;
        }
        return false;
    }

    /** A character typed while nothing else has the keyboard starts a search. */
    @Override
    public boolean charTyped(char character) {
        if (closing) {
            return true;
        }
        if (dropNextCharacter) {
            dropNextCharacter = false;
            return true;
        }
        if (page != null) {
            return page.charTyped(character);
        }
        if (selected != null && inspector.capturesKeyboard()) {
            return inspector.charTyped(character);
        }
        if (!search.isFocused() && character > ' ' && character != 127) {
            search.focus();
        }
        return search.charTyped(character);
    }

    @Override
    public void removed() {
        JsonObject state = config.gui();
        state.addProperty(STATE_TAB, favoritesOpen ? STATE_FAVORITES_TAB : tab.name());
        state.addProperty(STATE_SCROLL, list.target());
        config.markDirty();
    }

    /** A sidebar entry: its icon and name, a hover wash, a glass pill while selected, a flash when pressed. */
    private static final class NavItem {
        private final String label;
        private final Texture icon;
        private final Runnable action;
        private final BooleanSupplier selected;
        private final Animation hover = new Animation(0.0);
        private final Animation selection = new Animation(0.0);
        private final Animation flash = new Animation(0.0);
        private float x;
        private float y;
        private float width;
        private float height;

        NavItem(String label, Texture icon, Runnable action, BooleanSupplier selected) {
            this.label = label;
            this.icon = icon;
            this.action = action;
            this.selected = selected;
        }

        boolean contains(float pointX, float pointY) {
            return pointX >= x && pointX < x + width && pointY >= y && pointY < y + height;
        }

        void press() {
            flash.snap(1.0);
            action.run();
        }

        void render(Canvas canvas, float itemX, float itemY, float itemWidth, float itemHeight, float mouseX,
                    float mouseY) {
            boolean chosenNow = selected.getAsBoolean();
            x = itemX;
            y = itemY;
            width = itemWidth;
            height = itemHeight;
            double hovered = hover.animateTo(contains(mouseX, mouseY) ? 1.0 : 0.0, Theme.HOVER_MS);
            double chosen = selection.animateTo(chosenNow ? 1.0 : 0.0, Theme.SWITCH_MS);
            double pressed = flash.animateTo(0.0, Theme.PRESS_MS);
            if (hovered > 0.001) {
                canvas.roundedRect(x, y, width, height, Theme.RADIUS_CONTROL, Colors.withAlpha(Theme.TEXT, 0.065 * hovered));
            }
            if (chosen > 0.001) {
                canvas.pushOpacity(chosen);
                Shapes.field(canvas, x, y, width, height, chosen);
                canvas.popOpacity();
            }
            if (pressed > 0.001) {
                canvas.roundedRect(x, y, width, height, Theme.RADIUS_CONTROL, Colors.withAlpha(Theme.TEXT, 0.07 * pressed));
            }
            int ink = chosenNow ? Theme.TEXT : Colors.lerp(Theme.TEXT_SECONDARY, Theme.TEXT, hovered);
            canvas.texture(icon, x + 8f, y + (height - 12f) / 2f, 12f, 12f, ink);
            canvas.text(FontRole.UI_MEDIUM, canvas.ellipsize(FontRole.UI_MEDIUM, label, width - 33f),
                    x + 27f, y + (height - canvas.lineHeight(FontRole.UI_MEDIUM)) / 2f, ink);
        }
    }
}
