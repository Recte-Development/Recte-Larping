package cc.recte.gui.widget;

import cc.recte.gui.anim.Animation;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Shapes;
import cc.recte.platform.Keys;
import cc.recte.setting.ColorSetting;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

import java.util.Locale;

/**
 * A color setting: a box with the hex value and a swatch that opens a picker with hue, saturation, brightness
 * and alpha bars, each set by clicking or dragging along it.
 */
public final class ColorPicker extends SettingWidget<ColorSetting> {
    private static final float POPUP_HEIGHT = 80f;
    private static final float ROW_PITCH = 18f;
    private static final float BAR_HEIGHT = 10f;
    private static final String[] CHANNELS = {"H", "S", "V", "A"};

    private final Animation openness = new Animation(0.0);
    private boolean open;
    /** The channel being dragged: 0 hue, 1 saturation, 2 brightness, 3 alpha; -1 for none. */
    private int dragging = -1;
    // Kept while editing so the hue survives dragging saturation or brightness to zero.
    private float hue;
    private float saturation;
    private float brightness;
    private int editedArgb;

    public ColorPicker(ColorSetting setting) {
        super(setting);
    }

    @Override
    public void render(Canvas canvas, float mouseX, float mouseY) {
        double hover = renderRow(canvas, mouseX, mouseY, width / 2f - 12f, open);
        float boxX = controlX();
        float boxWidth = controlWidth();
        Shapes.field(canvas, boxX, y + 2f, boxWidth, 20f, open ? 1.0 : hover * 0.3);
        canvas.text(FONT, canvas.ellipsize(FONT, hex(setting.argb()), boxWidth - 28f), boxX + 6f,
                centeredTextY(canvas, y + 2f, 20f), Theme.TEXT_SECONDARY);
        float swatchX = x + width - 23f;
        canvas.roundedRect(swatchX, y + 6f, 14f, 12f, 3f, setting.argb());
        Shapes.rim(canvas, swatchX, y + 6f, 14f, 12f, 3f, Colors.multiplyAlpha(Theme.RIM_TOP, 2.0),
                Colors.multiplyAlpha(Theme.RIM_BOTTOM, 2.5));
    }

    @Override
    public boolean hasPopup() {
        return open;
    }

    private float barX() {
        return x + 20f;
    }

    private float barWidth() {
        return Math.max(1f, width - 28f);
    }

    private float rowY(float popupY, int channel) {
        return popupY + 6f + channel * ROW_PITCH;
    }

    @Override
    public void renderPopup(Canvas canvas, float mouseX, float mouseY) {
        double shown = openness.animateTo(open ? 1.0 : 0.0, Theme.POPUP_MS);
        if (shown < 0.01) {
            return;
        }
        if (editedArgb != setting.argb()) {
            loadHsb();
        }
        float popupY = popupY(POPUP_HEIGHT, shown);
        if (dragging >= 0) {
            apply(dragging, (mouseX - barX()) / barWidth());
        }
        canvas.pushOpacity(shown);
        Shapes.popup(canvas, x, popupY, width, POPUP_HEIGHT);
        int argb = setting.argb();
        for (int channel = 0; channel < CHANNELS.length; channel++) {
            float rowY = rowY(popupY, channel);
            canvas.text(FONT, CHANNELS[channel], x + 5f, centeredTextY(canvas, rowY, BAR_HEIGHT),
                    Theme.TEXT_SECONDARY);
            paintBar(canvas, channel, barX(), rowY, barWidth(), argb);
            float knobX = barX() - 1f + channelValue(channel, argb) * barWidth();
            canvas.rect(knobX, rowY - 1f, 3f, BAR_HEIGHT + 2f, Theme.TEXT);
        }
        canvas.popOpacity();
    }

    /** The bar's colors from its left end to its right, as gradients: the hue bar runs through six segments. */
    private void paintBar(Canvas canvas, int channel, float barX, float barY, float barWidth, int argb) {
        switch (channel) {
            case 0:
                for (int segment = 0; segment < 6; segment++) {
                    canvas.horizontalGradient(barX + barWidth * segment / 6f, barY, barWidth / 6f, BAR_HEIGHT,
                            Colors.hsb(segment / 6f, 1f, 1f), Colors.hsb((segment + 1) / 6f, 1f, 1f));
                }
                break;
            case 1:
                canvas.horizontalGradient(barX, barY, barWidth, BAR_HEIGHT, Colors.hsb(hue, 0f, brightness),
                        Colors.hsb(hue, 1f, brightness));
                break;
            case 2:
                canvas.horizontalGradient(barX, barY, barWidth, BAR_HEIGHT, Colors.hsb(hue, saturation, 0f),
                        Colors.hsb(hue, saturation, 1f));
                break;
            default:
                canvas.horizontalGradient(barX, barY, barWidth, BAR_HEIGHT, Theme.WINDOW, argb | 0xFF000000);
                break;
        }
    }

    private float channelValue(int channel, int argb) {
        switch (channel) {
            case 0:
                return hue;
            case 1:
                return saturation;
            case 2:
                return brightness;
            default:
                return Colors.alpha(argb) / 255f;
        }
    }

    private void loadHsb() {
        float[] hsb = Colors.toHsb(setting.argb());
        hue = hsb[0];
        saturation = hsb[1];
        brightness = hsb[2];
        editedArgb = setting.argb();
    }

    /** Sets one channel from a position along its bar, {@code fraction} 0 at the left end and 1 at the right. */
    private void apply(int channel, float fraction) {
        float value = Math.max(0f, Math.min(1f, fraction));
        int alpha = Colors.alpha(setting.argb());
        switch (channel) {
            case 0:
                hue = value;
                break;
            case 1:
                saturation = value;
                break;
            case 2:
                brightness = value;
                break;
            default:
                alpha = Math.round(value * 255f);
                break;
        }
        editedArgb = Colors.hsb(hue, saturation, brightness) & 0xFFFFFF | alpha << 24;
        int before = setting.argb();
        setting.set(editedArgb);
        if (setting.argb() != before) {
            GuiSounds.play(GuiSounds.Sound.SLIDER);
        }
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (open) {
            float popupY = popupY(POPUP_HEIGHT, 1.0);
            if (mouseX >= x && mouseX < x + width && mouseY >= popupY && mouseY < popupY + POPUP_HEIGHT) {
                if (button == 0) {
                    int channel = (int) ((mouseY - popupY - 6f + (ROW_PITCH - BAR_HEIGHT) / 2f) / ROW_PITCH);
                    if (channel >= 0 && channel < CHANNELS.length) {
                        dragging = channel;
                        apply(channel, (mouseX - barX()) / barWidth());
                    }
                }
                return true;
            }
            if (!(button == 0 && inBox(mouseX, mouseY))) {
                open = false;
                GuiSounds.play(GuiSounds.Sound.SETTINGS_CLOSE);
                return true;
            }
        }
        if (button != 0 || !inBox(mouseX, mouseY)) {
            return false;
        }
        open = !open;
        if (open) {
            loadHsb();
        }
        GuiSounds.play(open ? GuiSounds.Sound.SETTINGS_OPEN : GuiSounds.Sound.SETTINGS_CLOSE);
        return true;
    }

    private boolean inBox(float pointX, float pointY) {
        return pointX >= controlX() && pointX < x + width && pointY >= y + 2f && pointY < y + 22f;
    }

    @Override
    public boolean mouseReleased(float mouseX, float mouseY, int button) {
        boolean wasDragging = dragging >= 0;
        dragging = -1;
        return wasDragging;
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, float amount) {
        return open;
    }

    @Override
    public boolean keyPressed(int key) {
        if (open && key == Keys.ESCAPE) {
            closePopup();
            GuiSounds.play(GuiSounds.Sound.SETTINGS_CLOSE);
            return true;
        }
        return false;
    }

    @Override
    public void closePopup() {
        open = false;
        dragging = -1;
    }

    /** {@code #RRGGBB}, followed by the opacity in percent when the color is translucent. */
    static String hex(int argb) {
        String rgb = String.format(Locale.ROOT, "#%06X", argb & 0xFFFFFF);
        int alpha = Colors.alpha(argb);
        return alpha == 255 ? rgb : rgb + "  " + Math.round(alpha * 100 / 255f) + "%";
    }
}
