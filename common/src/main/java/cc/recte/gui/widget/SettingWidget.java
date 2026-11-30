package cc.recte.gui.widget;

import cc.recte.gui.anim.Animation;
import cc.recte.gui.render.Canvas;
import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Input;
import cc.recte.setting.ActionSetting;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.KeySetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.Setting;
import cc.recte.setting.TextSetting;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

/**
 * A row that edits one setting: its name on the left, the control in a column on the right, and a faint wash
 * while hovered. Rows are {@link Theme#ROW_HEIGHT} tall.
 */
public abstract class SettingWidget<S extends Setting<?>> extends Widget {
    static final FontRole FONT = FontRole.UI_MEDIUM;

    protected final S setting;
    private final Animation hover = new Animation(0.0);
    /** The visible part of the list the row sits in; popups stay inside it. */
    protected float viewTop;
    protected float viewBottom;

    protected SettingWidget(S setting) {
        this.setting = setting;
    }

    /** The widget for a setting's type. */
    public static SettingWidget<?> of(Setting<?> setting, Input input, Fonts fonts) {
        if (setting instanceof BooleanSetting) {
            return new Toggle((BooleanSetting) setting);
        }
        if (setting instanceof NumberSetting) {
            return new Slider((NumberSetting) setting, input, fonts);
        }
        if (setting instanceof ModeSetting) {
            return new ModeSelector((ModeSetting) setting);
        }
        if (setting instanceof ColorSetting) {
            return new ColorPicker((ColorSetting) setting);
        }
        if (setting instanceof KeySetting) {
            return new KeybindButton((KeySetting) setting);
        }
        if (setting instanceof TextSetting) {
            return new TextInput((TextSetting) setting, input, fonts);
        }
        if (setting instanceof ActionSetting) {
            return new ActionButton((ActionSetting) setting);
        }
        throw new IllegalArgumentException("No widget for " + setting.getClass().getName() + " " + setting.name());
    }

    public final Setting<?> setting() {
        return setting;
    }

    public final void setViewport(float top, float bottom) {
        viewTop = top;
        viewBottom = bottom;
    }

    @Override
    public String help() {
        return setting.description();
    }

    /** The height the row asks its list for; taller rows keep the name and control on their first line. */
    public float rowHeight() {
        return Theme.ROW_HEIGHT;
    }

    protected final float controlWidth() {
        return Math.min(148f, width / 2f - 4f);
    }

    protected final float controlX() {
        return x + width - controlWidth() - 4f;
    }

    /** Draws the hover wash and the name, cut to {@code labelWidth}; returns the eased hover amount. */
    protected final double renderRow(Canvas canvas, float mouseX, float mouseY, float labelWidth, boolean active) {
        double hovered = hover.animateTo(active || contains(mouseX, mouseY) ? 1.0 : 0.0, Theme.ROW_HOVER_MS);
        if (hovered > 0.001) {
            canvas.roundedRect(x, y, width, height, Theme.RADIUS_CONTROL + 1f,
                    Colors.withAlpha(Theme.TEXT, 0.028 * hovered));
        }
        canvas.text(FONT, canvas.ellipsize(FONT, setting.displayName(), labelWidth), x + 4f,
                centeredTextY(canvas, y, Math.min(height, Theme.ROW_HEIGHT)), Theme.TEXT);
        return hovered;
    }

    /** Top of a line of {@link #FONT} text centered in a box. */
    static float centeredTextY(Canvas canvas, float boxY, float boxHeight) {
        return boxY + (boxHeight - canvas.lineHeight(FONT)) / 2f;
    }

    /** Where a popup of {@code popupHeight} opens under the row, shifted up when the viewport ends first. */
    protected final float popupY(float popupHeight, double openness) {
        float below = y + height + Math.round((1.0 - openness) * 4.0);
        return Math.max(viewTop, Math.min(below, viewBottom - popupHeight));
    }
}
