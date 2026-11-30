package cc.recte.gui.widget;

import cc.recte.gui.anim.Animation;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Icons;
import cc.recte.gui.render.Shapes;
import cc.recte.platform.Keys;
import cc.recte.setting.KeySetting;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

import java.util.Locale;

/**
 * A key setting: click the button, then press the key to bind. Escape, Backspace or Delete unbinds instead, as do
 * right-clicking the button and the clear button beside it.
 */
public final class KeybindButton extends SettingWidget<KeySetting> {
    private static final float CLEAR_SIZE = 20f;

    private final Animation clearHover = new Animation(0.0);
    private boolean listening;

    public KeybindButton(KeySetting setting) {
        super(setting);
    }

    private float keyWidth() {
        return Math.max(controlWidth() - 24f, Math.min(controlWidth(), 72f));
    }

    private float clearX() {
        return x + width - 24f;
    }

    private float keyX() {
        return clearX() - 4f - keyWidth();
    }

    private boolean bound() {
        return setting.key() != Keys.NONE;
    }

    private boolean inKey(float pointX, float pointY) {
        return pointX >= keyX() && pointX < keyX() + keyWidth() && pointY >= y + 2f && pointY < y + 22f;
    }

    private boolean inClear(float pointX, float pointY) {
        return pointX >= clearX() && pointX < clearX() + CLEAR_SIZE && pointY >= y + 2f && pointY < y + 22f;
    }

    @Override
    public void render(Canvas canvas, float mouseX, float mouseY) {
        double hover = renderRow(canvas, mouseX, mouseY, keyX() - x - 8f, listening);
        float keyX = keyX();
        float keyWidth = keyWidth();
        Shapes.field(canvas, keyX, y + 2f, keyWidth, 20f, listening ? 1.0 : hover * 0.3);
        String label = listening ? "Press key\u2026" : bound() ? keyName(setting.key()) : "Unbound";
        canvas.text(FONT, canvas.ellipsize(FONT, label, keyWidth - 12f), keyX + 6f, centeredTextY(canvas, y + 2f, 20f),
                bound() && !listening ? Theme.TEXT : Theme.TEXT_SECONDARY);

        double clear = clearHover.animateTo(bound() && inClear(mouseX, mouseY) ? 1.0 : 0.0, Theme.HOVER_MS);
        Shapes.field(canvas, clearX(), y + 2f, CLEAR_SIZE, CLEAR_SIZE, bound() ? Math.max(hover * 0.3, clear * 0.6) : 0.0);
        int ink = bound() ? Colors.lerp(Theme.TEXT_SECONDARY, Theme.TEXT, clear) : Theme.TEXT_SECONDARY;
        Icons.cross(canvas, clearX() + 4f, y + 6f, 12f, Colors.withAlpha(ink, bound() ? 0.35 + 0.65 * clear : 0.35));
    }

    /** A click anywhere stops listening; a left click on the key box starts it unless it was listening already. */
    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        boolean wasListening = listening;
        listening = false;
        if (inKey(mouseX, mouseY)) {
            if (button == 0) {
                listening = !wasListening;
                GuiSounds.play(GuiSounds.Sound.CLICK);
                return true;
            }
            if (button == 1) {
                setting.set(Keys.NONE);
                GuiSounds.play(GuiSounds.Sound.CLICK);
                return true;
            }
        }
        if (button == 0 && inClear(mouseX, mouseY)) {
            setting.set(Keys.NONE);
            GuiSounds.play(GuiSounds.Sound.CLICK);
            return true;
        }
        return wasListening && contains(mouseX, mouseY);
    }

    @Override
    public boolean keyPressed(int key) {
        if (!listening) {
            return false;
        }
        listening = false;
        boolean clears = key == Keys.ESCAPE || key == Keys.BACKSPACE || key == Keys.DELETE;
        setting.set(clears ? Keys.NONE : key);
        return true;
    }

    @Override
    public boolean capturesKeyboard() {
        return listening;
    }

    @Override
    public void blur() {
        listening = false;
    }

    @Override
    public String help() {
        return listening ? "Press a key to bind it. Escape, Backspace or Delete unbinds." : setting.description();
    }

    /** The key's name for people: "RIGHT_SHIFT" reads "Right Shift", "KP_1" reads "Keypad 1". */
    public static String keyName(int key) {
        if (key == Keys.NONE) {
            return "Unbound";
        }
        StringBuilder name = new StringBuilder();
        for (String word : Keys.name(key).split("_")) {
            if (name.length() > 0) {
                name.append(' ');
            }
            if (word.equals("KP")) {
                name.append("Keypad");
            } else {
                name.append(word.charAt(0)).append(word.substring(1).toLowerCase(Locale.ROOT));
            }
        }
        return name.toString();
    }
}
