package cc.recte.gui.click;

import cc.recte.gui.anim.Animation;
import cc.recte.gui.render.Canvas;
import cc.recte.gui.render.Icons;
import cc.recte.gui.render.Shapes;
import cc.recte.gui.widget.Button;
import cc.recte.gui.widget.TextField;
import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Input;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A box over a page, as the reference's config dialogs: a confirmation, a name to type, or a list of options.
 * Cancel, the cross, or a click outside a dialog without a text field closes it.
 */
final class Dialog {
    private static final float PADDING = 14f;
    private static final float OPTION_HEIGHT = 30f;
    private static final float BUTTON_HEIGHT = 20f;

    private final String title;
    private final String body;
    /** The name being typed, or null when the dialog asks for none. */
    final TextField field;
    private final Consumer<String> onConfirm;
    private final List<Button> buttons = new ArrayList<Button>();
    private final List<Option> options = new ArrayList<Option>();
    private final Animation open = new Animation(0.0);
    private boolean closed;
    // The last frame's box, for input between frames.
    private float x;
    private float y;
    private float width;
    private float height;

    private Dialog(String title, String body, TextField field, Consumer<String> onConfirm) {
        this.title = title;
        this.body = body;
        this.field = field;
        this.onConfirm = onConfirm;
    }

    static Dialog confirm(String title, String body, String confirmLabel, Button.Kind kind,
                          Consumer<String> onConfirm) {
        Dialog dialog = new Dialog(title, body, null, onConfirm);
        dialog.addButtons(confirmLabel, kind);
        return dialog;
    }

    /** Asks for a profile name, starting from {@code initial} with all of it selected. */
    static Dialog named(Input input, Fonts fonts, String title, String body, String initial, String confirmLabel,
                        Consumer<String> onConfirm) {
        TextField field = new TextField(input, fonts, "Config name", false, 32);
        field.setText(initial);
        field.focus();
        field.selectAll();
        Dialog dialog = new Dialog(title, body, field, onConfirm);
        dialog.addButtons(confirmLabel, Button.Kind.ACCENT);
        return dialog;
    }

    static Dialog options(String title, String body) {
        return new Dialog(title, body, null, typed -> {
        });
    }

    void option(String label, String description, Runnable action) {
        options.add(new Option(label, description, action));
    }

    private void addButtons(String confirmLabel, Button.Kind kind) {
        buttons.add(new Button("Cancel", "", () -> closed = true));
        buttons.add(new Button(confirmLabel, "", kind, this::confirm));
    }

    void confirm() {
        onConfirm.accept(field == null ? "" : field.text().trim());
    }

    boolean isClosed() {
        return closed;
    }

    void render(Canvas canvas, float left, float top, float right, float bottom, float mouseX, float mouseY) {
        double shown = open.animateTo(1.0, Theme.POPUP_MS);
        canvas.pushOpacity(shown);
        canvas.roundedRect(left - 6f, top - 6f, right - left + 12f, bottom - top + 12f, Theme.RADIUS_POPUP, 0x99000000);
        width = Math.min(300f, right - left - 24f);
        List<String> lines = body.isEmpty() ? new ArrayList<String>()
                : canvas.wrap(FontRole.UI_BODY, body, width - 2f * PADDING);
        float bodyLine = canvas.lineHeight(FontRole.UI_BODY) + 1f;
        float titleHeight = canvas.lineHeight(FontRole.UI_MODULE);
        height = PADDING + titleHeight + 4f + lines.size() * bodyLine + PADDING;
        if (field != null) {
            height += 8f + 20f;
        }
        if (!options.isEmpty()) {
            height += 6f + options.size() * OPTION_HEIGHT;
        }
        if (!buttons.isEmpty()) {
            height += 12f + BUTTON_HEIGHT;
        }
        x = left + (right - left - width) / 2f;
        y = top + Math.max(0f, (bottom - top - height) * 2f / 5f);
        Shapes.popup(canvas, x, y, width, height);

        canvas.text(FontRole.UI_MODULE, canvas.ellipsize(FontRole.UI_MODULE, title, width - 2f * PADDING - 16f),
                x + PADDING, y + PADDING, Theme.TEXT);
        Icons.cross(canvas, crossX(), y + PADDING, 10f, inCross(mouseX, mouseY) ? Theme.TEXT : Theme.TEXT_SECONDARY);
        float cursor = y + PADDING + titleHeight + 4f;
        for (String line : lines) {
            canvas.text(FontRole.UI_BODY, line, x + PADDING, cursor, Theme.TEXT_SECONDARY);
            cursor += bodyLine;
        }
        if (field != null) {
            cursor += 8f;
            field.setBounds(x + PADDING, cursor, width - 2f * PADDING, 20f);
            field.render(canvas, mouseX, mouseY);
            cursor += 20f;
        }
        if (!options.isEmpty()) {
            cursor += 6f;
            for (Option option : options) {
                option.render(canvas, x + PADDING - 6f, cursor, width - 2f * PADDING + 12f, mouseX, mouseY);
                cursor += OPTION_HEIGHT;
            }
        }
        if (!buttons.isEmpty()) {
            cursor += 12f;
            float buttonX = x + width - PADDING;
            for (int i = buttons.size() - 1; i >= 0; i--) {
                Button button = buttons.get(i);
                float buttonWidth = Math.max(64f, canvas.width(FontRole.UI_MEDIUM, button.label()) + 16f);
                buttonX -= buttonWidth;
                button.setBounds(buttonX, cursor, buttonWidth, BUTTON_HEIGHT);
                button.render(canvas, mouseX, mouseY);
                buttonX -= 6f;
            }
        }
        canvas.popOpacity();
    }

    private float crossX() {
        return x + width - PADDING - 10f;
    }

    private boolean inCross(float pointX, float pointY) {
        return pointX >= crossX() - 4f && pointX < crossX() + 14f && pointY >= y + PADDING - 4f
                && pointY < y + PADDING + 14f;
    }

    void mouseClicked(float mouseX, float mouseY, int button) {
        boolean inside = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        if (!inside) {
            closed = field == null;
            return;
        }
        if (button == 0 && inCross(mouseX, mouseY)) {
            closed = true;
            return;
        }
        if (field != null && field.mouseClicked(mouseX, mouseY, button)) {
            return;
        }
        for (Button candidate : buttons) {
            if (candidate.mouseClicked(mouseX, mouseY, button)) {
                return;
            }
        }
        for (Option option : options) {
            if (button == 0 && option.contains(mouseX, mouseY)) {
                closed = true;
                option.action.run();
                return;
            }
        }
    }

    /** A row of the details dialog: what it does and a line on it; Delete reads as a warning. */
    private static final class Option {
        final String label;
        final String description;
        final Runnable action;
        final Animation hover = new Animation(0.0);
        float rowX;
        float rowY;
        float rowWidth;

        Option(String label, String description, Runnable action) {
            this.label = label;
            this.description = description;
            this.action = action;
        }

        boolean contains(float pointX, float pointY) {
            return pointX >= rowX && pointX < rowX + rowWidth && pointY >= rowY && pointY < rowY + OPTION_HEIGHT;
        }

        void render(Canvas canvas, float optionX, float optionY, float optionWidth, float mouseX, float mouseY) {
            rowX = optionX;
            rowY = optionY;
            rowWidth = optionWidth;
            double hovered = hover.animateTo(contains(mouseX, mouseY) ? 1.0 : 0.0, Theme.HOVER_MS);
            if (hovered > 0.001) {
                canvas.roundedRect(rowX, rowY, rowWidth, OPTION_HEIGHT - 2f, Theme.RADIUS_CONTROL,
                        Colors.withAlpha(Theme.TEXT, 0.05 * hovered));
            }
            int ink = label.startsWith("Delete") ? Theme.DANGER : Theme.TEXT;
            canvas.text(FontRole.UI_MEDIUM, label, rowX + 6f, rowY + 4f, ink);
            canvas.text(FontRole.UI_HELP, canvas.ellipsize(FontRole.UI_HELP, description, rowWidth - 12f), rowX + 6f,
                    rowY + 16f, Theme.TEXT_SECONDARY);
        }
    }
}
