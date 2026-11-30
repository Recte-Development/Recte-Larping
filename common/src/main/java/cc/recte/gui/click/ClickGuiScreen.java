package cc.recte.gui.click;

import cc.recte.Recte;
import cc.recte.config.Config;
import cc.recte.gui.UiScreen;
import cc.recte.gui.anim.Animation;
import cc.recte.gui.menu.MenuBackdrop;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Icons;
import cc.recte.gui.render.Shapes;
import cc.recte.gui.widget.ScrollContainer;
import cc.recte.gui.widget.TextField;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.ModuleManager;
import cc.recte.platform.FontRole;
import cc.recte.platform.Keys;
import cc.recte.platform.Platform;
import cc.recte.platform.Renderer;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The reference client's module GUI: a sidebar with the Visuals and Cosmetics tabs, a searchable grid of module
 * cards, and an inspector for the selected module's settings. It fades and grows in on open and plays that
 * backwards on close. The selected tab and list scroll are kept in the config.
 */
public final class ClickGuiScreen extends UiScreen {
    /** The reference's default interface scale: 80% of what GUI scale 2 would show. */
    private static final float UNIT_SCALE = 0.8f;
    private static final String STATE_TAB = "tab";
    private static final String STATE_SCROLL = "scroll";

    private final Platform platform;
    private final Config config;
    private final ModuleManager modules;
    private final TextField search;
    private final Inspector inspector;
    private final ScrollContainer list = new ScrollContainer(Theme.SCROLL_STEP);
    private final Map<Module, ModuleCard> cardsByModule = new HashMap<Module, ModuleCard>();
    private final List<ModuleCard> cards = new ArrayList<ModuleCard>();
    private final Map<Category, NavItem> navigation = new HashMap<Category, NavItem>();
    private final Animation openness = new Animation(0.0);
    private final Animation inspectorProgress = new Animation(0.0);
    private final Animation tabFade = new Animation(1.0);
    private Category tab = Category.VISUALS;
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
    private float openScale = 1f;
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
        inspector = new Inspector(platform.input(), platform.fonts(), this::deselect);
        for (Category category : Category.values()) {
            navigation.put(category, new NavItem());
        }
        JsonObject state = config.gui();
        tab = savedTab(state.get(STATE_TAB));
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
        float unit = unitPixels(framebufferWidth, framebufferHeight);
        scale = unit / guiScale;
        unitsWide = (int) Math.ceil(framebufferWidth / unit);
        unitsHigh = (int) Math.ceil(framebufferHeight / unit);
        if (!opened) {
            opened = true;
            openness.animateTo(1.0, Theme.OPEN_MS);
        }
    }

    /**
     * Framebuffer pixels per unit, whatever the GUI scale: 80% of what GUI scale 2 gives (GUI scale 1 on windows
     * under 640 by 480). Windows a little too narrow for the inspector panel get exactly enough units for it.
     */
    static float unitPixels(float framebufferWidth, float framebufferHeight) {
        float unit = (framebufferWidth >= 640f && framebufferHeight >= 480f ? 2f : 1f) * UNIT_SCALE;
        float wideUnit = framebufferWidth / ClickGuiLayout.WIDE_MIN_WIDTH;
        if (Math.ceil(framebufferWidth / unit) < ClickGuiLayout.WIDE_MIN_WIDTH && wideUnit >= 1.5f && wideUnit < unit) {
            return wideUnit;
        }
        return unit;
    }

    /** The modules the list shows: the tab's in registration order, or every match while searching. */
    private void showCards() {
        String query = search.text();
        List<Module> shown = query.trim().isEmpty() ? modules.byCategory(tab) : search(modules.all(), query);
        cards.clear();
        for (Module module : shown) {
            ModuleCard card = cardsByModule.get(module);
            if (card == null) {
                card = new ModuleCard(module, () -> select(module));
                cardsByModule.put(module, card);
            }
            card.subtitle = query.trim().isEmpty() ? "" : module.category().displayName();
            cards.add(card);
        }
        list.snapTo(0f);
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
        }
    }

    private void deselect() {
        inspector.blur();
        inspector.closePopup();
        selected = null;
    }

    private void switchTab(Category category) {
        if (category == tab && search.text().isEmpty()) {
            return;
        }
        tab = category;
        search.setText("");
        search.blur();
        deselect();
        showCards();
        tabFade.snap(0.0);
        tabFade.animateTo(1.0, Theme.TAB_MS);
    }

    private void startClosing() {
        closing = true;
        search.blur();
        inspector.blur();
        inspector.closePopup();
    }

    @Override
    public void render(Renderer renderer, float mouseX, float mouseY, float partialTicks) {
        double open = openness.animateTo(closing ? 0.0 : 1.0, Theme.OPEN_MS);
        if (closing && openness.isDone()) {
            platform.screens().close();
            return;
        }
        Canvas canvas = new Canvas(renderer, platform.fonts());
        if (!platform.screens().isInWorld()) {
            MenuBackdrop.render(canvas, width, height, false);
        }
        double inspectorShown = inspectorProgress.animateTo(selected != null ? 1.0 : 0.0, Theme.INSPECTOR_MS);
        layout = ClickGuiLayout.calculate(unitsWide, unitsHigh, inspectorShown);
        pivotX = layout.left + layout.width / 2f;
        pivotY = layout.top + layout.height / 2f;
        openScale = (float) (0.5 + 0.5 * open);
        float unitMouseX = toUnitsX(mouseX);
        float unitMouseY = toUnitsY(mouseY);

        canvas.pushTransform();
        canvas.scale(scale, scale);
        canvas.translate(pivotX, pivotY);
        canvas.scale(openScale, openScale);
        canvas.translate(-pivotX, -pivotY);
        canvas.pushOpacity(open);
        if (closing) {
            unitMouseX = unitMouseY = -1f;
        }
        Shapes.panel(canvas, layout.left, layout.top, layout.width, layout.height);
        search.setBounds(layout.contentX, layout.top + 12, layout.right - layout.contentX, 26f);
        search.render(canvas, unitMouseX, unitMouseY);
        boolean listInWindow = layout.wide || inspectorShown < 0.999;
        if (listInWindow) {
            canvas.pushOpacity(layout.wide ? 1.0 : 1.0 - inspectorShown);
            renderList(canvas, unitMouseX, unitMouseY, !layout.wide && selected != null);
            canvas.popOpacity();
        }
        renderInspector(canvas, inspectorShown, unitMouseX, unitMouseY);
        renderHelp(canvas, unitMouseX, unitMouseY);
        renderSidebar(canvas, unitMouseX, unitMouseY);
        canvas.popOpacity();
        canvas.popTransform();
    }

    private float toUnitsX(float guiX) {
        return (guiX / scale - pivotX) / openScale + pivotX;
    }

    private float toUnitsY(float guiY) {
        return (guiY / scale - pivotY) / openScale + pivotY;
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
            String empty = search.text().trim().isEmpty() ? "No modules in this tab." : "No matches";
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

    private void renderHelp(Canvas canvas, float mouseX, float mouseY) {
        String help = "";
        if (selected != null && inspectorProgress.value() > 0.2) {
            help = inspector.help(mouseX, mouseY);
        }
        if (help.isEmpty() && (layout.wide || selected == null) && list.contains(mouseX, mouseY)) {
            for (ModuleCard card : cards) {
                if (card.contains(mouseX, mouseY)) {
                    help = card.help();
                    break;
                }
            }
        }
        if (help.isEmpty()) {
            return;
        }
        float helpWidth = Math.max(1f, layout.width - 24f);
        float lineTop = layout.bottom + (44f - canvas.lineHeight(FontRole.UI_HELP)) / 2f;
        canvas.text(FontRole.UI_HELP, canvas.ellipsize(FontRole.UI_HELP, help, helpWidth), layout.left + 12f, lineTop,
                Theme.TEXT_SECONDARY);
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

        Category[] tabs = Category.values();
        int pitch = layout.navigationPitch(tabs.length);
        float itemHeight = Math.min(24, pitch - 2);
        for (int i = 0; i < tabs.length; i++) {
            float itemY = layout.navigationTop() + i * pitch + (pitch - itemHeight) / 2f;
            navigation.get(tabs[i]).render(canvas, tabs[i], tabs[i] == tab, sideX + 8f, itemY, 108f, itemHeight,
                    mouseX, mouseY);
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
        if (search.mouseClicked(x, y, button)) {
            inspector.blur();
            return true;
        }
        for (Map.Entry<Category, NavItem> item : navigation.entrySet()) {
            if (button == 0 && item.getValue().contains(x, y)) {
                item.getValue().press();
                switchTab(item.getKey());
                return true;
            }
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
        return true;
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, float amount) {
        if (closing || layout == null) {
            return true;
        }
        float x = toUnitsX(mouseX);
        float y = toUnitsY(mouseY);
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
                deselect();
            } else {
                startClosing();
            }
            return true;
        }
        if (search.isFocused()) {
            search.keyPressed(key);
            return true;
        }
        int clickGuiKey = platform.clickGuiKey();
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
        state.addProperty(STATE_TAB, tab.name());
        state.addProperty(STATE_SCROLL, list.target());
        config.markDirty();
    }

    /** A sidebar tab: its icon and name, a hover wash, a glass pill while selected, a flash when pressed. */
    private static final class NavItem {
        private final Animation hover = new Animation(0.0);
        private final Animation selection = new Animation(0.0);
        private final Animation flash = new Animation(0.0);
        private float x;
        private float y;
        private float width;
        private float height;

        boolean contains(float pointX, float pointY) {
            return pointX >= x && pointX < x + width && pointY >= y && pointY < y + height;
        }

        void press() {
            flash.snap(1.0);
        }

        void render(Canvas canvas, Category category, boolean selected, float itemX, float itemY, float itemWidth,
                    float itemHeight, float mouseX, float mouseY) {
            x = itemX;
            y = itemY;
            width = itemWidth;
            height = itemHeight;
            double hovered = hover.animateTo(contains(mouseX, mouseY) ? 1.0 : 0.0, Theme.HOVER_MS);
            double chosen = selection.animateTo(selected ? 1.0 : 0.0, Theme.SWITCH_MS);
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
            int ink = selected ? Theme.TEXT : Colors.lerp(Theme.TEXT_SECONDARY, Theme.TEXT, hovered);
            float iconY = y + (height - 13f) / 2f;
            if (category == Category.COSMETICS) {
                Icons.paintbrush(canvas, x + 8f, iconY, 13f, ink);
            } else {
                Icons.eye(canvas, x + 8f, iconY, 13f, ink);
            }
            canvas.text(FontRole.UI_MEDIUM, canvas.ellipsize(FontRole.UI_MEDIUM, category.displayName(), width - 33f),
                    x + 27f, y + (height - canvas.lineHeight(FontRole.UI_MEDIUM)) / 2f, ink);
        }
    }
}
