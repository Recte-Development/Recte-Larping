package cc.recte.gui.widget;

import cc.recte.Recte;
import cc.recte.gui.anim.Animation;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Icons;
import cc.recte.gui.render.Shapes;
import cc.recte.platform.Keys;
import cc.recte.setting.ModeSetting;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

import java.util.List;

/**
 * A mode setting: a box showing the current option that opens a dropdown of all options (eight at a time, the
 * rest by scrolling). Right-clicking the box steps to the next option. Options with an icon show it before their
 * label, and rows grow to fit it, as the reference's emote slots do.
 */
public final class ModeSelector extends SettingWidget<ModeSetting> {
    private static final float ITEM_HEIGHT = 20f;
    private static final float ICON_ITEM_HEIGHT = 30f;
    private static final int MAX_VISIBLE = 8;

    private final Animation openness = new Animation(0.0);
    private boolean open;
    private int firstVisible;

    public ModeSelector(ModeSetting setting) {
        super(setting);
    }

    /** Row height in the dropdown: taller for every row once any option has an icon. */
    float itemHeight() {
        for (String option : setting.options()) {
            if (setting.optionIcon(option) != null) {
                return ICON_ITEM_HEIGHT;
            }
        }
        return ITEM_HEIGHT;
    }

    /** Draws the option's icon in a size square and returns how far its label moves right; 0 without one. */
    private float drawIcon(Canvas canvas, String option, float iconX, float iconY, float size) {
        String path = setting.optionIcon(option);
        if (path == null) {
            return 0f;
        }
        canvas.texture(Recte.platform().textures().get(path), iconX, iconY, size, size, 0xFFFFFFFF);
        return size + 4f;
    }

    private boolean inBox(float pointX, float pointY) {
        return pointX >= controlX() && pointX < controlX() + controlWidth() && pointY >= y + 2f && pointY < y + 22f;
    }

    /** Whole rows only: up to eight, fewer when the viewport is shorter. */
    private int visibleCount() {
        int fitting = Math.max(1, (int) ((viewBottom - viewTop) / itemHeight()));
        return Math.min(Math.min(MAX_VISIBLE, fitting), setting.options().size());
    }

    private float popupHeight() {
        return visibleCount() * itemHeight();
    }

    @Override
    public void render(Canvas canvas, float mouseX, float mouseY) {
        double hover = renderRow(canvas, mouseX, mouseY, width / 2f - 12f, open);
        float boxX = controlX();
        float boxWidth = controlWidth();
        Shapes.field(canvas, boxX, y + 2f, boxWidth, 20f, open ? 1.0 : hover * 0.3);
        float labelShift = drawIcon(canvas, setting.get(), boxX + 4f, y + 5f, 14f);
        canvas.text(FONT, canvas.ellipsize(FONT, setting.optionLabel(setting.get()), boxWidth - 28f - labelShift),
                boxX + 6f + labelShift, centeredTextY(canvas, y + 2f, 20f), Theme.TEXT);
        Icons.chevron(canvas, x + width - 16f, y + 9f, 6f, open, Theme.TEXT_SECONDARY);
    }

    @Override
    public boolean hasPopup() {
        return open;
    }

    @Override
    public void renderPopup(Canvas canvas, float mouseX, float mouseY) {
        double shown = openness.animateTo(open ? 1.0 : 0.0, Theme.POPUP_MS);
        if (shown < 0.01) {
            return;
        }
        List<String> options = setting.options();
        float itemHeight = itemHeight();
        float popupX = controlX();
        float popupWidth = controlWidth();
        float popupHeight = popupHeight();
        float popupY = popupY(popupHeight, shown);
        canvas.pushOpacity(shown);
        Shapes.popup(canvas, popupX, popupY, popupWidth, popupHeight);
        canvas.pushClip(popupX, popupY, popupWidth, popupHeight);
        for (int i = firstVisible; i < Math.min(options.size(), firstVisible + visibleCount()); i++) {
            float itemY = popupY + (i - firstVisible) * itemHeight;
            boolean hovered = open && mouseX >= popupX && mouseX < popupX + popupWidth && mouseY >= itemY
                    && mouseY < itemY + itemHeight && mouseY < popupY + popupHeight;
            boolean selected = setting.is(options.get(i));
            if (hovered) {
                canvas.roundedRect(popupX + 2f, itemY + 1f, popupWidth - 4f, itemHeight - 2f, Theme.RADIUS_CONTROL,
                        Colors.withAlpha(Theme.accent(), selected ? 0.26 : 0.2));
            } else if (selected) {
                canvas.roundedRect(popupX + 2f, itemY + 1f, popupWidth - 4f, itemHeight - 2f, Theme.RADIUS_CONTROL,
                        Colors.withAlpha(Theme.TEXT, 0.08));
            }
            float labelShift = drawIcon(canvas, options.get(i), popupX + 6f, itemY + (itemHeight - 22f) / 2f, 22f);
            canvas.text(FONT, canvas.ellipsize(FONT, setting.optionLabel(options.get(i)), popupWidth - 16f - labelShift),
                    popupX + 8f + labelShift, centeredTextY(canvas, itemY, itemHeight),
                    hovered || selected ? Theme.TEXT : Colors.lerp(Theme.TEXT_SECONDARY, Theme.TEXT, 0.5));
        }
        canvas.popClip();
        Shapes.scrollbar(canvas, popupX + popupWidth - 3f, popupY, popupHeight, options.size() * itemHeight,
                firstVisible * itemHeight);
        canvas.popOpacity();
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (open) {
            float popupY = popupY(popupHeight(), 1.0);
            if (button == 0 && mouseX >= controlX() && mouseX < controlX() + controlWidth() && mouseY >= popupY
                    && mouseY < popupY + popupHeight()) {
                int index = firstVisible + (int) ((mouseY - popupY) / itemHeight());
                if (index < setting.options().size()) {
                    setting.set(setting.options().get(index));
                    GuiSounds.play(GuiSounds.Sound.CLICK);
                    open = false;
                    return true;
                }
            }
            open = false;
            GuiSounds.play(GuiSounds.Sound.SETTINGS_CLOSE);
            return true;
        }
        if (!inBox(mouseX, mouseY)) {
            return false;
        }
        if (button == 0) {
            open = true;
            GuiSounds.play(GuiSounds.Sound.SETTINGS_OPEN);
            int selected = setting.options().indexOf(setting.get());
            firstVisible = Math.max(0, Math.min(selected - visibleCount() / 2,
                    setting.options().size() - visibleCount()));
            return true;
        }
        if (button == 1) {
            List<String> options = setting.options();
            setting.set(options.get((options.indexOf(setting.get()) + 1) % options.size()));
            GuiSounds.play(GuiSounds.Sound.CLICK);
            return true;
        }
        return false;
    }

    /** While open, the wheel scrolls the list a row per notch if the pointer is over it, and nothing else. */
    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, float amount) {
        if (!open) {
            return false;
        }
        float popupY = popupY(popupHeight(), 1.0);
        if (mouseX >= controlX() && mouseX < controlX() + controlWidth() && mouseY >= popupY
                && mouseY < popupY + popupHeight() && amount != 0f) {
            int last = setting.options().size() - visibleCount();
            firstVisible = Math.max(0, Math.min(last, firstVisible + (amount > 0f ? -1 : 1)));
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key) {
        if (open && key == Keys.ESCAPE) {
            open = false;
            GuiSounds.play(GuiSounds.Sound.SETTINGS_CLOSE);
            return true;
        }
        return false;
    }

    @Override
    public void closePopup() {
        open = false;
    }
}
