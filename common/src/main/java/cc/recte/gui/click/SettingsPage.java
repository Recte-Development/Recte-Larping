package cc.recte.gui.click;

import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Shapes;
import cc.recte.gui.widget.Button;
import cc.recte.gui.widget.ScrollContainer;
import cc.recte.gui.widget.SettingWidget;
import cc.recte.gui.widget.Widget;
import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Input;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.Setting;
import cc.recte.theme.Colors;
import cc.recte.theme.InterfacePreferences;
import cc.recte.theme.Theme;

import java.util.ArrayList;
import java.util.List;

/**
 * The reference's GUI Settings page: cards of look-and-feel options whose descriptions show in the help line.
 * Three columns when there is room, split 31%, 38% and the rest with each card in its own column as the
 * reference places them, otherwise two or one with each card in the shortest column.
 */
final class SettingsPage implements Page {
    private static final float GAP = 8f;
    private static final float INSET = 6f;
    /** The page title's row above the cards. */
    private static final float TITLE_HEIGHT = 26f;

    private final ScrollContainer scroll = new ScrollContainer(Theme.SCROLL_STEP);
    private final List<Card> cards = new ArrayList<Card>();
    private final List<Widget> controls = new ArrayList<Widget>();

    SettingsPage(InterfacePreferences preferences, Input input, Fonts fonts) {
        Card accent = new Card("Accent color", "Accent colors of the GUI.", 1);
        accent.add(new Swatches(preferences.primary), 18f);
        accent.add(row(preferences.primary, input, fonts));
        accent.add(row(preferences.secondary, input, fonts));
        accent.add(row(preferences.gradient, input, fonts));
        accent.add(new Button("Reset palette", "Puts both accent colors back to the defaults",
                preferences::resetPalette), 24f);
        Card animation = new Card("Animation", "GUI open/close animations.", 2);
        animation.add(row(preferences.open, input, fonts));
        animation.add(row(preferences.speed, input, fonts));
        Card transparent = new Card("Transparent", "Make your GUI transparent.", 2);
        transparent.add(row(preferences.opacity, input, fonts));
        Card backdrop = new Card("Backdrop", "Shown behind the GUI.", 1);
        backdrop.add(row(preferences.backdrop, input, fonts));
        backdrop.add(row(preferences.dim, input, fonts));
        backdrop.add(row(preferences.blur, input, fonts));
        backdrop.add(row(preferences.blurArea, input, fonts));
        Card style = new Card("Style", "Look of cards, controls and effects.", 0);
        style.add(row(preferences.cards, input, fonts));
        style.add(row(preferences.enabledCards, input, fonts));
        style.add(row(preferences.switches, input, fonts));
        style.add(row(preferences.sliders, input, fonts));
        style.add(row(preferences.rounding, input, fonts));
        style.add(row(preferences.accentGlow, input, fonts));
        style.add(row(preferences.ripple, input, fonts));
        style.add(row(preferences.hoverLift, input, fonts));
        Card clickUi = new Card("ClickUI", "Size of the client interface.", 0);
        clickUi.add(row(preferences.scale, input, fonts));
        clickUi.add(new Button("Reset scale", "Sets the ClickUI size back to 100%", preferences.scale::reset), 24f);
        Card sounds = new Card("Sounds", "Interface sounds.", 2);
        sounds.add(row(preferences.sounds, input, fonts));
        for (Card card : new Card[]{accent, animation, transparent, backdrop, style, clickUi, sounds}) {
            cards.add(card);
            controls.addAll(card.widgets);
        }
    }

    private static SettingWidget<?> row(Setting<?> setting, Input input, Fonts fonts) {
        return SettingWidget.of(setting, input, fonts);
    }

    /** Column left edges and widths for a page {@code width} wide. */
    static float[][] columns(float width) {
        if (width - 16f >= 470f) {
            float shared = width - 2f * GAP;
            float first = shared * 0.31f;
            float second = shared * 0.38f;
            return new float[][]{{0f, first}, {first + GAP, second},
                    {first + second + 2f * GAP, shared - first - second}};
        }
        if (width - 16f >= 320f) {
            float half = (width - GAP) / 2f;
            return new float[][]{{0f, half}, {half + GAP, half}};
        }
        return new float[][]{{0f, width}};
    }

    @Override
    public void render(Canvas canvas, float left, float top, float right, float bottom, float mouseX, float mouseY) {
        canvas.text(FontRole.UI_TITLE, "GUI Settings", left, top + 3f, Theme.TEXT);
        float viewTop = top + TITLE_HEIGHT;
        scroll.setBounds(left - 4f, viewTop, right - left + 8f, Math.max(0f, bottom - viewTop));
        float[][] columns = columns(right - left);
        float[] heights = new float[columns.length];
        for (Card card : cards) {
            int column = columns.length == 3 ? card.column : shortest(heights);
            card.place(left + columns[column][0], heights[column], columns[column][1]);
            heights[column] += card.height() + GAP;
        }
        float content = 0f;
        for (float height : heights) {
            content = Math.max(content, height);
        }
        scroll.setContentHeight(content);

        Widget popup = popup();
        boolean hoverable = popup == null && scroll.contains(mouseX, mouseY);
        float hoverX = hoverable ? mouseX : -1f;
        float hoverY = hoverable ? mouseY : -1f;
        float offset = scroll.offset();
        scroll.beginClip(canvas);
        for (Card card : cards) {
            card.render(canvas, viewTop - offset, viewTop, Math.max(viewTop, bottom), hoverX, hoverY);
        }
        scroll.endClip(canvas, right + 1f);
        for (Widget control : controls) {
            control.renderPopup(canvas, mouseX, mouseY);
        }
    }

    private static int shortest(float[] heights) {
        int shortest = 0;
        for (int i = 1; i < heights.length; i++) {
            if (heights[i] < heights[shortest]) {
                shortest = i;
            }
        }
        return shortest;
    }

    private Widget popup() {
        for (Widget control : controls) {
            if (control.hasPopup()) {
                return control;
            }
        }
        return null;
    }

    private Widget capturing() {
        for (Widget control : controls) {
            if (control.capturesKeyboard() || control.hasPopup()) {
                return control;
            }
        }
        return null;
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        Widget popup = popup();
        if (popup != null) {
            return popup.mouseClicked(mouseX, mouseY, button);
        }
        boolean inView = scroll.contains(mouseX, mouseY);
        boolean handled = false;
        for (Widget control : controls) {
            if (!handled && inView && control.contains(mouseX, mouseY)) {
                handled = control.mouseClicked(mouseX, mouseY, button);
            } else {
                control.blur();
            }
        }
        return handled;
    }

    @Override
    public void mouseReleased(float mouseX, float mouseY, int button) {
        for (Widget control : controls) {
            control.mouseReleased(mouseX, mouseY, button);
        }
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, float amount) {
        Widget popup = popup();
        if (popup != null) {
            return popup.mouseScrolled(mouseX, mouseY, amount);
        }
        return scroll.mouseScrolled(mouseX, mouseY, amount);
    }

    @Override
    public boolean keyPressed(int key) {
        Widget capturing = capturing();
        return capturing != null && capturing.keyPressed(key);
    }

    @Override
    public boolean charTyped(char character) {
        Widget capturing = capturing();
        return capturing != null && capturing.charTyped(character);
    }

    @Override
    public boolean capturesKeyboard() {
        return capturing() != null;
    }

    @Override
    public String help(float mouseX, float mouseY) {
        Widget capturing = capturing();
        if (capturing != null) {
            return capturing.help();
        }
        if (scroll.contains(mouseX, mouseY)) {
            for (Widget control : controls) {
                if (control.contains(mouseX, mouseY)) {
                    return control.help();
                }
            }
        }
        return "";
    }

    @Override
    public boolean helpIsError() {
        return false;
    }

    @Override
    public void enter() {
        scroll.snapTo(0f);
    }

    @Override
    public void leave() {
        for (Widget control : controls) {
            control.closePopup();
            control.blur();
        }
    }

    /** A titled group of controls, as the reference's info cards. */
    private static final class Card {
        final String title;
        final String subtitle;
        /** Its column when the page has three. */
        final int column;
        final List<Widget> widgets = new ArrayList<Widget>();
        final List<Float> heights = new ArrayList<Float>();
        float x;
        /** From the top of the cards, before scrolling. */
        float y;
        float width;

        Card(String title, String subtitle, int column) {
            this.title = title;
            this.subtitle = subtitle;
            this.column = column;
        }

        void add(SettingWidget<?> row) {
            add(row, row.rowHeight());
        }

        void add(Widget widget, float height) {
            widgets.add(widget);
            heights.add(height);
        }

        float height() {
            float height = 40f;
            for (float control : heights) {
                height += control + 4f;
            }
            return height;
        }

        void place(float cardX, float cardY, float cardWidth) {
            x = cardX;
            y = cardY;
            width = cardWidth;
        }

        void render(Canvas canvas, float originY, float viewTop, float viewBottom, float mouseX, float mouseY) {
            float top = originY + y;
            float height = height();
            canvas.roundedRect(x, top, width, height, Theme.RADIUS_CARD, Theme.CARD);
            canvas.roundedOutline(x, top, width, height, Theme.RADIUS_CARD, 1f, Colors.withAlpha(Theme.BORDER, 0.55));
            canvas.text(FontRole.UI_MODULE, canvas.ellipsize(FontRole.UI_MODULE, title, width - 20f), x + 10f, top + 8f,
                    Theme.TEXT);
            canvas.text(FontRole.UI_HELP, canvas.ellipsize(FontRole.UI_HELP, subtitle, width - 20f), x + 10f,
                    top + 21f, Theme.TEXT_SECONDARY);
            float cursor = top + 36f;
            for (int i = 0; i < widgets.size(); i++) {
                Widget widget = widgets.get(i);
                widget.setBounds(x + INSET, cursor, width - 2f * INSET, heights.get(i));
                if (widget instanceof SettingWidget) {
                    ((SettingWidget<?>) widget).setViewport(viewTop, viewBottom);
                }
                widget.render(canvas, mouseX, mouseY);
                cursor += heights.get(i) + 4f;
            }
        }
    }

    /** The reference's nine accent presets; a click makes one the primary color, and a ring marks the current one. */
    private static final class Swatches extends Widget {
        private final ColorSetting primary;

        Swatches(ColorSetting primary) {
            this.primary = primary;
        }

        private float cell() {
            return width / InterfacePreferences.SWATCHES.length;
        }

        @Override
        public void render(Canvas canvas, float mouseX, float mouseY) {
            float cell = cell();
            float size = Math.min(12f, cell - 1f);
            for (int i = 0; i < InterfacePreferences.SWATCHES.length; i++) {
                float swatchX = x + i * cell + (cell - size) / 2f;
                float swatchY = y + 2f;
                int color = InterfacePreferences.SWATCHES[i];
                if (color == primary.argb()) {
                    canvas.roundedOutline(swatchX - 2f, swatchY - 2f, size + 4f, size + 4f, 6f, 1f,
                            Colors.withAlpha(Theme.TEXT, 0.8));
                }
                canvas.roundedRect(swatchX, swatchY, size, size, 4f, color);
                Shapes.rim(canvas, swatchX, swatchY, size, size, 4f, Colors.withAlpha(Theme.TEXT, 0.25),
                        Colors.withAlpha(Theme.TEXT, 0.08));
            }
        }

        @Override
        public boolean mouseClicked(float mouseX, float mouseY, int button) {
            if (button != 0 || !contains(mouseX, mouseY)) {
                return false;
            }
            int index = Math.min(InterfacePreferences.SWATCHES.length - 1, (int) ((mouseX - x) / cell()));
            primary.set(InterfacePreferences.SWATCHES[index]);
            return true;
        }

        @Override
        public String help() {
            return "Makes a preset the primary color";
        }
    }
}
