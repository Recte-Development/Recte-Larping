package cc.recte.gui.widget;

import cc.recte.gui.render.Canvas;
import cc.recte.setting.ActionSetting;

/** An action setting: the whole row is a button that runs the action, like the module page's reset button. */
public final class ActionButton extends SettingWidget<ActionSetting> {
    private final Button button;

    public ActionButton(ActionSetting setting) {
        super(setting);
        button = new Button(setting.displayName(), setting.description(), setting::run);
    }

    @Override
    public void setBounds(float x, float y, float width, float height) {
        super.setBounds(x, y, width, height);
        button.setBounds(x, y + 1f, width, height - 2f);
    }

    @Override
    public void render(Canvas canvas, float mouseX, float mouseY) {
        button.render(canvas, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        return this.button.mouseClicked(mouseX, mouseY, button);
    }
}
