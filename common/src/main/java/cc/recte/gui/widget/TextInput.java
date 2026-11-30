package cc.recte.gui.widget;

import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Shapes;
import cc.recte.platform.Fonts;
import cc.recte.platform.Input;
import cc.recte.platform.Keys;
import cc.recte.setting.TextSetting;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

/**
 * A text setting: a click on the row opens the box for editing, Enter or a click elsewhere keeps the text, Escape
 * restores the old one. The box takes at most the setting's maximum length.
 */
public final class TextInput extends SettingWidget<TextSetting> {
    private final TextField editor;

    public TextInput(TextSetting setting, Input input, Fonts fonts) {
        super(setting);
        editor = new TextField(input, fonts, setting.displayName(), false, setting.maxLength());
        editor.setOnEnter(this::commit);
    }

    private void placeEditor() {
        editor.setBounds(controlX(), y + 3f, controlWidth(), 20f);
    }

    @Override
    public void render(Canvas canvas, float mouseX, float mouseY) {
        double hover = renderRow(canvas, mouseX, mouseY, width / 2f - 12f, editor.isFocused());
        placeEditor();
        if (editor.isFocused()) {
            editor.render(canvas, mouseX, mouseY);
            return;
        }
        Shapes.field(canvas, controlX(), y + 3f, controlWidth(), 20f, hover * 0.3);
        float textY = centeredTextY(canvas, y + 3f, 20f);
        if (setting.get().isEmpty()) {
            canvas.text(FONT, canvas.ellipsize(FONT, setting.displayName(), controlWidth() - 12f), controlX() + 6f,
                    textY, Theme.TEXT_MUTED);
            return;
        }
        canvas.text(FONT, canvas.ellipsize(FONT, setting.get(), controlWidth() - 12f), controlX() + 6f, textY,
                Colors.lerp(Theme.TEXT_SECONDARY, Theme.TEXT, hover));
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        placeEditor();
        if (editor.isFocused()) {
            if (editor.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
            commit();
            return contains(mouseX, mouseY);
        }
        if (button != 0 || !contains(mouseX, mouseY)) {
            return false;
        }
        editor.setText(setting.get());
        if (!editor.mouseClicked(mouseX, mouseY, button)) {
            editor.focus();
        }
        return true;
    }

    @Override
    public boolean mouseReleased(float mouseX, float mouseY, int button) {
        return editor.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int key) {
        if (!editor.isFocused()) {
            return false;
        }
        if (key == Keys.ESCAPE) {
            editor.blur();
            return true;
        }
        return editor.keyPressed(key);
    }

    @Override
    public boolean charTyped(char character) {
        return editor.charTyped(character);
    }

    @Override
    public boolean capturesKeyboard() {
        return editor.isFocused();
    }

    @Override
    public void blur() {
        if (editor.isFocused()) {
            commit();
        }
    }

    private void commit() {
        setting.set(editor.text());
        editor.blur();
    }
}
