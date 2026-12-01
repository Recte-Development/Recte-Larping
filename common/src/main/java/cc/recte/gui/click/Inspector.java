package cc.recte.gui.click;

import cc.recte.gui.anim.Animation;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Icons;
import cc.recte.gui.widget.Button;
import cc.recte.gui.widget.KeybindButton;
import cc.recte.gui.widget.ScrollContainer;
import cc.recte.gui.widget.SettingWidget;
import cc.recte.gui.widget.Toggle;
import cc.recte.gui.widget.Widget;
import cc.recte.module.Module;
import cc.recte.module.impl.Hats;
import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Input;
import cc.recte.setting.Setting;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

import java.util.ArrayList;
import java.util.List;

/**
 * The selected module's page: its name, an enable switch and a close button above a scrolling list of its
 * description, its visible settings, its keybind and a reset button.
 */
final class Inspector {
    private static final float ROW_GAP = 2f;
    private static final float SECTION_GAP = 10f;
    private static final int SECTION_INK = Colors.lerp(Theme.TEXT_SECONDARY, Theme.TEXT, 0.35);

    private final Input input;
    private final Fonts fonts;
    private final Runnable onClose;
    private final ScrollContainer scroll = new ScrollContainer(Theme.SCROLL_STEP);
    private final Animation enabled = new Animation(0.0);
    private final Animation closeHover = new Animation(0.0);
    private final List<SettingWidget<?>> widgets = new ArrayList<SettingWidget<?>>();
    private Module module;
    private KeybindButton keybind;
    private Button reset;
    private List<String> description = new ArrayList<String>();
    private float descriptionWidth = -1f;
    private String status = "";
    private List<String> statusLines = new ArrayList<String>();
    /** The Hats page's catalogue, which stands in for the hats' own toggle rows; null on other pages. */
    private HatCatalog catalog;
    /** Where this frame's section titles go, set while laying out the rows. */
    private final List<SectionTitle> sectionTitles = new ArrayList<SectionTitle>();
    // Bounds of the last frame, for input between frames.
    private float left;
    private float right;
    private float bodyTop;

    Inspector(Input input, Fonts fonts, Runnable onClose) {
        this.input = input;
        this.fonts = fonts;
        this.onClose = onClose;
    }

    Module module() {
        return module;
    }

    void show(Module shown) {
        if (shown == module) {
            return;
        }
        module = shown;
        widgets.clear();
        catalog = shown instanceof Hats ? new HatCatalog(((Hats) shown).hatToggles()) : null;
        for (Setting<?> setting : shown.settings()) {
            if (catalog == null || !catalog.owns(setting)) {
                widgets.add(SettingWidget.of(setting, input, fonts));
            }
        }
        keybind = new KeybindButton(shown.keybind());
        widgets.add(keybind);
        reset = new Button("Reset module settings", "Puts every setting of " + shown.name() + " back to its default",
                () -> {
                    for (Setting<?> setting : shown.settings()) {
                        setting.reset();
                    }
                });
        enabled.snap(shown.isEnabled() ? 1.0 : 0.0);
        descriptionWidth = -1f;
        scroll.snapTo(0f);
    }

    private float contentTop() {
        return bodyTop + 44f;
    }

    private boolean shows(SettingWidget<?> widget) {
        return widget == keybind || widget.setting().isVisible();
    }

    private float closeX() {
        return right - 30f;
    }

    private boolean inClose(float pointX, float pointY) {
        return pointX >= closeX() && pointX < closeX() + 22f && pointY >= bodyTop + 1f && pointY < bodyTop + 23f;
    }

    private float enableRowY() {
        return bodyTop + 21f;
    }

    private boolean inEnableRow(float pointX, float pointY) {
        return pointX >= left + 8f && pointX < right - 12f && pointY >= enableRowY() && pointY < enableRowY() + 16f;
    }

    /** Draws the page with its left and right edges and the top and bottom of its body. */
    void render(Canvas canvas, float panelLeft, float panelRight, float panelBodyTop, float panelBottom,
                float mouseX, float mouseY) {
        left = panelLeft;
        right = panelRight;
        bodyTop = panelBodyTop;
        if (module == null) {
            return;
        }
        canvas.text(FontRole.UI_TITLE, canvas.ellipsize(FontRole.UI_TITLE, module.name(), closeX() - left - 16f),
                left + 12f, bodyTop + 6f, Theme.TEXT);
        double closeHovered = closeHover.animateTo(inClose(mouseX, mouseY) ? 1.0 : 0.0, Theme.HOVER_MS);
        if (closeHovered > 0.001) {
            canvas.roundedRect(closeX(), bodyTop + 1f, 22f, 22f, Theme.RADIUS_CONTROL,
                    Colors.withAlpha(Theme.TEXT, 0.065 * closeHovered));
        }
        Icons.cross(canvas, closeX() + 5f, bodyTop + 6f, 12f, Colors.lerp(Theme.TEXT_SECONDARY, Theme.TEXT, closeHovered));
        renderEnableRow(canvas);
        canvas.rect(left + 12f, contentTop() - 5f, right - left - 24f, 1f, Theme.RIM_TOP);

        float rowX = left + 8f;
        float rowWidth = Math.max(1f, right - left - 20f);
        float viewHeight = Math.max(0f, panelBottom - contentTop());
        scroll.setBounds(left, contentTop(), right - left, viewHeight);
        String currentStatus = module.status();
        if (descriptionWidth != rowWidth - 8f || !currentStatus.equals(status)) {
            descriptionWidth = rowWidth - 8f;
            description = canvas.wrap(FontRole.UI_BODY, module.description(), descriptionWidth);
            status = currentStatus;
            statusLines = canvas.wrap(FontRole.UI_BODY, status, descriptionWidth);
        }
        float bodyLine = canvas.lineHeight(FontRole.UI_BODY) + 1f;
        float statusTop = description.isEmpty() ? 4f : 4f + description.size() * bodyLine + 4f;
        float settingsTop;
        if (!statusLines.isEmpty()) {
            settingsTop = statusTop + statusLines.size() * bodyLine + 8f;
        } else {
            settingsTop = description.isEmpty() ? 4f : statusTop + 4f;
        }

        float offset = scroll.offset();
        float cursor = settingsTop;
        if (catalog != null) {
            cursor += catalog.layout(canvas, rowX + 4f, contentTop() + cursor - offset, rowWidth - 8f) + SECTION_GAP;
        }
        float titleHeight = canvas.lineHeight(FontRole.UI_SECTION);
        sectionTitles.clear();
        String previousSection = "";
        for (SettingWidget<?> widget : widgets) {
            if (widget == keybind) {
                cursor += SECTION_GAP + titleHeight + 4f;
            }
            if (!shows(widget)) {
                widget.closePopup();
                widget.blur();
                continue;
            }
            String section = widget == keybind ? "" : widget.setting().section();
            if (!section.isEmpty() && !section.equals(previousSection)) {
                if (cursor > settingsTop) {
                    cursor += SECTION_GAP;
                }
                sectionTitles.add(new SectionTitle(section, contentTop() + cursor - offset));
                cursor += titleHeight + 4f;
            }
            previousSection = section;
            widget.setBounds(rowX, contentTop() + cursor - offset, rowWidth, widget.rowHeight());
            widget.setViewport(contentTop(), contentTop() + viewHeight);
            cursor += widget.rowHeight() + ROW_GAP;
        }
        float keybindTitleY = keybind.y() - 4f - canvas.lineHeight(FontRole.UI_SECTION);
        cursor += SECTION_GAP;
        reset.setBounds(rowX, contentTop() + cursor - offset, rowWidth, 24f);
        cursor += 24f + 8f;
        scroll.setContentHeight(cursor);

        scroll.beginClip(canvas);
        for (int i = 0; i < description.size(); i++) {
            canvas.text(FontRole.UI_BODY, description.get(i), rowX + 4f, contentTop() + 4f + i * bodyLine - offset,
                    Theme.TEXT_SECONDARY);
        }
        for (int i = 0; i < statusLines.size(); i++) {
            canvas.text(FontRole.UI_BODY, statusLines.get(i), rowX + 4f,
                    contentTop() + statusTop + i * bodyLine - offset, Theme.TEXT_SECONDARY);
        }
        boolean popupOpen = popupWidget() != null;
        float hoverX = popupOpen ? -1f : mouseX;
        float hoverY = popupOpen ? -1f : mouseY;
        if (catalog != null) {
            catalog.render(canvas, hoverX, hoverY);
        }
        for (SettingWidget<?> widget : widgets) {
            if (shows(widget)) {
                widget.render(canvas, hoverX, hoverY);
            }
        }
        for (SectionTitle title : sectionTitles) {
            canvas.text(FontRole.UI_SECTION, canvas.ellipsize(FontRole.UI_SECTION, title.text, rowWidth), left + 10f,
                    title.top, SECTION_INK);
        }
        canvas.text(FontRole.UI_SECTION, "Keybind", left + 10f, keybindTitleY, SECTION_INK);
        reset.render(canvas, hoverX, hoverY);
        scroll.endClip(canvas, right - 8f);
        for (SettingWidget<?> widget : widgets) {
            widget.renderPopup(canvas, mouseX, mouseY);
        }
    }

    /** "Enabled" or "Disabled" and the module's switch, which the whole row toggles. */
    private void renderEnableRow(Canvas canvas) {
        double on = enabled.animateTo(module.isEnabled() ? 1.0 : 0.0, Theme.SWITCH_MS);
        float rowY = enableRowY();
        canvas.text(FontRole.UI_HELP, module.isEnabled() ? "Enabled" : "Disabled", left + 12f,
                rowY + (16f - canvas.lineHeight(FontRole.UI_HELP)) / 2f,
                Colors.lerp(Theme.TEXT_SECONDARY, Theme.accent(), on));
        Toggle.paintSwitch(canvas, right - 12f - 28f, rowY + (16f - Toggle.SWITCH_HEIGHT) / 2f, on);
    }

    private Widget popupWidget() {
        for (SettingWidget<?> widget : widgets) {
            if (widget.hasPopup()) {
                return widget;
            }
        }
        return null;
    }

    boolean hasPopup() {
        return popupWidget() != null;
    }

    void closePopup() {
        for (SettingWidget<?> widget : widgets) {
            widget.closePopup();
        }
    }

    boolean capturesKeyboard() {
        for (SettingWidget<?> widget : widgets) {
            if (widget.capturesKeyboard()) {
                return true;
            }
        }
        return false;
    }

    void blur() {
        for (SettingWidget<?> widget : widgets) {
            widget.blur();
        }
    }

    boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (module == null) {
            return false;
        }
        Widget popup = popupWidget();
        if (popup != null) {
            return popup.mouseClicked(mouseX, mouseY, button);
        }
        boolean inList = scroll.contains(mouseX, mouseY);
        boolean handled = inList && catalog != null && catalog.mouseClicked(mouseX, mouseY, button);
        for (SettingWidget<?> widget : widgets) {
            if (!handled && inList && shows(widget) && widget.contains(mouseX, mouseY)) {
                handled = widget.mouseClicked(mouseX, mouseY, button);
            } else {
                widget.blur();
            }
        }
        if (handled) {
            return true;
        }
        if (inList && reset.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button == 0 && inClose(mouseX, mouseY)) {
            onClose.run();
            return true;
        }
        if (button == 0 && inEnableRow(mouseX, mouseY)) {
            module.toggle();
            return true;
        }
        return false;
    }

    void mouseReleased(float mouseX, float mouseY, int button) {
        for (SettingWidget<?> widget : widgets) {
            widget.mouseReleased(mouseX, mouseY, button);
        }
    }

    boolean mouseScrolled(float mouseX, float mouseY, float amount) {
        Widget popup = popupWidget();
        if (popup != null) {
            return popup.mouseScrolled(mouseX, mouseY, amount);
        }
        return scroll.mouseScrolled(mouseX, mouseY, amount);
    }

    boolean keyPressed(int key) {
        for (SettingWidget<?> widget : widgets) {
            if ((widget.capturesKeyboard() || widget.hasPopup()) && widget.keyPressed(key)) {
                return true;
            }
        }
        return false;
    }

    boolean charTyped(char character) {
        for (SettingWidget<?> widget : widgets) {
            if (widget.capturesKeyboard() && widget.charTyped(character)) {
                return true;
            }
        }
        return false;
    }

    /** The help line text for the control under the pointer, or empty. */
    String help(float mouseX, float mouseY) {
        if (module == null) {
            return "";
        }
        for (SettingWidget<?> widget : widgets) {
            if (widget.capturesKeyboard() || widget.hasPopup()) {
                return widget.help();
            }
        }
        if (scroll.contains(mouseX, mouseY)) {
            for (SettingWidget<?> widget : widgets) {
                if (shows(widget) && widget.contains(mouseX, mouseY)) {
                    return widget.help();
                }
            }
            if (reset.contains(mouseX, mouseY)) {
                return reset.help();
            }
        }
        return inEnableRow(mouseX, mouseY) ? module.description() : "";
    }

    /** A setting group's title, as the reference heads each group of a module's settings. */
    private static final class SectionTitle {
        final String text;
        final float top;

        SectionTitle(String text, float top) {
            this.text = text;
            this.top = top;
        }
    }
}
