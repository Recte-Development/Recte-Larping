package cc.recte.module.impl.overlay;

import cc.recte.Recte;
import cc.recte.gui.UiScreen;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Icons;
import cc.recte.gui.render.Shapes;
import cc.recte.gui.widget.Button;
import cc.recte.gui.widget.ScrollContainer;
import cc.recte.gui.widget.SettingWidget;
import cc.recte.gui.widget.Toggle;
import cc.recte.module.Module;
import cc.recte.module.impl.CustomCrosshair;
import cc.recte.module.impl.Hud;
import cc.recte.platform.FontRole;
import cc.recte.platform.Input;
import cc.recte.platform.Keys;
import cc.recte.platform.Platform;
import cc.recte.platform.Renderer;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.Setting;
import cc.recte.theme.Theme;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Moves, resizes and hides the HUD panels over the game. Dragging snaps a panel to the screen's edges and middle
 * (Alt places it freely, Shift keeps it on one axis), the corner handle resizes it, arrows nudge it and Delete hides
 * it. Right click a panel for its settings, or empty space for the list of panels.
 */
public final class HudEditorScreen extends UiScreen {
    private static final int HOVER_OUTLINE = 0x809696A0;
    private static final int GUIDE = 0x48FFFFFF;
    private static final int GRID_MINOR = 0x06FFFFFF;
    private static final int GRID_MAJOR = 0x12FFFFFF;
    private static final int LABEL_FILL = 0xDF191919;
    private static final int LABEL_TEXT = 0xFFEAEAEA;
    private static final int HANDLE_FILL = 0xC0191919;
    private static final int DANGER = 0xFFE5484D;
    /** Framebuffer pixels per unit of the dock and panels, as in the click GUI. */
    private static final float UNIT_PIXELS = 1.6f;
    private static final int HANDLE = 8;
    /** Hit areas grow to at least this many GUI pixels a side. */
    private static final int MIN_HIT = 12;
    /** Shift locks the axis once a drag is this many GUI pixels long. */
    private static final int AXIS_LOCK_DISTANCE = 3;
    private static final int UNDO_LIMIT = 64;
    private static final float DOCK_HEIGHT = 42;
    private static final float ROW_GAP = 2;
    private static final float WIDGET_ROW = 36;
    private static final float PANEL_HEADER = 45;
    private static final String[] ALIGNMENTS = {"Free", "Top left", "Top center", "Top right", "Center left",
            "Center", "Center right", "Bottom left", "Bottom center", "Bottom right"};
    private static final int KEY_E = Keys.byName("E");
    private static final int KEY_W = Keys.byName("W");
    private static final int KEY_Y = Keys.byName("Y");
    private static final int KEY_Z = Keys.byName("Z");
    private static final int KEY_F1 = Keys.byName("F1");

    private static boolean showing;
    // Editor options last the session.
    private static boolean snapping = true;
    private static boolean grid;
    private static boolean previewHidden;

    private enum Gesture {
        NONE,
        MOVE,
        SCALE
    }

    private enum Panel {
        NONE,
        WIDGETS,
        OPTIONS,
        ELEMENT
    }

    private final Hud hud = Recte.modules().get(Hud.class);
    private final CustomCrosshair crosshair = Recte.modules().get(CustomCrosshair.class);
    private final Platform platform = Recte.platform();
    private final Deque<Snapshot> undo = new ArrayDeque<Snapshot>();
    private final Deque<Snapshot> redo = new ArrayDeque<Snapshot>();
    private final ScrollContainer scroll = new ScrollContainer(28);
    private final List<SettingWidget<?>> rows = new ArrayList<SettingWidget<?>>();
    private final List<Button> buttons = new ArrayList<Button>();
    private final BooleanSetting shownSetting = new BooleanSetting("Show widget", "Keep this widget visible in gameplay",
            true);
    private final NumberSetting sizeSetting = new NumberSetting("Size", "Uniform widget scale", 1, HudLayout.MIN_SCALE,
            HudLayout.MAX_SCALE, 0.01).displayAsPercent();
    private final ModeSetting alignSetting = new ModeSetting("Align", "Align within the full game viewport",
            ALIGNMENTS[0], ALIGNMENTS);
    private Map<HudElement, HudLayout.Bounds> placed = new EnumMap<HudElement, HudLayout.Bounds>(HudElement.class);
    private HudElement selected;
    private Panel panel = Panel.NONE;
    private boolean dockShown = true;
    private Snapshot pending;
    /** True while the element panel's own settings are being set from the layout, so they do not write back. */
    private boolean syncing;
    private float unit = 1;
    private Gesture gesture = Gesture.NONE;
    private HudLayout.Bounds startBounds;
    private float startMouseX;
    private float startMouseY;
    private int guideX = -1;
    private int guideY = -1;
    private boolean moved;
    /** -1 until Shift locks the drag to an axis, then 0 for horizontal and 1 for vertical. */
    private int lockedAxis = -1;
    // The panel's bounds in units from the last frame, for input between frames.
    private float panelX;
    private float panelY;
    private float panelWidth;
    private float panelHeight;

    public HudEditorScreen() {
        shownSetting.onChange(() -> {
            if (!syncing && selected != null) {
                hud.setShown(selected, shownSetting.isOn());
            }
        });
        sizeSetting.onChange(() -> {
            if (!syncing && selected != null) {
                hud.layout().setScale(selected, sizeSetting.get());
                hud.saveLayout();
            }
        });
        alignSetting.onChange(() -> {
            int option = indexOf(alignSetting.get());
            if (!syncing && selected != null && option > 0) {
                hud.layout().align(selected, (option - 1) % 3 * 0.5, (option - 1) / 3 * 0.5);
                hud.saveLayout();
            }
        });
    }

    /** Opens the editor over the current screen, which it returns to when closed. */
    public static void open() {
        Recte.platform().screens().open(new HudEditorScreen());
    }

    /** While it is open the editor draws the HUD itself, so the HUD module and the crosshair skip their own. */
    public static boolean isOpen() {
        return showing;
    }

    @Override
    protected void init() {
        showing = true;
        gesture = Gesture.NONE;
    }

    @Override
    public void removed() {
        showing = false;
        hud.saveLayout();
    }

    @Override
    public void render(Renderer renderer, float mouseX, float mouseY, float partialTicks) {
        unit = UNIT_PIXELS / platform.guiScale();
        if (gesture != Gesture.NONE) {
            drag(mouseX, mouseY);
        }
        if (grid) {
            drawGrid(renderer);
        }
        placed = hud.drawForEditor(renderer, width, height, previewHidden, selected);
        if (selected != null && !placed.containsKey(selected)) {
            selected = null;
            closePanelFor(Panel.ELEMENT);
        }
        Canvas canvas = new Canvas(renderer, platform.fonts());
        HudElement hovered = overUi(mouseX, mouseY) ? null : elementAt(mouseX, mouseY);
        if (hovered != null && hovered != selected) {
            outline(renderer, hitRect(hovered), HOVER_OUTLINE);
        }
        if (selected != null) {
            int[] rect = hitRect(selected);
            outline(renderer, rect, Colors.withAlpha(Theme.accent(), 0.85));
            int[] handle = handle(rect);
            renderer.roundedRect(handle[0], handle[1], HANDLE, HANDLE, 3, HANDLE_FILL);
            renderer.roundedRect(handle[0] + 1, handle[1] + 1, HANDLE - 2, HANDLE - 2, 2, Theme.accent());
        }
        if (gesture != Gesture.NONE && selected != null) {
            drawGuides(renderer);
        }
        canvas.pushTransform();
        canvas.scale(unit, unit);
        float uiMouseX = mouseX / unit;
        float uiMouseY = mouseY / unit;
        if (gesture != Gesture.NONE && selected != null) {
            drawPositionLabel(canvas);
        }
        if (dockShown) {
            drawDock(canvas, uiMouseX, uiMouseY);
            if (panel == Panel.NONE && gesture == Gesture.NONE) {
                drawHelp(canvas);
            }
        }
        if (panel != Panel.NONE) {
            drawPanel(canvas, uiMouseX, uiMouseY);
        }
        canvas.popTransform();
    }

    private void drawGrid(Renderer renderer) {
        int middleX = width / 2;
        int middleY = height / 2;
        for (int line = 1; middleX + line * HudLayout.GRID < width || middleX - line * HudLayout.GRID >= 0; line++) {
            int color = line % 5 == 0 ? GRID_MAJOR : GRID_MINOR;
            renderer.rect(middleX + line * HudLayout.GRID, 0, 1, height, color);
            renderer.rect(middleX - line * HudLayout.GRID, 0, 1, height, color);
        }
        for (int line = 1; middleY + line * HudLayout.GRID < height || middleY - line * HudLayout.GRID >= 0; line++) {
            int color = line % 5 == 0 ? GRID_MAJOR : GRID_MINOR;
            renderer.rect(0, middleY + line * HudLayout.GRID, width, 1, color);
            renderer.rect(0, middleY - line * HudLayout.GRID, width, 1, color);
        }
    }

    /** The middle lines while dragging, in the accent color where the panel snapped, and the edge it snapped to. */
    private void drawGuides(Renderer renderer) {
        int snapped = Colors.withAlpha(Theme.accent(), 0.9);
        renderer.rect(width / 2, 0, 1, height, lockedAxis != 1 && guideX == width / 2 ? snapped : GUIDE);
        renderer.rect(0, height / 2, width, 1, lockedAxis != 0 && guideY == height / 2 ? snapped : GUIDE);
        if (lockedAxis != 1 && (guideX == 0 || guideX == width)) {
            renderer.rect(guideX == 0 ? 0 : width - 1, 0, 1, height, snapped);
        }
        if (lockedAxis != 0 && (guideY == 0 || guideY == height)) {
            renderer.rect(0, guideY == 0 ? 0 : height - 1, width, 1, snapped);
        }
    }

    private void drawPositionLabel(Canvas canvas) {
        HudLayout.Bounds bounds = placed.get(selected);
        if (bounds == null) {
            return;
        }
        String label = bounds.x + ", " + bounds.y;
        float labelWidth = canvas.width(FontRole.UI_HELP, label) + 12;
        int[] rect = hitRect(selected);
        float x = Math.max(2, Math.min(width / unit - labelWidth - 2, rect[0] / unit));
        float y = Math.max(2, rect[1] / unit - 20);
        canvas.roundedRect(x, y, labelWidth, 16, 5, LABEL_FILL);
        canvas.text(FontRole.UI_HELP, label, x + 6, y + (16 - canvas.lineHeight(FontRole.UI_HELP)) / 2, LABEL_TEXT);
    }

    // The dock along the bottom edge, in units.

    private float margin() {
        return Math.min(12, width / unit / 4);
    }

    private float dockWidth() {
        return Math.min(340, width / unit - 2 * margin());
    }

    private float dockX() {
        return (width / unit - dockWidth()) / 2;
    }

    private float dockY() {
        return height / unit - 12 - DOCK_HEIGHT;
    }

    private enum DockButton {
        WIDGETS("Widgets"),
        UNDO("Undo"),
        REDO("Redo"),
        OPTIONS("Options"),
        EDIT("Edit"),
        DONE("Done");

        final String label;

        DockButton(String label) {
            this.label = label;
        }
    }

    /** Left edges and widths of the dock's buttons, in units. */
    private float[][] dockButtons() {
        float flex = Math.max(2, dockWidth() - 172);
        float[] widths = {flex / 2 + 4, 40, 40, 52, flex - flex / 2 - 4 - 36, 56};
        float total = 0;
        for (float buttonWidth : widths) {
            total += buttonWidth;
        }
        float fit = Math.min(1, (dockWidth() - 32) / total);
        float[][] buttons = new float[widths.length][];
        float x = dockX() + 6;
        for (int i = 0; i < widths.length; i++) {
            buttons[i] = new float[] {x, widths[i] * fit};
            x += widths[i] * fit + 4;
        }
        return buttons;
    }

    private void drawDock(Canvas canvas, float mouseX, float mouseY) {
        Shapes.panel(canvas, dockX(), dockY(), dockWidth(), DOCK_HEIGHT);
        float[][] layout = dockButtons();
        for (DockButton button : DockButton.values()) {
            float[] bounds = layout[button.ordinal()];
            boolean hovered = inside(mouseX, mouseY, bounds[0], dockY() + 6, bounds[1], 30);
            boolean active = button == DockButton.WIDGETS && panel == Panel.WIDGETS
                    || button == DockButton.OPTIONS && panel == Panel.OPTIONS
                    || button == DockButton.EDIT && panel == Panel.ELEMENT;
            boolean enabled = isEnabled(button);
            int fill = button == DockButton.DONE ? Theme.TEXT
                    : active ? Theme.BORDER : Colors.lerp(Theme.RAISED, Theme.BORDER, hovered && enabled ? 1 : 0);
            canvas.roundedRect(bounds[0], dockY() + 6, bounds[1], 30, 7, fill);
            int text = button == DockButton.DONE ? Theme.INK_DARK : enabled ? Theme.TEXT : Theme.TEXT_MUTED;
            String label = canvas.ellipsize(FontRole.UI_MEDIUM, button.label, bounds[1] - 8);
            canvas.text(FontRole.UI_MEDIUM, label, bounds[0] + (bounds[1] - canvas.width(FontRole.UI_MEDIUM, label)) / 2,
                    dockY() + 6 + (30 - canvas.lineHeight(FontRole.UI_MEDIUM)) / 2, text);
        }
    }

    private boolean isEnabled(DockButton button) {
        switch (button) {
            case UNDO:
                return !undo.isEmpty();
            case REDO:
                return !redo.isEmpty();
            case EDIT:
                return selected != null;
            default:
                return true;
        }
    }

    private void press(DockButton button) {
        switch (button) {
            case WIDGETS:
                togglePanel(Panel.WIDGETS);
                break;
            case UNDO:
                step(undo, redo);
                break;
            case REDO:
                step(redo, undo);
                break;
            case OPTIONS:
                togglePanel(Panel.OPTIONS);
                break;
            case EDIT:
                if (selected != null) {
                    togglePanel(Panel.ELEMENT);
                }
                break;
            default:
                platform.screens().close();
        }
    }

    private void drawHelp(Canvas canvas) {
        String title = selected == null ? "HUD editor" : selected.displayName();
        String hint = selected == null ? "Drag to move  /  Right-click to edit" : "Right-click to edit  /  Arrows to nudge";
        float titleWidth = canvas.width(FontRole.UI_MEDIUM, title);
        float hintWidth = canvas.width(FontRole.UI_HELP, hint);
        float pillWidth = Math.min(width / unit - 24, titleWidth + hintWidth + 28);
        float x = (width / unit - pillWidth) / 2;
        float y = dockY() - 28;
        canvas.roundedRect(x, y, pillWidth, 21, 8, LABEL_FILL);
        canvas.text(FontRole.UI_MEDIUM, canvas.ellipsize(FontRole.UI_MEDIUM, title, pillWidth - 18), x + 9,
                y + (21 - canvas.lineHeight(FontRole.UI_MEDIUM)) / 2, Theme.TEXT);
        if (titleWidth + hintWidth + 28 <= pillWidth) {
            canvas.text(FontRole.UI_HELP, hint, x + titleWidth + 19, y + (21 - canvas.lineHeight(FontRole.UI_HELP)) / 2,
                    Theme.TEXT_SECONDARY);
        }
    }

    // The open panel: the widget list, the editor options or the selected element's settings.

    private void togglePanel(Panel wanted) {
        if (panel == wanted) {
            closePanel();
            return;
        }
        closePanel();
        panel = wanted;
        scroll.snapTo(0);
        Input input = platform.input();
        if (wanted == Panel.OPTIONS) {
            rows.add(SettingWidget.of(option("Snap to guides", "Align with screen edges and center", snapping,
                    on -> snapping = on), input, platform.fonts()));
            rows.add(SettingWidget.of(option("Show grid", "Show an eight-pixel placement grid", grid,
                    on -> grid = on), input, platform.fonts()));
            rows.add(SettingWidget.of(option("Preview hidden widgets", "Preview without enabling widgets",
                    previewHidden, on -> previewHidden = on), input, platform.fonts()));
            buttons.add(new Button("Reset layout", "Puts every widget back where it started", () -> {
                hud.layout().resetAll();
                hud.saveLayout();
            }));
        } else if (wanted == Panel.ELEMENT) {
            syncElementSettings();
            rows.add(SettingWidget.of(shownSetting, input, platform.fonts()));
            rows.add(SettingWidget.of(sizeSetting, input, platform.fonts()));
            rows.add(SettingWidget.of(alignSetting, input, platform.fonts()));
            for (Setting<?> setting : hud.settings(selected)) {
                rows.add(SettingWidget.of(setting, input, platform.fonts()));
            }
            buttons.add(new Button("Reset placement", "Back to the default spot and size", () -> {
                hud.layout().reset(selected);
                hud.saveLayout();
            }));
        }
    }

    private static BooleanSetting option(String name, String description, boolean value, Option apply) {
        BooleanSetting setting = new BooleanSetting(name, description, value);
        setting.onChange(() -> apply.set(setting.isOn()));
        return setting;
    }

    private interface Option {
        void set(boolean on);
    }

    private void closePanel() {
        for (SettingWidget<?> row : rows) {
            row.closePopup();
            row.blur();
        }
        rows.clear();
        buttons.clear();
        panel = Panel.NONE;
    }

    private void closePanelFor(Panel which) {
        if (panel == which) {
            closePanel();
        }
    }

    /** Puts the layout's values into the element panel's own settings without writing them back. */
    private void syncElementSettings() {
        if (selected == null) {
            return;
        }
        syncing = true;
        shownSetting.set(hud.isShown(selected));
        sizeSetting.set(hud.layout().scale(selected));
        alignSetting.set(ALIGNMENTS[alignmentOf(selected)]);
        syncing = false;
    }

    /** The preset the element sits at, or 0 for Free. */
    private int alignmentOf(HudElement element) {
        HudLayout layout = hud.layout();
        for (int option = 1; option < ALIGNMENTS.length; option++) {
            double x = (option - 1) % 3 * 0.5;
            double y = (option - 1) / 3 * 0.5;
            if (Math.abs(layout.fractionX(element) - x) < 0.001 && Math.abs(layout.fractionY(element) - y) < 0.001) {
                return option;
            }
        }
        return 0;
    }

    private void layoutPanel() {
        panelWidth = panel == Panel.WIDGETS ? 268 : 260;
        float content = panel == Panel.WIDGETS ? HudElement.values().length * WIDGET_ROW : listHeight();
        float roomAbove = dockY() - 12 - margin();
        panelHeight = Math.max(1, Math.min(PANEL_HEADER + Math.min(content, 280) + 10, roomAbove));
        panelX = dockX();
        panelY = dockY() - panelHeight - 12;
        if (panel == Panel.ELEMENT && selected != null) {
            int[] rect = hitRect(selected);
            panelX = (rect[0] + rect[2]) / unit + 14;
            if (panelX + panelWidth > width / unit - 12) {
                panelX = Math.max(12, rect[0] / unit - panelWidth - 14);
            }
            panelY = rect[1] / unit;
        }
        panelX = Math.max(margin(), Math.min(width / unit - margin() - panelWidth, panelX));
        panelY = Math.max(margin(), Math.min(roomAbove + margin() - panelHeight, panelY));
    }

    private float listHeight() {
        float height = 0;
        for (SettingWidget<?> row : rows) {
            if (row.setting().isVisible()) {
                height += Theme.ROW_HEIGHT + ROW_GAP;
            }
        }
        return height + buttons.size() * (24 + 6) + 4;
    }

    private void drawPanel(Canvas canvas, float mouseX, float mouseY) {
        if (panel == Panel.ELEMENT) {
            syncElementSettings();
        }
        layoutPanel();
        Shapes.panel(canvas, panelX, panelY, panelWidth, panelHeight);
        String title = panel == Panel.WIDGETS ? "Widgets" : panel == Panel.OPTIONS ? "Editor options"
                : selected.displayName();
        canvas.text(FontRole.UI_TITLE, canvas.ellipsize(FontRole.UI_TITLE, title, panelWidth - 60), panelX + 14,
                panelY + 14, Theme.TEXT);
        Icons.cross(canvas, panelX + panelWidth - 29, panelY + 14, 12, inClose(mouseX, mouseY) ? Theme.TEXT
                : Theme.TEXT_SECONDARY);
        float bodyX = panelX + 10;
        float bodyY = panelY + PANEL_HEADER;
        float bodyWidth = panelWidth - 20;
        float bodyHeight = panelHeight - PANEL_HEADER - 10;
        scroll.setBounds(bodyX, bodyY, bodyWidth, bodyHeight);
        boolean popupOpen = popupRow() != null;
        float hoverX = popupOpen ? -1 : mouseX;
        float hoverY = popupOpen ? -1 : mouseY;
        if (panel == Panel.WIDGETS) {
            scroll.setContentHeight(HudElement.values().length * WIDGET_ROW);
            scroll.beginClip(canvas);
            float y = bodyY - scroll.offset();
            for (HudElement element : HudElement.values()) {
                drawWidgetRow(canvas, element, bodyX, y, bodyWidth - 6, hoverX, hoverY);
                y += WIDGET_ROW;
            }
            scroll.endClip(canvas, panelX + panelWidth - 5);
            return;
        }
        float y = bodyY - scroll.offset();
        for (SettingWidget<?> row : rows) {
            if (!row.setting().isVisible()) {
                row.closePopup();
                row.blur();
                continue;
            }
            row.setBounds(bodyX, y, bodyWidth - 6, Theme.ROW_HEIGHT);
            row.setViewport(bodyY, bodyY + bodyHeight);
            y += Theme.ROW_HEIGHT + ROW_GAP;
        }
        y += 4;
        for (Button button : buttons) {
            button.setBounds(bodyX, y, bodyWidth - 6, 24);
            y += 24 + 6;
        }
        scroll.setContentHeight(y + scroll.offset() - bodyY);
        scroll.beginClip(canvas);
        for (SettingWidget<?> row : rows) {
            if (row.setting().isVisible()) {
                row.render(canvas, hoverX, hoverY);
            }
        }
        for (Button button : buttons) {
            button.render(canvas, hoverX, hoverY);
        }
        scroll.endClip(canvas, panelX + panelWidth - 5);
        for (SettingWidget<?> row : rows) {
            row.renderPopup(canvas, mouseX, mouseY);
        }
    }

    private void drawWidgetRow(Canvas canvas, HudElement element, float x, float y, float rowWidth, float mouseX,
                               float mouseY) {
        boolean shown = hud.isShown(element);
        if (element == selected || inside(mouseX, mouseY, x, y, rowWidth, WIDGET_ROW - 2)) {
            canvas.roundedRect(x, y, rowWidth, WIDGET_ROW - 2, 6, Colors.withAlpha(Theme.TEXT, 0.05));
        }
        canvas.text(FontRole.UI_MEDIUM, canvas.ellipsize(FontRole.UI_MEDIUM, element.displayName(), rowWidth - 60),
                x + 8, y + 5, Theme.TEXT);
        canvas.text(FontRole.UI_HELP, shown ? "Visible" : "Hidden", x + 8, y + 19, Theme.TEXT_SECONDARY);
        Toggle.paintSwitch(canvas, x + rowWidth - 8 - Toggle.SWITCH_WIDTH, y + (WIDGET_ROW - 2 - Toggle.SWITCH_HEIGHT) / 2,
                shown ? 1 : 0);
    }

    private boolean inClose(float mouseX, float mouseY) {
        return inside(mouseX, mouseY, panelX + panelWidth - 35, panelY + 8, 24, 24);
    }

    private SettingWidget<?> popupRow() {
        for (SettingWidget<?> row : rows) {
            if (row.hasPopup()) {
                return row;
            }
        }
        return null;
    }

    // Input. Mouse positions arrive in GUI pixels; the dock and panel work in units.

    private boolean overUi(float mouseX, float mouseY) {
        float x = mouseX / unit;
        float y = mouseY / unit;
        return panel != Panel.NONE && inside(x, y, panelX, panelY, panelWidth, panelHeight)
                || dockShown && inside(x, y, dockX(), dockY(), dockWidth(), DOCK_HEIGHT);
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        pending = snapshot();
        float x = mouseX / unit;
        float y = mouseY / unit;
        if (panel != Panel.NONE && (popupRow() != null || inside(x, y, panelX, panelY, panelWidth, panelHeight))) {
            return panelClicked(x, y, button);
        }
        if (dockShown && inside(x, y, dockX(), dockY(), dockWidth(), DOCK_HEIGHT)) {
            float[][] layout = dockButtons();
            for (DockButton dockButton : DockButton.values()) {
                float[] bounds = layout[dockButton.ordinal()];
                if (button == 0 && isEnabled(dockButton) && inside(x, y, bounds[0], dockY() + 6, bounds[1], 30)) {
                    press(dockButton);
                    return true;
                }
            }
            return true;
        }
        closePanel();
        HudElement element = elementAt(mouseX, mouseY);
        if (button == 1) {
            selected = element;
            togglePanel(element == null ? Panel.WIDGETS : Panel.ELEMENT);
            return true;
        }
        if (button != 0) {
            return false;
        }
        if (selected != null && inside(mouseX, mouseY, handle(hitRect(selected)), HANDLE)) {
            startGesture(Gesture.SCALE, mouseX, mouseY);
            return true;
        }
        selected = element;
        if (element != null) {
            startGesture(Gesture.MOVE, mouseX, mouseY);
        }
        return true;
    }

    private boolean panelClicked(float x, float y, int button) {
        SettingWidget<?> popup = popupRow();
        if (popup != null) {
            return popup.mouseClicked(x, y, button);
        }
        if (button == 0 && inClose(x, y)) {
            closePanel();
            return true;
        }
        if (!scroll.contains(x, y)) {
            return true;
        }
        if (panel == Panel.WIDGETS) {
            int index = (int) Math.floor((y - panelY - PANEL_HEADER + scroll.offset()) / WIDGET_ROW);
            if (index < 0 || index >= HudElement.values().length) {
                return true;
            }
            HudElement element = HudElement.values()[index];
            if (button == 0 && x >= panelX + panelWidth - 10 - 6 - 38) {
                hud.setShown(element, !hud.isShown(element));
            } else if (button == 0) {
                selected = element;
            } else if (button == 1) {
                selected = element;
                togglePanel(Panel.ELEMENT);
            }
            return true;
        }
        boolean handled = false;
        for (SettingWidget<?> row : rows) {
            if (!handled && row.setting().isVisible() && row.contains(x, y)) {
                handled = row.mouseClicked(x, y, button);
            } else {
                row.blur();
            }
        }
        for (Button panelButton : buttons) {
            if (handled) {
                break;
            }
            handled = panelButton.mouseClicked(x, y, button);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(float mouseX, float mouseY, int button) {
        for (SettingWidget<?> row : rows) {
            row.mouseReleased(mouseX / unit, mouseY / unit, button);
        }
        if (gesture != Gesture.NONE) {
            drag(mouseX, mouseY);
            gesture = Gesture.NONE;
            hud.saveLayout();
        }
        commit();
        return true;
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, float amount) {
        SettingWidget<?> popup = popupRow();
        if (popup != null) {
            return popup.mouseScrolled(mouseX / unit, mouseY / unit, amount);
        }
        return panel != Panel.NONE && scroll.mouseScrolled(mouseX / unit, mouseY / unit, amount);
    }

    @Override
    public boolean keyPressed(int key) {
        for (SettingWidget<?> row : rows) {
            if ((row.capturesKeyboard() || row.hasPopup()) && row.keyPressed(key)) {
                return true;
            }
        }
        if (key == Keys.ESCAPE) {
            SettingWidget<?> popup = popupRow();
            if (popup != null) {
                popup.closePopup();
                return true;
            }
            if (panel != Panel.NONE) {
                closePanel();
                return true;
            }
            return false;
        }
        pending = snapshot();
        boolean handled = editKey(key);
        commit();
        return handled;
    }

    private boolean editKey(int key) {
        Input input = platform.input();
        boolean control = input.isKeyDown(Keys.LEFT_CONTROL) || input.isKeyDown(Keys.RIGHT_CONTROL);
        boolean shift = input.isKeyDown(Keys.LEFT_SHIFT) || input.isKeyDown(Keys.RIGHT_SHIFT);
        if (control && key == KEY_Z) {
            if (shift) {
                step(redo, undo);
            } else {
                step(undo, redo);
            }
            return true;
        }
        if (control && key == KEY_Y) {
            step(redo, undo);
            return true;
        }
        if (key == KEY_F1) {
            dockShown = !dockShown;
            return true;
        }
        if (key == KEY_W) {
            togglePanel(Panel.WIDGETS);
            return true;
        }
        if (key == KEY_E && selected != null) {
            togglePanel(Panel.ELEMENT);
            return true;
        }
        if (selected == null) {
            return false;
        }
        if (key == Keys.DELETE || key == Keys.BACKSPACE) {
            hud.setShown(selected, false);
            return true;
        }
        int step = shift ? 10 : 1;
        int dx = key == Keys.LEFT ? -step : key == Keys.RIGHT ? step : 0;
        int dy = key == Keys.UP ? -step : key == Keys.DOWN ? step : 0;
        HudLayout.Bounds bounds = placed.get(selected);
        if (dx == 0 && dy == 0 || bounds == null) {
            return false;
        }
        int x = Math.max(0, Math.min(width - bounds.width, bounds.x + dx));
        int y = Math.max(0, Math.min(height - bounds.height, bounds.y + dy));
        hud.layout().put(selected, x, y, hud.layout().scale(selected), bounds, width, height);
        hud.saveLayout();
        return true;
    }

    @Override
    public boolean charTyped(char character) {
        for (SettingWidget<?> row : rows) {
            if (row.capturesKeyboard() && row.charTyped(character)) {
                return true;
            }
        }
        return false;
    }

    // Moving and resizing.

    private void startGesture(Gesture started, float mouseX, float mouseY) {
        startBounds = placed.get(selected);
        if (startBounds == null) {
            return;
        }
        gesture = started;
        startMouseX = mouseX;
        startMouseY = mouseY;
        guideX = -1;
        guideY = -1;
        lockedAxis = -1;
        moved = false;
    }

    private void drag(float mouseX, float mouseY) {
        if (selected == null || startBounds == null) {
            gesture = Gesture.NONE;
            return;
        }
        Input input = platform.input();
        boolean free = input.isKeyDown(Keys.LEFT_ALT) || input.isKeyDown(Keys.RIGHT_ALT);
        float dx = mouseX - startMouseX;
        float dy = mouseY - startMouseY;
        if (!moved && dx == 0 && dy == 0) {
            // A click that selects without moving leaves the layout, and the undo history, alone.
            return;
        }
        moved = true;
        HudLayout layout = hud.layout();
        if (gesture == Gesture.SCALE) {
            int[] start = hitRect(selected, startBounds);
            float rectWidth = Math.max(1, start[2]);
            float rectHeight = Math.max(1, start[3]);
            double factor = 1 + (dx * rectWidth + dy * rectHeight) / (rectWidth * rectWidth + rectHeight * rectHeight);
            double scale = Math.max(HudLayout.MIN_SCALE, Math.min(HudLayout.MAX_SCALE, startBounds.scale * factor));
            // The hit area's top-left corner stays put.
            double offsetX = (start[0] - startBounds.x) / (double) startBounds.scale;
            double offsetY = (start[1] - startBounds.y) / (double) startBounds.scale;
            layout.put(selected, start[0] - offsetX * scale, start[1] - offsetY * scale, scale, startBounds, width,
                    height);
            return;
        }
        boolean shift = input.isKeyDown(Keys.LEFT_SHIFT) || input.isKeyDown(Keys.RIGHT_SHIFT);
        if (!shift) {
            lockedAxis = -1;
        } else if (lockedAxis < 0 && Math.max(Math.abs(dx), Math.abs(dy)) >= AXIS_LOCK_DISTANCE) {
            lockedAxis = Math.abs(dx) >= Math.abs(dy) ? 0 : 1;
        }
        double x = startBounds.x + (lockedAxis == 1 ? 0 : dx);
        double y = startBounds.y + (lockedAxis == 0 ? 0 : dy);
        HudLayout.Snap snapX = HudLayout.snap(x, startBounds.width, width, guideX, snapping && !free, grid && !free);
        HudLayout.Snap snapY = HudLayout.snap(y, startBounds.height, height, guideY, snapping && !free, grid && !free);
        guideX = lockedAxis == 1 ? -1 : snapX.guide;
        guideY = lockedAxis == 0 ? -1 : snapY.guide;
        layout.put(selected, lockedAxis == 1 ? startBounds.x : snapX.position,
                lockedAxis == 0 ? startBounds.y : snapY.position, layout.scale(selected), startBounds, width, height);
    }

    /** The element under the pointer, the last drawn on top first. */
    private HudElement elementAt(float mouseX, float mouseY) {
        List<HudElement> order = new ArrayList<HudElement>(placed.keySet());
        Collections.reverse(order);
        for (HudElement element : order) {
            int[] rect = hitRect(element);
            float growX = Math.max(0, MIN_HIT - rect[2]) / 2f;
            float growY = Math.max(0, MIN_HIT - rect[3]) / 2f;
            if (mouseX >= rect[0] - growX && mouseX < rect[0] + rect[2] + growX && mouseY >= rect[1] - growY
                    && mouseY < rect[1] + rect[3] + growY) {
                return element;
            }
        }
        return null;
    }

    private int[] hitRect(HudElement element) {
        return hitRect(element, placed.get(element));
    }

    /** Where an element can be grabbed: its box, or for the crosshair a square around the crosshair itself. */
    private int[] hitRect(HudElement element, HudLayout.Bounds bounds) {
        if (element != HudElement.CROSSHAIR) {
            return new int[] {bounds.x, bounds.y, bounds.width, bounds.height};
        }
        int extent = crosshair.extent();
        int side = (int) Math.ceil(2 * extent * bounds.scale);
        int offset = Math.round((HudElement.CROSSHAIR_SIZE / 2f - extent) * bounds.scale);
        return new int[] {bounds.x + offset, bounds.y + offset, side, side};
    }

    /** The resize handle's top-left corner, on the hit area's bottom-right corner and kept on screen. */
    private int[] handle(int[] rect) {
        int x = Math.max(0, Math.min(width - HANDLE, rect[0] + rect[2] - HANDLE / 2));
        int y = Math.max(0, Math.min(height - HANDLE, rect[1] + rect[3] - HANDLE / 2));
        return new int[] {x, y};
    }

    private static void outline(Renderer renderer, int[] rect, int argb) {
        int left = rect[0] - 1;
        int top = rect[1] - 1;
        int right = rect[0] + rect[2];
        int bottom = rect[1] + rect[3];
        renderer.rect(left, top, right - left + 1, 1, argb);
        renderer.rect(left, bottom, right - left + 1, 1, argb);
        renderer.rect(left, top + 1, 1, bottom - top - 1, argb);
        renderer.rect(right, top + 1, 1, bottom - top - 1, argb);
    }

    private static boolean inside(float pointX, float pointY, int[] corner, int size) {
        return inside(pointX, pointY, corner[0], corner[1], size, size);
    }

    private static boolean inside(float pointX, float pointY, float x, float y, float width, float height) {
        return pointX >= x && pointX < x + width && pointY >= y && pointY < y + height;
    }

    private static int indexOf(String alignment) {
        for (int i = 0; i < ALIGNMENTS.length; i++) {
            if (ALIGNMENTS[i].equals(alignment)) {
                return i;
            }
        }
        return 0;
    }

    // Undo and redo.

    /** Keeps the state from before an edit when the edit changed something. */
    private void commit() {
        if (pending == null || gesture != Gesture.NONE) {
            return;
        }
        Snapshot now = snapshot();
        if (!now.equals(pending)) {
            undo.push(pending);
            while (undo.size() > UNDO_LIMIT) {
                undo.removeLast();
            }
            redo.clear();
        }
        pending = null;
    }

    private void step(Deque<Snapshot> from, Deque<Snapshot> to) {
        if (from.isEmpty()) {
            return;
        }
        to.push(snapshot());
        from.pop().restore();
        pending = snapshot();
    }

    private Snapshot snapshot() {
        hud.saveLayout();
        return new Snapshot(hud, crosshair);
    }

    /** Every setting of the HUD and Custom Crosshair, the layout included, and whether each module is on. */
    private static final class Snapshot {
        private final List<Saved<?>> values = new ArrayList<Saved<?>>();
        private final List<Boolean> enabled = new ArrayList<Boolean>();
        private final List<Module> modules;

        Snapshot(Hud hud, CustomCrosshair crosshair) {
            modules = Arrays.<Module>asList(hud, crosshair);
            for (Module module : modules) {
                enabled.add(module.isEnabled());
                for (Setting<?> setting : module.settings()) {
                    values.add(save(setting));
                }
            }
        }

        private static <T> Saved<T> save(Setting<T> setting) {
            return new Saved<T>(setting, setting.get());
        }

        void restore() {
            for (Saved<?> saved : values) {
                saved.restore();
            }
            for (int i = 0; i < modules.size(); i++) {
                modules.get(i).setEnabled(enabled.get(i));
            }
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Snapshot)) {
                return false;
            }
            Snapshot snapshot = (Snapshot) other;
            return enabled.equals(snapshot.enabled) && values.equals(snapshot.values);
        }

        @Override
        public int hashCode() {
            return values.hashCode();
        }
    }

    private static final class Saved<T> {
        private final Setting<T> setting;
        private final T value;

        Saved(Setting<T> setting, T value) {
            this.setting = setting;
            this.value = value;
        }

        void restore() {
            setting.set(value);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Saved && ((Saved<?>) other).setting == setting
                    && ((Saved<?>) other).value.equals(value);
        }

        @Override
        public int hashCode() {
            return value.hashCode();
        }
    }
}
